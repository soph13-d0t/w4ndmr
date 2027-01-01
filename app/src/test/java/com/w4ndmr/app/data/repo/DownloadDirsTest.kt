package com.w4ndmr.app.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class DownloadDirsTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun normalizeSubdirAllowsNestedRelativeFolders() {
        assertEquals("media/2026", DownloadDirs.normalizeSubdir(" media/2026 "))
    }

    @Test
    fun normalizeSubdirRejectsTraversalAndAbsolutePaths() {
        assertEquals("", DownloadDirs.normalizeSubdir("../outside"))
        assertEquals("", DownloadDirs.normalizeSubdir("media/../../outside"))
        assertEquals("", DownloadDirs.normalizeSubdir("/absolute"))
        assertEquals("", DownloadDirs.normalizeSubdir("media\\windows"))
        assertEquals("", DownloadDirs.normalizeSubdir("media//nested"))
    }

    @Test
    fun resolveRootStaysInsideBaseDirectory() {
        val base = temp.newFolder("downloads")
        val outside = temp.newFolder("outside")

        assertEquals(
            File(base, "media").canonicalFile,
            DownloadDirs.resolveRoot(base, "media")
        )
        assertEquals(base.canonicalFile, DownloadDirs.resolveRoot(base, "../outside"))
        assertEquals(base.canonicalFile, DownloadDirs.resolveRoot(base, outside.absolutePath))
    }

    @Test
    fun containmentAllowsRootAndDescendantsOnly() {
        val root = temp.newFolder("downloads")
        val child = File(root, "media/2026").apply { mkdirs() }
        val sibling = temp.newFolder("downloads-other")
        val outside = temp.newFolder("outside")

        assertTrue(DownloadDirs.isWithin(root, root))
        assertTrue(DownloadDirs.isWithin(root, child))
        assertFalse(DownloadDirs.isWithin(root, sibling))
        assertFalse(DownloadDirs.isWithin(root, outside))
        assertFalse(DownloadDirs.isWithin(root, File(root, "../outside")))
    }

    @Test
    fun rejectsSymbolicLinksInsideRoot() {
        val root = temp.newFolder("downloads")
        val inside = File(root, "inside").apply { mkdirs() }
        val outside = temp.newFolder("outside")
        val insideLink = File(root, "inside-link")
        val outsideLink = File(root, "outside-link")
        val created = runCatching {
            Files.createSymbolicLink(insideLink.toPath(), inside.toPath())
            Files.createSymbolicLink(outsideLink.toPath(), outside.toPath())
        }.isSuccess
        assumeTrue("Symbolic links are not supported on this filesystem", created)

        assertFalse(DownloadDirs.isWithin(root, insideLink))
        assertFalse(DownloadDirs.isStrictlyWithin(root, insideLink))
        assertFalse(DownloadDirs.isWithin(root, outsideLink))
        assertFalse(DownloadDirs.isWithin(root, File(insideLink, "child")))
        assertEquals(root.canonicalFile, DownloadDirs.resolveRoot(root, "inside-link"))
    }

    @Test
    fun strictContainmentRejectsRoot() {
        val root = temp.newFolder("downloads")
        val child = File(root, "media").apply { mkdirs() }

        assertFalse(DownloadDirs.isStrictlyWithin(root, root))
        assertTrue(DownloadDirs.isStrictlyWithin(root, child))
        assertFalse(DownloadDirs.isStrictlyWithin(root, temp.newFolder("outside")))
    }
}
