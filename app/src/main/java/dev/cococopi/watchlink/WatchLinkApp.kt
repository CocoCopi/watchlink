package dev.cococopi.watchlink

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.BluetoothSearching
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.cococopi.watchlink.ui.ScanViewModel
import dev.cococopi.watchlink.ui.components.AppBackground
import dev.cococopi.watchlink.ui.screens.DeviceDetailScreen
import dev.cococopi.watchlink.ui.screens.GuideScreen
import dev.cococopi.watchlink.ui.screens.LogScreen
import dev.cococopi.watchlink.ui.screens.ScanScreen

private enum class AppTab(val label: String, val icon: ImageVector) {
    SCAN("Scan", Icons.AutoMirrored.Outlined.BluetoothSearching),
    GUIDE("Guide", Icons.AutoMirrored.Outlined.MenuBook),
    LOG("Log", Icons.Outlined.Description),
}

@Composable
fun WatchLinkApp(viewModel: ScanViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(AppTab.SCAN) }

    val selected = state.devices.firstOrNull { it.address == state.selectedAddress }

    BackHandler(enabled = selected != null) {
        viewModel.clearSelection()
    }

    AppBackground {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                if (selected == null) {
                    Column {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                            tonalElevation = 0.dp,
                        ) {
                            AppTab.entries.forEach { item ->
                                NavigationBarItem(
                                    selected = tab == item,
                                    onClick = { tab = item },
                                    icon = {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = item.label,
                                        )
                                    },
                                    label = { Text(item.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary
                                            .copy(alpha = 0.14f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (selected != null) {
                    DeviceDetailScreen(
                        device = selected,
                        gatt = state.gatt,
                        bond = state.bond,
                        logs = state.logs,
                        onBack = viewModel::clearSelection,
                        onConnect = viewModel::connectSelected,
                        onDisconnect = viewModel::disconnectGatt,
                        onRequestBond = viewModel::requestBond,
                        onClearLogs = viewModel::clearLogs,
                    )
                } else {
                    when (tab) {
                        AppTab.SCAN -> ScanScreen(
                            state = state,
                            onStartScan = viewModel::startScan,
                            onStopScan = viewModel::stopScan,
                            onToggleFilter = viewModel::toggleAppleOnly,
                            onSelectDevice = viewModel::selectDevice,
                            onDismissError = viewModel::dismissError,
                        )
                        AppTab.GUIDE -> GuideScreen()
                        AppTab.LOG -> LogScreen(
                            state = state,
                            onClearLogs = viewModel::clearLogs,
                        )
                    }
                }
            }
        }
    }
}
