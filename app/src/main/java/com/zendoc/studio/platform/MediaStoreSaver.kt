package com.zendoc.studio.platform

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SavedFileInfo(
    val displayName: String,
    val uri: Uri
)

/**
 * Zero-permission saving & sharing:
 * - Saves to Pictures/ZenDoc via MediaStore (no storage permission needed on API 29+,
 *   falls back to app-specific external pictures dir on API 26-28 without requiring permissions).
 * - Shares via FileProvider cache URI.
 */
object MediaStoreSaver {

    fun saveJpegToGallery(
        context: Context,
        jpegBytes: ByteArray,
        prefix: String
    ): SavedFileInfo {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safePrefix = prefix.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28)
        val fileName = "ZenDoc_${safePrefix}_${timestamp}.jpg"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/ZenDoc"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("MediaStore insert returned null")

            resolver.openOutputStream(uri)?.use { out ->
                out.write(jpegBytes)
            } ?: error("Unable to open MediaStore output stream")

            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)

            return SavedFileInfo(displayName = fileName, uri = uri)
        } else {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                "ZenDoc"
            ).apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeBytes(jpegBytes)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            return SavedFileInfo(displayName = fileName, uri = uri)
        }
    }

    fun buildShareIntent(
        context: Context,
        jpegBytes: ByteArray,
        prefix: String
    ): Intent {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Clean old temp files so cache never grows
        exportDir.listFiles()?.forEach { it.delete() }

        val safePrefix = prefix.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28)
        val tempFile = File(exportDir, "ZenDoc_${safePrefix}.jpg")
        tempFile.writeBytes(jpegBytes)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )

        return Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
