package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.crypto.CascadePreset
import com.example.ui.ShieldUiState
import com.example.ui.components.JellyStatusPill
import com.example.ui.components.RedJellyButton
import com.example.ui.components.RedJellyCard
import com.example.ui.theme.LocalRedJellyPalette
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EncryptorScreen(
    uiState: ShieldUiState,
    onPickApkClick: () -> Unit,
    onLoadHostApkClick: () -> Unit,
    onSelectPreset: (CascadePreset) -> Unit,
    onToggleCustomLayer: (Int) -> Unit,
    onPassphraseChange: (String) -> Unit,
    onToggleSaveToDownloads: (Boolean) -> Unit,
    onEncryptClick: () -> Unit,
    onOpenExportedClick: () -> Unit,
    onShareExportedClick: () -> Unit,
    onNavigateToSandbox: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRedJellyPalette.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero Banner Card
        item {
            RedJellyCard(
                modifier = Modifier.widthIn(max = 680.dp),
                glowActive = true,
                contentPadding = PaddingValues(0.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_jelly_shield_hero_1797252235330),
                        contentDescription = "RedJelly Shield 5-layer encryption core",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        palette.voidBackdrop.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            JellyStatusPill(
                                label = if (uiState.raspProbe?.isClean == true) "RASP ARMED" else "CHECK RASP",
                                accentColor = if (uiState.raspProbe?.isClean == true) palette.emeraldSafe else palette.amberWarn,
                                backgroundColor = if (uiState.raspProbe?.isClean == true) palette.emeraldBg else palette.amberBg,
                                leadingIcon = Icons.Default.VerifiedUser
                            )
                            JellyStatusPill(
                                label = "5-LAYER CASCADE",
                                accentColor = palette.primaryBright,
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "RedJelly APK Shield",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "AES-256-GCM • White-Box • ChaCha20 XOR • Structural • RASP",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Status / Error Banner
        item {
            AnimatedVisibility(visible = uiState.statusMessage != null || uiState.errorMessage != null) {
                val isError = uiState.errorMessage != null
                RedJellyCard(
                    modifier = Modifier.widthIn(max = 680.dp),
                    glowActive = !isError
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isError) Icons.Default.Security else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (isError) palette.crimsonAlert else palette.emeraldSafe,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = uiState.errorMessage ?: uiState.statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Step 1: Select APK Target
        item {
            RedJellyCard(
                modifier = Modifier.widthIn(max = 680.dp),
                testTag = "apk_selector_card"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Android,
                            contentDescription = null,
                            tint = palette.primaryBright,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "1. Target APK Package",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (uiState.selectedApk != null) {
                        JellyStatusPill(
                            label = if (uiState.selectedApk.isValidApkArchive) "VALID APK" else "BINARY",
                            accentColor = palette.emeraldSafe,
                            backgroundColor = palette.emeraldBg
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RedJellyButton(
                        text = "Pick APK",
                        onClick = onPickApkClick,
                        icon = Icons.Default.FolderOpen,
                        modifier = Modifier.weight(1f),
                        testTag = "pick_apk_button"
                    )
                    RedJellyButton(
                        text = "Host APK",
                        onClick = onLoadHostApkClick,
                        icon = Icons.Default.Shield,
                        isSecondary = true,
                        modifier = Modifier.weight(1f),
                        testTag = "load_host_apk_button"
                    )
                }

                val apk = uiState.selectedApk
                if (apk != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(16.dp)
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = apk.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${apk.packageName} • v${apk.versionName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryBright
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            JellyStatusPill(
                                label = formatSize(apk.sizeBytes),
                                accentColor = MaterialTheme.colorScheme.onSurface,
                                backgroundColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            JellyStatusPill(
                                label = "${apk.dexCount} DEX",
                                accentColor = MaterialTheme.colorScheme.onSurface,
                                backgroundColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            JellyStatusPill(
                                label = "${apk.nativeLibs.size} .SO LIBS",
                                accentColor = MaterialTheme.colorScheme.onSurface,
                                backgroundColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            JellyStatusPill(
                                label = "ENTROPY ${apk.shannonEntropy}",
                                accentColor = palette.amberWarn,
                                backgroundColor = palette.amberBg
                            )
                        }
                        if (apk.nativeAbis.isNotEmpty()) {
                            Text(
                                text = "ABIs: ${apk.nativeAbis.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Select any .apk from device storage or load the Host APK to inspect DEX/NDK structure and apply the 5-layer cascade.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Step 2: Combinable Encryption Cascade
        item {
            RedJellyCard(
                modifier = Modifier.widthIn(max = 680.dp),
                testTag = "cascade_combiner_card"
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = palette.primaryBright,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "2. Cipher Cascade Combination",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CascadePreset.entries.forEach { preset ->
                        val selected = uiState.selectedPreset == preset
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preset_${preset.name.lowercase()}")
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                                )
                                .border(
                                    1.dp,
                                    if (selected) palette.primaryBright else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { onSelectPreset(preset) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.EnhancedEncryption,
                                contentDescription = null,
                                tint = if (selected) palette.primaryBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = preset.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Custom Layer Toggles
                AnimatedVisibility(visible = uiState.selectedPreset == CascadePreset.CUSTOM_MIX) {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Custom Layer Stack",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryBright
                        )
                        LayerToggleRow(
                            label = "Layer 1: AES-256-GCM + Hardware Keystore",
                            checked = (uiState.customLayerMask and CascadePreset.FLAG_AES_GCM) != 0,
                            onToggle = { onToggleCustomLayer(CascadePreset.FLAG_AES_GCM) }
                        )
                        LayerToggleRow(
                            label = "Layer 2: White-Box T-Box Cryptography",
                            checked = (uiState.customLayerMask and CascadePreset.FLAG_WHITEBOX) != 0,
                            onToggle = { onToggleCustomLayer(CascadePreset.FLAG_WHITEBOX) }
                        )
                        LayerToggleRow(
                            label = "Layer 3: ChaCha20 + XOR Memory Masking",
                            checked = (uiState.customLayerMask and CascadePreset.FLAG_CHACHA_XOR) != 0,
                            onToggle = { onToggleCustomLayer(CascadePreset.FLAG_CHACHA_XOR) }
                        )
                        LayerToggleRow(
                            label = "Layer 4: Structural DEX/ELF Permutation",
                            checked = (uiState.customLayerMask and CascadePreset.FLAG_DEX_SCRAMBLE) != 0,
                            onToggle = { onToggleCustomLayer(CascadePreset.FLAG_DEX_SCRAMBLE) }
                        )
                        LayerToggleRow(
                            label = "Layer 5: RASP + Key Poisoning Canary",
                            checked = (uiState.customLayerMask and CascadePreset.FLAG_RASP_POISON) != 0,
                            onToggle = { onToggleCustomLayer(CascadePreset.FLAG_RASP_POISON) }
                        )
                    }
                }
            }
        }

        // Step 3: Key Seal & Downloads Output
        item {
            RedJellyCard(
                modifier = Modifier.widthIn(max = 680.dp),
                testTag = "export_seal_card"
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = palette.primaryBright,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "3. Key Seal & Downloads Export",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = uiState.passphrase,
                    onValueChange = onPassphraseChange,
                    label = { Text("Vault Passphrase (Optional — blank uses Hardware Keystore)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    leadingIcon = {
                        Icon(Icons.Default.Lock, contentDescription = null)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primaryBright,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedLabelColor = palette.primaryBright
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("passphrase_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Direct Save to Downloads Folder",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "Saves directly to Downloads/RedJellyShield/",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = uiState.saveDirectlyToDownloads,
                        onCheckedChange = onToggleSaveToDownloads,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("downloads_toggle")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (uiState.isProcessing) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            color = palette.primaryBright,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = uiState.processingLabel,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    RedJellyButton(
                        text = if (uiState.saveDirectlyToDownloads) {
                            "Encrypt & Save to Downloads"
                        } else {
                            "Encrypt & Stage in Sandbox"
                        },
                        onClick = onEncryptClick,
                        enabled = uiState.selectedApk != null,
                        icon = Icons.Default.Download,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "encrypt_export_button"
                    )
                }

                val lastExport = uiState.lastExportRecord
                if (lastExport != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.emeraldBg.copy(alpha = 0.6f))
                            .border(1.dp, palette.emeraldSafe.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "Saved to ${lastExport.displayPath}",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.emeraldSafe
                        )
                        Text(
                            text = "${lastExport.fileName} • ${formatSize(lastExport.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RedJellyButton(
                                text = "Open",
                                onClick = onOpenExportedClick,
                                icon = Icons.AutoMirrored.Filled.OpenInNew,
                                isSecondary = true,
                                modifier = Modifier.weight(1f),
                                testTag = "open_exported_button"
                            )
                            RedJellyButton(
                                text = "Share",
                                onClick = onShareExportedClick,
                                icon = Icons.Default.Share,
                                isSecondary = true,
                                modifier = Modifier.weight(1f),
                                testTag = "share_exported_button"
                            )
                            RedJellyButton(
                                text = "Sandbox",
                                onClick = onNavigateToSandbox,
                                icon = Icons.Default.Shield,
                                modifier = Modifier.weight(1f),
                                testTag = "go_sandbox_button"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LayerToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = MaterialTheme.colorScheme.primary,
                checkmarkColor = Color.White
            )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

fun formatSize(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
