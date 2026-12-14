package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.ShieldViewModel
import com.example.ui.components.RedJellyBackdrop
import com.example.ui.screens.EncryptorScreen
import com.example.ui.screens.LayersMatrixScreen
import com.example.ui.screens.SandboxScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.LocalRedJellyPalette
import com.example.ui.theme.RedJellyShieldTheme

const val ROUTE_ENCRYPTOR = "encryptor"
const val ROUTE_LAYERS = "layers"
const val ROUTE_SANDBOX = "sandbox"
const val ROUTE_VAULT = "vault"

private data class ShieldNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_ITEMS = listOf(
    ShieldNavItem(ROUTE_ENCRYPTOR, "Encryptor", Icons.Filled.EnhancedEncryption, Icons.Outlined.EnhancedEncryption),
    ShieldNavItem(ROUTE_LAYERS, "5 Layers", Icons.Filled.Layers, Icons.Outlined.Layers),
    ShieldNavItem(ROUTE_SANDBOX, "Sandbox", Icons.Filled.Science, Icons.Outlined.Science),
    ShieldNavItem(ROUTE_VAULT, "Vault", Icons.Filled.FolderSpecial, Icons.Outlined.FolderSpecial)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RedJellyShieldTheme(darkTheme = true) {
                RedJellyShieldApp()
            }
        }
    }
}

@Composable
fun RedJellyShieldApp(
    viewModel: ShieldViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_ENCRYPTOR
    val palette = LocalRedJellyPalette.current

    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.loadApkFromUri(it) }
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    RedJellyBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = palette.glassSurface.copy(alpha = 0.96f),
                            tonalElevation = 0.dp
                        ) {
                            NAV_ITEMS.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = palette.primaryBright,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_${item.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = palette.glassSurface.copy(alpha = 0.92f)
                        ) {
                            NAV_ITEMS.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = palette.primaryBright,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("rail_${item.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_ENCRYPTOR
                        ) {
                            composable(ROUTE_ENCRYPTOR) {
                                EncryptorScreen(
                                    uiState = uiState,
                                    onPickApkClick = {
                                        apkPickerLauncher.launch(
                                            arrayOf(
                                                "application/vnd.android.package-archive",
                                                "application/octet-stream",
                                                "*/*"
                                            )
                                        )
                                    },
                                    onLoadHostApkClick = viewModel::loadHostAppApk,
                                    onSelectPreset = viewModel::selectPreset,
                                    onToggleCustomLayer = viewModel::toggleCustomLayer,
                                    onPassphraseChange = viewModel::updatePassphrase,
                                    onToggleSaveToDownloads = viewModel::toggleSaveToDownloads,
                                    onEncryptClick = viewModel::encryptAndProtect,
                                    onOpenExportedClick = viewModel::openLastExport,
                                    onShareExportedClick = viewModel::shareLastExport,
                                    onNavigateToSandbox = { navigateTo(ROUTE_SANDBOX) }
                                )
                            }
                            composable(ROUTE_LAYERS) {
                                LayersMatrixScreen(
                                    uiState = uiState,
                                    onRefreshRasp = viewModel::refreshSandboxAndRasp,
                                    onToggleLayer = viewModel::toggleCustomLayer
                                )
                            }
                            composable(ROUTE_SANDBOX) {
                                SandboxScreen(
                                    uiState = uiState,
                                    onSelectEntry = viewModel::selectSandboxEntry,
                                    onRunThreatProbes = viewModel::runSandboxThreatTest,
                                    onExportInstallableApk = viewModel::exportInstallableApkFromSandbox,
                                    onGoToEncryptor = { navigateTo(ROUTE_ENCRYPTOR) }
                                )
                            }
                            composable(ROUTE_VAULT) {
                                VaultScreen(
                                    uiState = uiState,
                                    onInspectInSandbox = { id ->
                                        viewModel.selectSandboxEntry(id)
                                        navigateTo(ROUTE_SANDBOX)
                                    },
                                    onDeleteEntry = viewModel::deleteSandboxEntry
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
