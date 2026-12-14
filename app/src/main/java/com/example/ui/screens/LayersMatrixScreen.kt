package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.crypto.CascadePreset
import com.example.ui.ShieldUiState
import com.example.ui.components.JellyStatusPill
import com.example.ui.components.RedJellyButton
import com.example.ui.components.RedJellyCard
import com.example.ui.theme.LocalRedJellyPalette

private data class DefenseLayerSpec(
    val layerNumber: String,
    val technique: String,
    val blocksAttack: String,
    val mechanismDetail: String,
    val flagBit: Int,
    val icon: ImageVector
)

private val DEFENSE_LAYERS = listOf(
    DefenseLayerSpec(
        layerNumber = "LAYER 1",
        technique = "AES-256-GCM + Hardware Keystore",
        blocksAttack = "Non-root & Root file system extraction",
        mechanismDetail = "TEE/StrongBox-backed 256-bit key wrapping with 96-bit random IV, 128-bit AEAD tag, and header AAD binding.",
        flagBit = CascadePreset.FLAG_AES_GCM,
        icon = Icons.Default.Hardware
    ),
    DefenseLayerSpec(
        layerNumber = "LAYER 2",
        technique = "White-Box Cryptography",
        blocksAttack = "Runtime key extraction (Frida / Memory scan)",
        mechanismDetail = "6-round bijective Fisher-Yates S-Box & affine T-Box diffusion tables; raw subkeys never reside in plaintext.",
        flagBit = CascadePreset.FLAG_WHITEBOX,
        icon = Icons.Default.VisibilityOff
    ),
    DefenseLayerSpec(
        layerNumber = "LAYER 3",
        technique = "ChaCha20 + XOR Memory Masking",
        blocksAttack = "Live RAM dump (fridump / /proc/pid/mem)",
        mechanismDetail = "RFC 8439 ChaCha20 with ephemeral split-share keys (shareA ^ shareB) and rolling word-level masks scrubbed in finally.",
        flagBit = CascadePreset.FLAG_CHACHA_XOR,
        icon = Icons.Default.Memory
    ),
    DefenseLayerSpec(
        layerNumber = "LAYER 4",
        technique = "Structural DEX/ELF Permutation",
        blocksAttack = "Static reverse engineering & signature hooking",
        mechanismDetail = "4KB Fisher-Yates block transposition + keyed bit-lane rotation eliminates PKZIP/DEX/ELF magic headers.",
        flagBit = CascadePreset.FLAG_DEX_SCRAMBLE,
        icon = Icons.Default.Code
    ),
    DefenseLayerSpec(
        layerNumber = "LAYER 5",
        technique = "RASP + Key Poisoning",
        blocksAttack = "Automatic buffer corruption during memory dumping",
        mechanismDetail = "Inspects TracerPid, JDWP, Frida/Xposed maps, and signing digests; tamper triggers immediate key share poisoning.",
        flagBit = CascadePreset.FLAG_RASP_POISON,
        icon = Icons.Default.BugReport
    )
)

@Composable
fun LayersMatrixScreen(
    uiState: ShieldUiState,
    onRefreshRasp: () -> Unit,
    onToggleLayer: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRedJellyPalette.current
    val rasp = uiState.raspProbe

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Live RASP Telemetry Header
        item {
            RedJellyCard(
                modifier = Modifier.widthIn(max = 680.dp),
                glowActive = true,
                testTag = "rasp_telemetry_card"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = palette.primaryBright,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "5-Layer Defense Matrix",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    JellyStatusPill(
                        label = if (rasp?.isClean == true) "CLEAN" else "ALERT",
                        accentColor = if (rasp?.isClean == true) palette.emeraldSafe else palette.crimsonAlert,
                        backgroundColor = if (rasp?.isClean == true) palette.emeraldBg else palette.amberBg
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (rasp != null) {
                    Text(
                        text = "Signer SHA-256: ${rasp.appSignatureSha256} • Threat Score: ${rasp.threatScore}/100",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    rasp.findings.forEach { finding ->
                        Text(
                            text = "• $finding",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                RedJellyButton(
                    text = "Re-Scan Runtime Integrity",
                    onClick = onRefreshRasp,
                    icon = Icons.Default.Refresh,
                    isSecondary = true,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "rescan_rasp_button"
                )
            }
        }

        // 5 Layer Cards
        items(DEFENSE_LAYERS, key = { it.layerNumber }) { spec ->
            val enabled = (uiState.effectiveLayerMask and spec.flagBit) != 0
            RedJellyCard(
                modifier = Modifier.widthIn(max = 680.dp),
                glowActive = enabled,
                onClick = { onToggleLayer(spec.flagBit) },
                testTag = "layer_card_${spec.layerNumber.lowercase().replace(" ", "_")}"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = null,
                            tint = if (enabled) palette.primaryBright else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = spec.layerNumber,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryBright
                        )
                    }
                    JellyStatusPill(
                        label = if (enabled) "ARMED" else "BYPASSED",
                        accentColor = if (enabled) palette.emeraldSafe else palette.amberWarn,
                        backgroundColor = if (enabled) palette.emeraldBg else palette.amberBg,
                        leadingIcon = Icons.Default.Shield
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = spec.technique,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Blocks: ${spec.blocksAttack}",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primaryBright
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = spec.mechanismDetail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
