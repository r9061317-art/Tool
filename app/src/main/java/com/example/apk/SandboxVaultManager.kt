package com.example.apk

import android.content.Context
import com.example.crypto.AndroidKeystoreAesGcmProvider
import com.example.crypto.CascadePreset
import com.example.crypto.CryptoCascadeEngine
import com.example.crypto.EncryptionTelemetry
import com.example.crypto.RaspDefenseEngine
import com.example.crypto.RaspProbeResult
import java.io.File
import java.util.Properties

data class SandboxEntry(
    val id: String,
    val originalName: String,
    val packageName: String,
    val protectedFileName: String,
    val layerMask: Int,
    val originalSizeBytes: Long,
    val protectedSizeBytes: Long,
    val originalEntropy: Double,
    val protectedEntropy: Double,
    val originalSha256: String,
    val protectedSha256: String,
    val activeChain: List<String>,
    val hardwareKeystoreUsed: Boolean,
    val usesPassphrase: Boolean,
    val createdAtMs: Long,
    val downloadsPath: String
)

data class SandboxThreatProbeResult(
    val probeName: String,
    val blocked: Boolean,
    val detail: String,
    val timestampMs: Long = System.currentTimeMillis()
)

class SandboxVaultManager(private val context: Context) {

    private val vaultDir: File
        get() = File(context.filesDir, "sandbox_vault").apply { mkdirs() }

    private val keyProvider by lazy { AndroidKeystoreAesGcmProvider() }
    private val engine by lazy { CryptoCascadeEngine(keyProvider) }

    fun protectAndStage(
        report: ApkInspectionReport,
        layerMask: Int,
        passphrase: String,
        saveToDownloads: Boolean
    ): Pair<SandboxEntry, ExportedFileRecord?> {
        val result = engine.encrypt(
            plaintextApk = report.rawBytes,
            layerMask = layerMask,
            passphrase = passphrase,
            simulatePoisonAttack = false
        )
        val baseName = report.displayName
            .substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val id = "${System.currentTimeMillis()}"
        val protectedFileName = "${baseName}_shielded_${id.takeLast(4)}.rjshield"

        val vaultFile = File(vaultDir, "$id.rjshield")
        vaultFile.writeBytes(result.containerBytes)

        val exportRecord = if (saveToDownloads) {
            DownloadsExporter.saveToDownloads(
                context = context,
                fileName = protectedFileName,
                bytes = result.containerBytes,
                mimeType = "application/octet-stream"
            )
        } else {
            null
        }

        val entry = SandboxEntry(
            id = id,
            originalName = report.displayName,
            packageName = report.packageName,
            protectedFileName = protectedFileName,
            layerMask = result.telemetry.layerMask,
            originalSizeBytes = result.telemetry.originalSizeBytes,
            protectedSizeBytes = result.telemetry.protectedSizeBytes,
            originalEntropy = result.telemetry.originalEntropy,
            protectedEntropy = result.telemetry.protectedEntropy,
            originalSha256 = result.telemetry.originalSha256,
            protectedSha256 = result.telemetry.protectedSha256,
            activeChain = result.telemetry.activeCipherChain,
            hardwareKeystoreUsed = result.telemetry.hardwareKeystoreUsed,
            usesPassphrase = passphrase.isNotEmpty(),
            createdAtMs = id.toLong(),
            downloadsPath = exportRecord?.displayPath ?: "Sandbox Vault Only"
        )
        saveMetadata(entry)
        return entry to exportRecord
    }

    fun listEntries(): List<SandboxEntry> {
        val metaFiles = vaultDir.listFiles { f -> f.name.endsWith(".meta") } ?: return emptyList()
        return metaFiles.mapNotNull { readMetadata(it) }
            .filter { File(vaultDir, "${it.id}.rjshield").exists() }
            .sortedByDescending { it.createdAtMs }
    }

    fun deleteEntry(id: String) {
        File(vaultDir, "$id.rjshield").delete()
        File(vaultDir, "$id.meta").delete()
    }

    fun unlockAndExportInstallableApk(
        entry: SandboxEntry,
        passphrase: String
    ): Pair<ApkInspectionReport, ExportedFileRecord> {
        val container = File(vaultDir, "${entry.id}.rjshield").readBytes()
        val restoredBytes = engine.decrypt(
            containerBytes = container,
            passphrase = passphrase,
            simulatePoisonAttack = false
        )
        val report = ApkAnalyzer.inspectBytes(context, entry.originalName, restoredBytes)
        val cleanName = entry.originalName
            .substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9._-]"), "_") + "_verified.apk"

        val exported = DownloadsExporter.saveToDownloads(
            context = context,
            fileName = cleanName,
            bytes = restoredBytes,
            mimeType = "application/vnd.android.package-archive"
        )
        return report to exported
    }

    fun runSandboxThreatSimulation(
        entry: SandboxEntry,
        passphrase: String
    ): Pair<RaspProbeResult, List<SandboxThreatProbeResult>> {
        val rasp = RaspDefenseEngine.runDiagnostics(context)
        val container = File(vaultDir, "${entry.id}.rjshield").readBytes()
        val probes = mutableListOf<SandboxThreatProbeResult>()

        // Probe 1: Live Memory Dump / Key Poisoning Simulation
        val poisonOutcome = runCatching {
            engine.decrypt(
                containerBytes = container,
                passphrase = passphrase,
                simulatePoisonAttack = true
            )
        }
        probes.add(
            SandboxThreatProbeResult(
                probeName = "L3/L5: Live RAM Dump + Key Poisoning",
                blocked = poisonOutcome.isFailure,
                detail = poisonOutcome.exceptionOrNull()?.message
                    ?: "Unexpectedly succeeded without poisoning"
            )
        )

        // Probe 2: Tampered Byte Flip / Binary Patching Test
        val tampered = container.copyOf()
        val midIdx = (tampered.size / 2).coerceAtLeast(32)
        tampered[midIdx] = (tampered[midIdx].toInt() xor 0xFF).toByte()
        val tamperOutcome = runCatching {
            engine.decrypt(
                containerBytes = tampered,
                passphrase = passphrase,
                simulatePoisonAttack = false
            )
        }
        probes.add(
            SandboxThreatProbeResult(
                probeName = "L1/L5: Binary Patch & HMAC-SHA512 Check",
                blocked = tamperOutcome.isFailure,
                detail = tamperOutcome.exceptionOrNull()?.message ?: "Tamper was not rejected"
            )
        )

        // Probe 3: Wrong Passphrase / Brute Key Extraction Test
        val wrongKeyOutcome = runCatching {
            engine.decrypt(
                containerBytes = container,
                passphrase = "${passphrase}_invalid_probe",
                simulatePoisonAttack = false
            )
        }
        probes.add(
            SandboxThreatProbeResult(
                probeName = "L2: White-Box & AEAD Auth Rejection",
                blocked = wrongKeyOutcome.isFailure,
                detail = wrongKeyOutcome.exceptionOrNull()?.message ?: "Wrong key accepted"
            )
        )

        // Probe 4: Static Magic Header Scan (PK\x03\x04 / dex\n035 absence)
        val hasRawZipMagic = container.size > 4 &&
            container[0] == 0x50.toByte() && container[1] == 0x4B.toByte()
        probes.add(
            SandboxThreatProbeResult(
                probeName = "L4: Static DEX/ZIP Magic Stripping",
                blocked = !hasRawZipMagic,
                detail = if (!hasRawZipMagic) {
                    "APK/DEX headers eliminated; entropy ${entry.protectedEntropy} bits/byte"
                } else {
                    "Plaintext PKZIP header exposed"
                }
            )
        )

        return rasp to probes
    }

    private fun saveMetadata(entry: SandboxEntry) {
        val props = Properties().apply {
            setProperty("id", entry.id)
            setProperty("originalName", entry.originalName)
            setProperty("packageName", entry.packageName)
            setProperty("protectedFileName", entry.protectedFileName)
            setProperty("layerMask", entry.layerMask.toString())
            setProperty("originalSizeBytes", entry.originalSizeBytes.toString())
            setProperty("protectedSizeBytes", entry.protectedSizeBytes.toString())
            setProperty("originalEntropy", entry.originalEntropy.toString())
            setProperty("protectedEntropy", entry.protectedEntropy.toString())
            setProperty("originalSha256", entry.originalSha256)
            setProperty("protectedSha256", entry.protectedSha256)
            setProperty("activeChain", entry.activeChain.joinToString("|"))
            setProperty("hardwareKeystoreUsed", entry.hardwareKeystoreUsed.toString())
            setProperty("usesPassphrase", entry.usesPassphrase.toString())
            setProperty("createdAtMs", entry.createdAtMs.toString())
            setProperty("downloadsPath", entry.downloadsPath)
        }
        File(vaultDir, "${entry.id}.meta").outputStream().use {
            props.store(it, "RedJelly Shield Sandbox Metadata")
        }
    }

    private fun readMetadata(file: File): SandboxEntry? {
        return runCatching {
            val props = Properties().apply {
                file.inputStream().use { load(it) }
            }
            SandboxEntry(
                id = props.getProperty("id"),
                originalName = props.getProperty("originalName"),
                packageName = props.getProperty("packageName"),
                protectedFileName = props.getProperty("protectedFileName"),
                layerMask = props.getProperty("layerMask").toInt(),
                originalSizeBytes = props.getProperty("originalSizeBytes").toLong(),
                protectedSizeBytes = props.getProperty("protectedSizeBytes").toLong(),
                originalEntropy = props.getProperty("originalEntropy").toDouble(),
                protectedEntropy = props.getProperty("protectedEntropy").toDouble(),
                originalSha256 = props.getProperty("originalSha256"),
                protectedSha256 = props.getProperty("protectedSha256"),
                activeChain = props.getProperty("activeChain", "")
                    .split("|")
                    .filter { it.isNotBlank() },
                hardwareKeystoreUsed = props.getProperty("hardwareKeystoreUsed", "false").toBoolean(),
                usesPassphrase = props.getProperty("usesPassphrase", "false").toBoolean(),
                createdAtMs = props.getProperty("createdAtMs").toLong(),
                downloadsPath = props.getProperty("downloadsPath", "Sandbox Vault")
            )
        }.getOrNull()
    }
}
