package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.ShieldUiState
import com.example.ui.components.JellyStatusPill
import com.example.ui.components.RedJellyButton
import com.example.ui.components.RedJellyCard
import com.example.ui.theme.LocalRedJellyPalette

@Composable
fun SandboxScreen(
    uiState: ShieldUiState,
    onSelectEntry: (String) -> Unit,
    onRunThreatProbes: (String) -> Unit,
    onExportInstallableApk: (String) -> Unit,
    onGoToEncryptor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRedJellyPalette.current
    var sandboxPassphrase by remember { mutableStateOf("") }
    val selected = uiState.selectedSandboxEntry

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header Card
        item {
            RedJellyCard(
                modifier = Modifier.widthIn(max = 680.dp),
                glowActive = true,
                testTag = "sandbox_header_card"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Science,
                            contentDescription = null,
                            tint = palette.primaryBright,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Virtual Sandbox Lab",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    JellyStatusPill(
                        label = "${uiState.sandboxEntries.size} STAGED",
                        accentColor = palette.primaryBright,
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Isolated container for testing encrypted APK resilience against RAM dumps, Frida hooks, and binary patching — and exporting verified installable APKs straight to Downloads.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (selected == null) {
            item {
                RedJellyCard(modifier = Modifier.widthIn(max = 680.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = palette.primaryBright,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Sandbox Container Empty",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Encrypt an APK in the Encryptor tab to stage it inside the isolated Virtual Sandbox.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        RedJellyButton(
                            text = "Open Encryptor",
                            onClick = onGoToEncryptor,
                            icon = Icons.Default.Shield,
                            testTag = "empty_sandbox_go_encryptor"
                        )
                    }
                }
            }
        } else {
            // Selector Ribbon if multiple staged entries
            item {
                LazyRow(
                    modifier = Modifier.widthIn(max = 680.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.sandboxEntries, key = { it.id }) { item ->
                        val isSelected = item.id == selected.id
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else palette.glassSurface
                                )
                                .border(
                                    1.2.dp,
                                    if (isSelected) palette.primaryBright else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(18.dp)
                                )
                                .clickable { onSelectEntry(item.id) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = item.originalName,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Entropy ${item.protectedEntropy} • ${formatSize(item.protectedSizeBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Sandbox Controls
            item {
                RedJellyCard(
                    modifier = Modifier.widthIn(max = 680.dp),
                    testTag = "sandbox_controls_card"
                ) {
                    Text(
                        text = selected.protectedFileName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Original SHA-256: ${selected.originalSha256.take(24)}...",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primaryBright
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Entropy Jump: ${selected.originalEntropy} -> ${selected.protectedEntropy} bits/byte",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.emeraldSafe
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = sandboxPassphrase,
                        onValueChange = { sandboxPassphrase = it },
                        label = {
                            Text(
                                if (selected.usesPassphrase) "Enter Vault Passphrase to Verify/Export"
                                else "Leave blank (Hardware Keystore Bound)"
                            )
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primaryBright,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sandbox_passphrase_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RedJellyButton(
                            text = "Run Threat Probes",
                            onClick = { onRunThreatProbes(sandboxPassphrase) },
                            icon = Icons.Default.BugReport,
                            isSecondary = true,
                            enabled = !uiState.isProcessing,
                            modifier = Modifier.weight(1f),
                            testTag = "run_threat_probes_button"
                        )
                        RedJellyButton(
                            text = "Export APK",
                            onClick = { onExportInstallableApk(sandboxPassphrase) },
                            icon = Icons.Default.Download,
                            enabled = !uiState.isProcessing,
                            modifier = Modifier.weight(1f),
                            testTag = "export_installable_apk_button"
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Export APK decrypts and verifies SHA-256 integrity inside the Sandbox and saves the clean installable .apk directly to Downloads/RedJellyShield/.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Probe Results
            if (uiState.threatProbes.isNotEmpty()) {
                items(uiState.threatProbes, key = { it.probeName }) { probe ->
                    RedJellyCard(
                        modifier = Modifier.widthIn(max = 680.dp),
                        glowActive = probe.blocked
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (probe.blocked) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (probe.blocked) palette.emeraldSafe else palette.crimsonAlert,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = probe.probeName,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            JellyStatusPill(
                                label = if (probe.blocked) "BLOCKED" else "EXPOSED",
                                accentColor = if (probe.blocked) palette.emeraldSafe else palette.crimsonAlert,
                                backgroundColor = if (probe.blocked) palette.emeraldBg else palette.amberBg
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = probe.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
