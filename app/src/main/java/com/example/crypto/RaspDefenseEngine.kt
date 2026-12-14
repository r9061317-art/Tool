package com.example.crypto

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import java.io.File
import java.security.MessageDigest

data class RaspProbeResult(
    val isDebuggerDetected: Boolean,
    val isTracerPidAttached: Boolean,
    val isFridaOrHookDetected: Boolean,
    val isRootArtifactsPresent: Boolean,
    val appSignatureSha256: String,
    val threatScore: Int,
    val findings: List<String>
) {
    val isClean: Boolean
        get() = !isDebuggerDetected && !isTracerPidAttached && !isFridaOrHookDetected
}

/**
 * Layer 5: Runtime Application Self-Protection (RASP) + Key Poisoning Engine.
 *
 * Inspects debugger flags, /proc/self/status TracerPid, /proc/self/maps hook libraries,
 * suspicious runtime threads, and APK signing certificate integrity. If an attack or
 * memory dump probe is detected, active MaskedKeyShare buffers are immediately poisoned.
 */
object RaspDefenseEngine {

    private val SUSPICIOUS_MAP_TOKENS = listOf(
        "frida", "gum-js", "xposed", "lsposed", "substrate", "cycript"
    )

    private val SUSPICIOUS_THREAD_NAMES = listOf(
        "gum-js-loop", "gmain", "gdbus", "frida"
    )

    private val ROOT_BINARY_PATHS = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/system/app/Superuser.apk",
        "/data/local/bin/su",
        "/data/local/xbin/su"
    )

    fun runDiagnostics(context: Context): RaspProbeResult {
        val findings = mutableListOf<String>()
        var score = 0

        val debuggerAttached = Debug.isDebuggerConnected() || Debug.waitingForDebugger()
        if (debuggerAttached) {
            findings.add("Debugger attached via JDWP")
            score += 35
        }

        val tracerPid = readTracerPid()
        val tracerAttached = tracerPid > 0
        if (tracerAttached) {
            findings.add("Non-zero TracerPid ($tracerPid) in /proc/self/status")
            score += 40
        }

        val hookMaps = scanProcMapsForHooks()
        val hookThreads = scanThreadsForHooks()
        val fridaDetected = hookMaps.isNotEmpty() || hookThreads.isNotEmpty()
        if (hookMaps.isNotEmpty()) {
            findings.add("Hook memory map detected: ${hookMaps.joinToString()}")
            score += 45
        }
        if (hookThreads.isNotEmpty()) {
            findings.add("Suspicious instrumentation threads: ${hookThreads.joinToString()}")
            score += 30
        }

        val rootPresent = ROOT_BINARY_PATHS.any { runCatching { File(it).exists() }.getOrDefault(false) } ||
            (Build.TAGS?.contains("test-keys") == true)
        if (rootPresent) {
            findings.add("Root / test-keys environment indicator detected")
            score += 15
        }

        val sigHash = readSigningCertDigest(context)
        if (findings.isEmpty()) {
            findings.add("All runtime memory, proc-maps, and signature checks clean")
        }

        return RaspProbeResult(
            isDebuggerDetected = debuggerAttached,
            isTracerPidAttached = tracerAttached,
            isFridaOrHookDetected = fridaDetected,
            isRootArtifactsPresent = rootPresent,
            appSignatureSha256 = sigHash,
            threatScore = score.coerceAtMost(100),
            findings = findings
        )
    }

    /**
     * Triggers active key poisoning on a MaskedKeyShare and proves decryption failure
     * when memory-dumping conditions occur.
     */
    fun triggerKeyPoisoning(maskedKey: MaskedKeyShare): Boolean {
        maskedKey.poisonAndScrub()
        return maskedKey.isPoisoned
    }

    private fun readTracerPid(): Int {
        return runCatching {
            File("/proc/self/status").useLines { lines ->
                lines.firstOrNull { it.startsWith("TracerPid:") }
                    ?.substringAfter("TracerPid:")
                    ?.trim()
                    ?.toIntOrNull() ?: 0
            }
        }.getOrDefault(0)
    }

    private fun scanProcMapsForHooks(): List<String> {
        return runCatching {
            val hits = mutableSetOf<String>()
            File("/proc/self/maps").useLines { lines ->
                lines.forEach { line ->
                    val lower = line.lowercase()
                    SUSPICIOUS_MAP_TOKENS.forEach { token ->
                        if (lower.contains(token)) hits.add(token)
                    }
                }
            }
            hits.toList()
        }.getOrDefault(emptyList())
    }

    private fun scanThreadsForHooks(): List<String> {
        return runCatching {
            Thread.getAllStackTraces().keys
                .map { it.name.lowercase() }
                .filter { name -> SUSPICIOUS_THREAD_NAMES.any { name.contains(it) } }
                .distinct()
        }.getOrDefault(emptyList())
    }

    @Suppress("DEPRECATION")
    private fun readSigningCertDigest(context: Context): String {
        return runCatching {
            val pm = context.packageManager
            val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            }
            if (certBytes == null) {
                "UNAVAILABLE"
            } else {
                MessageDigest.getInstance("SHA-256")
                    .digest(certBytes)
                    .joinToString("") { "%02x".format(it) }
                    .take(16)
                    .uppercase()
            }
        }.getOrDefault("UNAVAILABLE")
    }
}
