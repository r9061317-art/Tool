package com.example.apk

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

data class ExportedFileRecord(
    val fileName: String,
    val displayPath: String,
    val sizeBytes: Long,
    val contentUri: Uri,
    val mimeType: String,
    val timestampMs: Long = System.currentTimeMillis()
)

object DownloadsExporter {

    private const val SUBFOLDER = "RedJellyShield"

    fun saveToDownloads(
        context: Context,
        fileName: String,
        bytes: ByteArray,
        mimeType: String
    ): ExportedFileRecord {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SUBFOLDER")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Failed to create MediaStore Downloads entry")

            resolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: throw IllegalStateException("Unable to open Downloads output stream")

            val publish = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(uri, publish, null, null)

            ExportedFileRecord(
                fileName = fileName,
                displayPath = "Downloads/$SUBFOLDER/$fileName",
                sizeBytes = bytes.size.toLong(),
                contentUri = uri,
                mimeType = mimeType
            )
        } else {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                SUBFOLDER
            ).apply { mkdirs() }
            val target = File(dir, fileName)
            FileOutputStream(target).use { it.write(bytes) }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                target
            )
            ExportedFileRecord(
                fileName = fileName,
                displayPath = "AppDownloads/$SUBFOLDER/$fileName",
                sizeBytes = bytes.size.toLong(),
                contentUri = uri,
                mimeType = mimeType
            )
        }
    }

    fun shareExportedFile(context: Context, record: ExportedFileRecord) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = record.mimeType
            putExtra(Intent.EXTRA_STREAM, record.contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share ${record.fileName}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    fun openInSystemHandler(context: Context, record: ExportedFileRecord) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(record.contentUri, record.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            shareExportedFile(context, record)
        }
    }
}
