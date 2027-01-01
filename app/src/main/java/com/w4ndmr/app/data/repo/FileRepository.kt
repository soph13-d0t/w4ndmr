package com.w4ndmr.app.data.repo

import android.content.Context
import java.io.File
import java.util.Locale

enum class FileSort { NAME, SIZE, DATE }

data class FileEntry(
    val file: File,
    val isDirectory: Boolean,
    val size: Long,
    val modified: Long
)

class FileRepository(private val context: Context) {

    fun root(): File = DownloadDirs.root(context)

    fun list(dir: File, sort: FileSort): List<FileEntry> {
        if (!isRootOrInside(dir)) return emptyList()
        val children = dir.listFiles() ?: return emptyList()
        val entries = children.map {
            FileEntry(it, it.isDirectory, if (it.isDirectory) 0 else it.length(), it.lastModified())
        }
        return when (sort) {
            FileSort.NAME -> entries.sortedWith(compareByDescending<FileEntry> { it.isDirectory }
                .thenBy { it.file.name.lowercase(Locale.US) })
            FileSort.SIZE -> entries.sortedWith(compareByDescending<FileEntry> { it.isDirectory }
                .thenByDescending { it.size })
            FileSort.DATE -> entries.sortedWith(compareByDescending<FileEntry> { it.isDirectory }
                .thenByDescending { it.modified })
        }
    }

    fun isRootOrInside(file: File): Boolean = DownloadDirs.isWithin(root(), file)

    fun isInsideRoot(file: File): Boolean = DownloadDirs.isStrictlyWithin(root(), file)

    fun createFolder(parent: File, name: String): File? {
        if (!isRootOrInside(parent)) return null
        val safe = safeName(name) ?: return null
        val dir = File(parent, safe)
        if (!isRootOrInside(dir)) return null
        return if (dir.mkdirs() || dir.isDirectory) dir else null
    }

    fun rename(file: File, newName: String): File? {
        if (!isInsideRoot(file)) return null
        val safe = safeName(newName) ?: return null
        val parent = file.parentFile ?: return null
        if (!isRootOrInside(parent)) return null
        val target = File(parent, safe)
        if (!isRootOrInside(target) || target.exists()) return null
        return if (file.renameTo(target)) target else null
    }

    private fun safeName(name: String): String? {
        val safe = name.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        return safe.takeIf { it.isNotBlank() && it != "." && it != ".." }
    }

    fun delete(file: File): Boolean = isInsideRoot(file) && file.deleteRecursively()

    fun freeSpace(): Long = root().usableSpace
    fun totalSpace(): Long = root().totalSpace
    fun usedSpace(): Long = (totalSpace() - freeSpace()).coerceAtLeast(0)
}
