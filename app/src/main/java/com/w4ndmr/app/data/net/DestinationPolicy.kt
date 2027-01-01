package com.w4ndmr.app.data.net

import okhttp3.Dns
import okhttp3.HttpUrl
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.Locale

/**
 * Blocks local and reserved destinations for every native HTTP request.
 *
 * The host check handles literal addresses. [SafeDns] handles hostnames, including
 * public names that resolve to private addresses and DNS-rebinding attempts.
 */
object DestinationPolicy {

    private val IPV4 = Regex("""\d{1,3}(\.\d{1,3}){3}""")

    fun check(url: HttpUrl) {
        if (!url.isHttps) {
            throw PolicyViolationException("Cleartext HTTP is not allowed for downloads and media probes")
        }
        if (isBlockedHost(url.host)) {
            throw PolicyViolationException("Downloads from local or private destinations are blocked")
        }
    }

    fun isBlockedHost(host: String): Boolean {
        val normalized = host.lowercase(Locale.US).trimEnd('.')
        if (normalized.isBlank()) return true
        if (normalized == "localhost" || normalized.endsWith(".localhost") ||
            normalized.endsWith(".local") || normalized.contains('%')
        ) {
            return true
        }
        val numeric = normalized.all { it.isDigit() || it == '.' }
        if (numeric && (
                normalized.startsWith("127.") || normalized.startsWith("10.") ||
                    normalized.startsWith("192.168.") || normalized.startsWith("169.254.") ||
                    normalized.startsWith("0.")
                )
        ) {
            return true
        }
        if (!normalized.contains('.') && !normalized.contains(':')) return true

        val literal = normalized.contains(':') || IPV4.matches(normalized)
        if (!literal) return false

        val address = runCatching { InetAddress.getByName(normalized) }.getOrNull() ?: return true
        return isBlockedAddress(address)
    }

    fun isBlockedAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress ||
            address.isLinkLocalAddress || address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return true
        }
        return when (address) {
            is Inet4Address -> isBlockedV4(address.address)
            is Inet6Address -> isBlockedV6(address.address)
            else -> true
        }
    }

    private fun isBlockedV4(bytes: ByteArray): Boolean {
        if (bytes.size != 4) return true
        val a = bytes[0].toInt() and 0xFF
        val b = bytes[1].toInt() and 0xFF
        val c = bytes[2].toInt() and 0xFF
        return a == 0 ||
            a == 10 ||
            a == 127 ||
            (a == 100 && b in 64..127) ||
            (a == 169 && b == 254) ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 0 && (c == 0 || c == 2)) ||
            (a == 192 && b == 168) ||
            (a == 198 && (b == 18 || b == 19)) ||
            (a == 198 && b == 51 && c == 100) ||
            (a == 203 && b == 0 && c == 113) ||
            a >= 224
    }

    private fun isBlockedV6(bytes: ByteArray): Boolean {
        if (bytes.size != 16) return true
        if ((bytes[0].toInt() and 0xFE) == 0xFC) return true

        val mapped = bytes.take(10).all { it == 0.toByte() } &&
            bytes[10] == 0xFF.toByte() && bytes[11] == 0xFF.toByte()
        if (mapped) return isBlockedV4(bytes.copyOfRange(12, 16))

        // IPv4-compatible, NAT64, 6to4, Teredo, and other transition ranges can
        // reach private IPv4 space on networks that translate IPv6.
        if (bytes.take(12).all { it == 0.toByte() }) return true
        if (bytes.hasPrefix(0x00, 0x64, 0xFF, 0x9B) &&
            bytes.copyOfRange(4, 12).all { it == 0.toByte() }
        ) return true
        if (bytes.hasPrefix(0x00, 0x64, 0xFF, 0x9B, 0x00, 0x01)) return true
        if (bytes.hasPrefix(0x20, 0x02)) return true
        if (bytes.hasPrefix(0x20, 0x01, 0x00, 0x00)) return true
        if (bytes.hasPrefix(0x20, 0x01, 0x0D, 0xB8)) return true
        if (bytes.hasPrefix(0x01, 0x00) && bytes.copyOfRange(2, 8).all { it == 0.toByte() }) return true
        if (bytes.hasPrefix(0x20, 0x01, 0x00, 0x02, 0x00, 0x00)) return true
        if (bytes.hasPrefix(0x20, 0x01, 0x00) &&
            (bytes[3].toInt() and 0xF0).let { it == 0x10 || it == 0x20 }
        ) return true
        if (bytes.hasPrefix(0x3F, 0xFF) && (bytes[2].toInt() and 0xF0) == 0x00) return true
        if (bytes.hasPrefix(0x5F, 0x00)) return true
        return false
    }

    private fun ByteArray.hasPrefix(vararg prefix: Int): Boolean =
        size >= prefix.size && prefix.indices.all { (this[it].toInt() and 0xFF) == prefix[it] }

    object SafeDns : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            if (isBlockedHost(hostname)) {
                throw PolicyViolationException("Downloads from local or private destinations are blocked")
            }
            val addresses = Dns.SYSTEM.lookup(hostname)
            if (addresses.isEmpty()) throw UnknownHostException(hostname)
            if (addresses.any(::isBlockedAddress)) {
                throw PolicyViolationException("Downloads from local or private destinations are blocked")
            }
            return addresses
        }
    }
}
