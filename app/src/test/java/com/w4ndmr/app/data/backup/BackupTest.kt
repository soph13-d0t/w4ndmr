package com.w4ndmr.app.data.backup

import com.w4ndmr.app.data.db.Bookmark
import com.w4ndmr.app.data.db.FilterSource
import com.w4ndmr.app.data.db.HistoryEntry
import com.w4ndmr.app.data.db.SiteSetting
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {

    private val password = "correct horse".toCharArray()

    @Test
    fun `round trips a payload`() {
        val plain = "hello w4ndmr".toByteArray()
        val encrypted = BackupCrypto.encrypt(plain, password)
        assertTrue(BackupCrypto.isBackupFile(encrypted))
        assertArrayEquals(plain, BackupCrypto.decrypt(encrypted, password))
    }

    @Test
    fun `encrypts with a fresh salt and iv each time`() {
        val plain = "same input".toByteArray()
        val first = BackupCrypto.encrypt(plain, password)
        val second = BackupCrypto.encrypt(plain, password)
        assertFalse(first.contentEquals(second))
    }

    @Test
    fun `rejects a wrong password`() {
        val encrypted = BackupCrypto.encrypt("secret".toByteArray(), password)
        assertThrows(Exception::class.java) {
            BackupCrypto.decrypt(encrypted, "wrong password".toCharArray())
        }
    }

    @Test
    fun `rejects tampered data`() {
        val encrypted = BackupCrypto.encrypt("secret".toByteArray(), password)
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
        assertThrows(Exception::class.java) {
            BackupCrypto.decrypt(encrypted, password)
        }
    }

    @Test
    fun `recognises foreign files`() {
        assertFalse(BackupCrypto.isBackupFile("not a backup".toByteArray()))
        assertThrows(IllegalArgumentException::class.java) {
            BackupCrypto.decrypt("not a backup".toByteArray(), password)
        }
    }

    @Test
    fun `requires a password`() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupCrypto.encrypt("x".toByteArray(), CharArray(0))
        }
    }
}

class BackupPayloadTest {

    private val payload = BackupPayload(
        createdAt = 1_700_000_000_000,
        bookmarks = listOf(
            Bookmark(title = "Example", url = "https://example.com", folder = "Reading", createdAt = 11)
        ),
        history = listOf(
            HistoryEntry(title = "Example", url = "https://example.com", visitedAt = 22, visitCount = 3)
        ),
        siteSettings = listOf(
            SiteSetting(host = "example.com", javaScript = false, images = true, updatedAt = 33)
        ),
        filterSources = listOf(
            FilterSource(title = "EasyList", url = "https://easylist.to/easylist/easylist.txt")
        ),
        settings = mapOf("theme" to "DARK", "segments" to "8")
    )

    @Test
    fun `json round trip keeps every section`() {
        val restored = BackupPayload.fromJson(payload.toJson())
        assertEquals(payload.bookmarks, restored.bookmarks)
        assertEquals(payload.history, restored.history)
        assertEquals(payload.siteSettings, restored.siteSettings)
        assertEquals(1, restored.filterSources.size)
        assertEquals("EasyList", restored.filterSources.single().title)
        assertEquals(payload.settings, restored.settings)
        assertEquals(BackupPayload.CURRENT_VERSION, restored.version)
    }

    @Test
    fun `missing optional flags stay null`() {
        val restored = BackupPayload.fromJson(payload.toJson())
        val setting = restored.siteSettings.single()
        assertEquals(false, setting.javaScript)
        assertEquals(true, setting.images)
        assertNull(setting.desktopMode)
        assertNull(setting.adBlock)
    }

    @Test
    fun `rejects an unknown version`() {
        val json = payload.toJson().replace("\"version\":1", "\"version\":99")
        assertThrows(IllegalArgumentException::class.java) { BackupPayload.fromJson(json) }
    }
}
