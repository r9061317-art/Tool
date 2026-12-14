package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.ShieldUiState
import com.example.ui.components.JellyStatusPill
import com.example.ui.components.RedJellyButton
import com.example.ui.components.RedJellyCard
import com.example.ui.theme.LocalRedJellyPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultScreen(
    uiState: ShieldUiState,
    onInspectInSandbox: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRedJellyPalette.current
    val dateFormatter = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            RedJellyCard(
                modifier = Modifier.widthIn(max = 680.dp),
                glowActive = true,
                testTag = "vault_header_card"
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.FolderSpecial,
                        contentDescription = null,
                        tint = palette.primaryBright,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Protected Vault & Exports",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Audit SHA-256 digests, Shannon entropy gains, active defense layers, and Downloads destinations for every shielded APK.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (uiState.sandboxEntries.isEmpty()) {
            item {
                RedJellyCard(modifier = Modifier.widthIn(max = 680.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = palette.primaryBright,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No Protected Packages Yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Encrypted APKs saved to Downloads will appear here for forensic verification.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uiState.sandboxEntries, key = { it.id }) { entry ->
                RedJellyCard(
                    modifier = Modifier.widthIn(max = 680.dp),
                    testTag = "vault_entry_${entry.id}"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.protectedFileName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${entry.packageName} • ${dateFormatter.format(Date(entry.createdAtMs))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primaryBright
                            )
                        }
                        IconButton(
                            onClick = { onDeleteEntry(entry.id) },
                            modifier = Modifier.testTag("delete_vault_${entry.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete vault entry",
                                tint = palette.crimsonAlert
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Saved: ${entry.downloadsPath}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.emeraldSafe
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        entry.activeChain.forEach { step ->
                            JellyStatusPill(
                                label = step,
                                accentColor = MaterialTheme.colorScheme.onSurface,
                                backgroundColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    RedJellyButton(
                        text = "Open in Sandbox Lab",
                        onClick = { onInspectInSandbox(entry.id) },
                        icon = Icons.Default.Science,
                        isSecondary = true,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "open_sandbox_${entry.id}"
                    )
                }
            }
        }
    }
}
