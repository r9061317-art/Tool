package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.apk.ApkAnalyzer
import com.example.apk.ApkInspectionReport
import com.example.apk.DownloadsExporter
import com.example.apk.ExportedFileRecord
import com.example.apk.SandboxEntry
import com.example.apk.SandboxThreatProbeResult
import com.example.apk.SandboxVaultManager
import com.example.crypto.CascadePreset
import com.example.crypto.RaspDefenseEngine
import com.example.crypto.RaspProbeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShieldUiState(
    val selectedApk: ApkInspectionReport? = null,
    val selectedPreset: CascadePreset = CascadePreset.OMEGA_FIVE,
    val customLayerMask: Int = CascadePreset.FLAG_ALL,
    val passphrase: String = "",
    val saveDirectlyToDownloads: Boolean = true,
    val isProcessing: Boolean = false,
    val processingLabel: String = "",
    val sandboxEntries: List<SandboxEntry> = emptyList(),
    val selectedSandboxId: String? = null,
    val lastExportRecord: ExportedFileRecord? = null,
    val raspProbe: RaspProbeResult? = null,
    val threatProbes: List<SandboxThreatProbeResult> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val effectiveLayerMask: Int
        get() = if (selectedPreset == CascadePreset.CUSTOM_MIX) {
            customLayerMask
        } else {
            selectedPreset.layerMask
        }

    val selectedSandboxEntry: SandboxEntry?
        get() = sandboxEntries.firstOrNull { it.id == selectedSandboxId } ?: sandboxEntries.firstOrNull()
}

class ShieldViewModel(application: Application) : AndroidViewModel(application) {

    private val vaultManager = SandboxVaultManager(application)
    private val _uiState = MutableStateFlow(ShieldUiState())
    val uiState: StateFlow<ShieldUiState> = _uiState.asStateFlow()

    init {
        refreshSandboxAndRasp()
    }

    fun refreshSandboxAndRasp() {
        viewModelScope.launch(Dispatchers.IO) {
            val entries = vaultManager.listEntries()
            val rasp = RaspDefenseEngine.runDiagnostics(getApplication())
            _uiState.update { state ->
                state.copy(
                    sandboxEntries = entries,
                    selectedSandboxId = state.selectedSandboxId ?: entries.firstOrNull()?.id,
                    raspProbe = rasp
                )
            }
        }
    }

    fun loadApkFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingLabel = "Inspecting APK structure & DEX/ELF headers...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            runCatching {
                ApkAnalyzer.inspectUri(getApplication(), uri)
            }.onSuccess { report ->
                _uiState.update {
                    it.copy(
                        selectedApk = report,
                        isProcessing = false,
                        processingLabel = "",
                        statusMessage = "Loaded ${report.displayName} (${report.dexCount} DEX, ${report.nativeLibs.size} .so libs)"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        processingLabel = "",
                        errorMessage = err.message ?: "Failed to read APK file"
                    )
                }
            }
        }
    }

    fun loadHostAppApk() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingLabel = "Reading host APK from application bundle...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            runCatching {
                ApkAnalyzer.inspectHostAppApk(getApplication())
            }.onSuccess { report ->
                _uiState.update {
                    it.copy(
                        selectedApk = report,
                        isProcessing = false,
                        processingLabel = "",
                        statusMessage = "Loaded Host APK (${report.dexCount} DEX, entropy ${report.shannonEntropy})"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        processingLabel = "",
                        errorMessage = err.message ?: "Unable to inspect host APK"
                    )
                }
            }
        }
    }

    fun selectPreset(preset: CascadePreset) {
        _uiState.update {
            it.copy(
                selectedPreset = preset,
                customLayerMask = if (preset == CascadePreset.CUSTOM_MIX) it.customLayerMask else preset.layerMask
            )
        }
    }

    fun toggleCustomLayer(flag: Int) {
        _uiState.update { state ->
            val updated = state.customLayerMask xor flag
            val safeMask = if ((updated and (CascadePreset.FLAG_AES_GCM or CascadePreset.FLAG_CHACHA_XOR)) == 0) {
                updated or CascadePreset.FLAG_AES_GCM
            } else {
                updated
            }
            state.copy(
                selectedPreset = CascadePreset.CUSTOM_MIX,
                customLayerMask = safeMask
            )
        }
    }

    fun updatePassphrase(value: String) {
        _uiState.update { it.copy(passphrase = value) }
    }

    fun toggleSaveToDownloads(enabled: Boolean) {
        _uiState.update { it.copy(saveDirectlyToDownloads = enabled) }
    }

    fun encryptAndProtect() {
        val current = _uiState.value
        val apk = current.selectedApk ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingLabel = "Running 5-Layer Crypto Cascade & sealing vault...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            runCatching {
                vaultManager.protectAndStage(
                    report = apk,
                    layerMask = current.effectiveLayerMask,
                    passphrase = current.passphrase,
                    saveToDownloads = current.saveDirectlyToDownloads
                )
            }.onSuccess { (entry, exported) ->
                val updatedEntries = vaultManager.listEntries()
                val msg = if (exported != null) {
                    "Encrypted & saved to ${exported.displayPath} (Entropy ${entry.protectedEntropy})"
                } else {
                    "Staged in Sandbox Vault (Entropy ${entry.protectedEntropy})"
                }
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        processingLabel = "",
                        sandboxEntries = updatedEntries,
                        selectedSandboxId = entry.id,
                        lastExportRecord = exported,
                        statusMessage = msg
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        processingLabel = "",
                        errorMessage = err.message ?: "Encryption cascade failed"
                    )
                }
            }
        }
    }

    fun selectSandboxEntry(id: String) {
        _uiState.update { it.copy(selectedSandboxId = id, threatProbes = emptyList()) }
    }

    fun runSandboxThreatTest(passphraseInput: String) {
        val entry = _uiState.value.selectedSandboxEntry ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingLabel = "Running RASP, Frida hook, & Key Poisoning probes...",
                    errorMessage = null
                )
            }
            runCatching {
                vaultManager.runSandboxThreatSimulation(entry, passphraseInput)
            }.onSuccess { (rasp, probes) ->
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        processingLabel = "",
                        raspProbe = rasp,
                        threatProbes = probes,
                        statusMessage = "${probes.count { p -> p.blocked }}/${probes.size} attack simulations blocked in Sandbox"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        processingLabel = "",
                        errorMessage = err.message ?: "Sandbox probe error"
                    )
                }
            }
        }
    }

    fun exportInstallableApkFromSandbox(passphraseInput: String) {
        val entry = _uiState.value.selectedSandboxEntry ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingLabel = "Verifying SHA-256 & exporting installable APK to Downloads...",
                    errorMessage = null
                )
            }
            runCatching {
                vaultManager.unlockAndExportInstallableApk(entry, passphraseInput)
            }.onSuccess { (report, exported) ->
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        processingLabel = "",
                        lastExportRecord = exported,
                        statusMessage = "Verified ${report.displayName} saved to ${exported.displayPath}"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        processingLabel = "",
                        errorMessage = err.message ?: "Sandbox unlock failed — check passphrase"
                    )
                }
            }
        }
    }

    fun deleteSandboxEntry(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            vaultManager.deleteEntry(id)
            val entries = vaultManager.listEntries()
            _uiState.update {
                it.copy(
                    sandboxEntries = entries,
                    selectedSandboxId = entries.firstOrNull()?.id,
                    statusMessage = "Removed item from Sandbox Vault"
                )
            }
        }
    }

    fun openLastExport() {
        val record = _uiState.value.lastExportRecord ?: return
        DownloadsExporter.openInSystemHandler(getApplication(), record)
    }

    fun shareLastExport() {
        val record = _uiState.value.lastExportRecord ?: return
        DownloadsExporter.shareExportedFile(getApplication(), record)
    }

    fun clearBanners() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }
}
