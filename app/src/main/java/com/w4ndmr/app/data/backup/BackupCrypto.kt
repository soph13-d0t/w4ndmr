package com.w4ndmr.app.data.backup

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password based encryption for backup files. Format:
 * magic (9 bytes) | salt (16) | iv (12) | AES-256-GCM ciphertext.
 * The password never leaves the device and is not stored anywhere.
 */
object BackupCrypto {

    private val MAGIC = "W4NDMRBK1".toByteArray(Charsets.US_ASCII)
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256

    private val random = SecureRandom()

    fun isBackupFile(data: ByteArray): Boolean =
        data.size > MAGIC.size + SALT_BYTES + IV_BYTES &&
            MAGIC.indices.all { data[it] == MAGIC[it] }

    fun encrypt(plain: ByteArray, password: CharArray): ByteArray {
        require(password.isNotEmpty()) { "A password is required" }
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            deriveKey(password, salt),
            GCMParameterSpec(TAG_BITS, iv)
        )
        val cipherText = cipher.doFinal(plain)
        return ByteBuffer.allocate(MAGIC.size + SALT_BYTES + IV_BYTES + cipherText.size)
            .put(MAGIC)
            .put(salt)
            .put(iv)
            .put(cipherText)
            .array()
    }

    fun decrypt(data: ByteArray, password: CharArray): ByteArray {
        require(isBackupFile(data)) { "Not a w4ndmr backup file" }
        val buffer = ByteBuffer.wrap(data)
        buffer.position(MAGIC.size)
        val salt = ByteArray(SALT_BYTES).also { buffer.get(it) }
        val iv = ByteArray(IV_BYTES).also { buffer.get(it) }
        val cipherText = ByteArray(buffer.remaining()).also { buffer.get(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            deriveKey(password, salt),
            GCMParameterSpec(TAG_BITS, iv)
        )
        return cipher.doFinal(cipherText)
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val key = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(key, "AES")
    }
}
