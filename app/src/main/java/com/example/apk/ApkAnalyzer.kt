package com.example.apk

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.crypto.CryptoCascadeEngine
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

data class ApkInspectionReport(
    val displayName: String,
    val packageName: String,
    val versionName: String,
    val sizeBytes: Long,
    val sha256: String,
    val shannonEntropy: Double,
    val dexCount: Int,
    val nativeAbis: List<String>,
    val nativeLibs: List<String>,
    val declaredPermissions: List<String>,
    val totalZipEntries: Int,
    val hasSignatureFiles: Boolean,
    val isValidApkArchive: Boolean,
    val rawBytes: ByteArray
)

object ApkAnalyzer {

    fun inspectUri(context: Context, uri: Uri): ApkInspectionReport {
        val displayName = resolveDisplayName(context, uri)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Unable to read selected file")
        return inspectBytes(context, displayName, bytes)
    }

    fun inspectHostAppApk(context: Context): ApkInspectionReport {
        val apkPath = context.applicationInfo.sourceDir
        val file = File(apkPath)
        val bytes = file.readBytes()
        return inspectBytes(context, "RedJelly_Host_Sample.apk", bytes)
    }

    fun inspectBytes(
        context: Context,
        displayName: String,
        bytes: ByteArray
    ): ApkInspectionReport {
        var dexCount = 0
        var hasManifest = false
        var hasSignatureFiles = false
        var totalEntries = 0
        val abis = mutableSetOf<String>()
        val soLibs = mutableSetOf<String>()

        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    totalEntries++
                    val name = entry.name
                    when {
                        name.matches(Regex("^classes\\d*\\.dex$")) -> dexCount++
                        name == "AndroidManifest.xml" -> hasManifest = true
                        name.startsWith("META-INF/") &&
                            (name.endsWith(".RSA") || name.endsWith(".EC") || name.endsWith(".DSA") || name.endsWith(".SF")) -> {
                            hasSignatureFiles = true
                        }
                        name.startsWith("lib/") && name.endsWith(".so") -> {
                            val parts = name.split("/")
                            if (parts.size >= 3) {
                                abis.add(parts[1])
                                soLibs.add(parts.last())
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        // Extract PackageInfo using a temporary cache file
        var pkgName = "Unknown package"
        var verName = "1.0"
        val permissions = mutableListOf<String>()
        val tempFile = File(context.cacheDir, "inspect_tmp_${System.currentTimeMillis()}.apk")
        try {
            FileOutputStream(tempFile).use { it.write(bytes) }
            @Suppress("DEPRECATION")
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    tempFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                context.packageManager.getPackageArchiveInfo(
                    tempFile.absolutePath,
                    PackageManager.GET_PERMISSIONS
                )
            }
            if (pkgInfo != null) {
                pkgName = pkgInfo.packageName ?: pkgName
                verName = pkgInfo.versionName ?: verName
                pkgInfo.requestedPermissions?.let { permissions.addAll(it.toList()) }
            }
        } finally {
            tempFile.delete()
        }

        val isZipHeader = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()

        return ApkInspectionReport(
            displayName = displayName,
            packageName = pkgName,
            versionName = verName,
            sizeBytes = bytes.size.toLong(),
            sha256 = CryptoCascadeEngine.sha256Hex(bytes),
            shannonEntropy = CryptoCascadeEngine.calculateShannonEntropy(bytes),
            dexCount = dexCount,
            nativeAbis = abis.sorted(),
            nativeLibs = soLibs.sorted().take(12),
            declaredPermissions = permissions.take(15),
            totalZipEntries = totalEntries,
            hasSignatureFiles = hasSignatureFiles,
            isValidApkArchive = isZipHeader && hasManifest && dexCount > 0,
            rawBytes = bytes
        )
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "selected_package.apk"
    }
}
