package com.w4ndmr.app.downloader

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object FilePublisher {

    data class Result(val path: String, val mediaUri: String?)

    fun publish(
        context: Context,
        source: File,
        fileName: String,
        mimeType: String,
        category: String,
        destinationDir: File
    ): Result {
        destinationDir.mkdirs()
        StorageGuard.requireSpace(destinationDir, source.length())
        val destination = File(destinationDir, fileName)
        val needsCopy = when {
            !destination.exists() -> true
            !destination.isFile -> throw IOException("Destination path is not a file")
            destination.length() == 0L -> {
                if (!destination.delete()) throw IOException("Unable to replace reserved file")
                true
            }
            destination.length() == source.length() -> false
            else -> throw IOException("Destination file already exists")
        }
        if (needsCopy) {
            val temp = File.createTempFile(".w4ndmr-", ".part", destinationDir)
            try {
                FileOutputStream(temp).use { output ->
                    source.inputStream().use { input -> input.copyTo(output) }
                    output.fd.sync()
                }
                try {
                    Files.move(temp.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE)
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(temp.toPath(), destination.toPath())
                }
            } finally {
                temp.delete()
            }
        }

        val mediaUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            publishToMediaStore(context, destination, fileName, mimeType, category)
        } else {
            null
        }
        return Result(destination.absolutePath, mediaUri?.toString())
    }

    private fun publishToMediaStore(
        context: Context,
        file: File,
        fileName: String,
        mimeType: String,
        category: String
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/w4ndmr/$category")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values) ?: return null
            try {
                resolver.openOutputStream(uri)?.use { output ->
                    file.inputStream().use { input -> input.copyTo(output) }
                } ?: throw IllegalStateException("Unable to open MediaStore output")
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } catch (error: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                null
            }
        }.getOrNull()
    }
}
