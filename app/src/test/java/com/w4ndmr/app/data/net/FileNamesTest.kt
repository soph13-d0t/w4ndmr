package com.w4ndmr.app.data.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileNamesTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun sanitizeKeepsNamesWithinUtf8ByteLimit() {
        val safe = FileNames.sanitize("😀".repeat(100) + ".mp4")

        assertTrue(safe.toByteArray(Charsets.UTF_8).size <= 180)
        assertTrue(safe.endsWith(".mp4"))
    }

    @Test
    fun sanitizeRemovesPathSeparators() {
        assertEquals("folder_file.txt", FileNames.sanitize("folder/file.txt"))
    }

    @Test
    fun reserveCreatesUniqueFilesAtomically() {
        val dir = temp.newFolder("downloads")
        val first = FileNames.reserve(dir, "clip.mp4")
        val second = FileNames.reserve(dir, "clip.mp4")

        assertTrue(first.exists())
        assertTrue(second.exists())
        assertNotEquals(first.name, second.name)
        assertEquals(0L, first.length())
    }

    @Test
    fun reserveKeepsSuffixedNamesWithinByteLimit() {
        val dir = temp.newFolder("downloads")
        val first = FileNames.reserve(dir, "😀".repeat(100) + ".mp4")
        val second = FileNames.reserve(dir, "😀".repeat(100) + ".mp4")

        assertTrue(first.name.toByteArray(Charsets.UTF_8).size <= 180)
        assertTrue(second.name.toByteArray(Charsets.UTF_8).size <= 180)
        assertTrue(second.name.endsWith(".mp4"))
    }
}
