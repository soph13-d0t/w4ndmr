package com.w4ndmr.app.data.repo

import android.content.Context
import android.os.Environment
import java.io.File
import java.nio.file.Files

object DownloadDirs {
    fun root(context: Context, subdir: String = ""): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "downloads")
        return resolveRoot(base, subdir).also { it.mkdirs() }
    }

    fun normalizeSubdir(value: String): String {
        val trimmed = value.trim()
        if (trimmed.isEmpty() || trimmed.any { it == '\u0000' || it == '\\' }) return ""
        val parts = trimmed.split('/')
        if (parts.any { it.isBlank() || it == "." || it == ".." }) return ""
        return parts.joinToString("/")
    }

    fun resolveRoot(base: File, subdir: String): File {
        val baseDir = canonical(base) ?: base.absoluteFile
        val normalized = normalizeSubdir(subdir)
        if (normalized.isEmpty()) return baseDir
        return runCatching {
            val requested = File(baseDir, normalized)
            val candidate = requested.canonicalFile
            if (candidate.path.startsWith(baseDir.path + File.separator) &&
                !hasSymlink(baseDir, requested)
            ) candidate else baseDir
        }.getOrDefault(baseDir)
    }

    fun isWithin(root: File, file: File): Boolean {
        val rootDir = canonical(root) ?: return false
        val target = canonical(file) ?: return false
        if (target != rootDir && !target.path.startsWith(rootDir.path + File.separator)) return false
        return !hasSymlink(rootDir, file)
    }

    fun isStrictlyWithin(root: File, file: File): Boolean {
        val rootDir = canonical(root) ?: return false
        val target = canonical(file) ?: return false
        if (target == rootDir || !target.path.startsWith(rootDir.path + File.separator)) return false
        return !hasSymlink(rootDir, file)
    }

    private fun hasSymlink(root: File, file: File): Boolean = runCatching {
        val rootPath = root.toPath()
        val path = file.absoluteFile.toPath().normalize()
        val relative = rootPath.relativize(path)
        if (relative.startsWith("..")) return@runCatching true
        var current = rootPath
        for (part in relative) {
            current = current.resolve(part)
            if (Files.isSymbolicLink(current)) return@runCatching true
        }
        false
    }.getOrDefault(true)

    private fun canonical(file: File): File? = runCatching { file.canonicalFile }.getOrNull()
}
