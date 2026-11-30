package dev.cococopi.watchlink.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.automirrored.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.cococopi.watchlink.ble.BleEnvironment
import dev.cococopi.watchlink.ble.BleEnvironmentReader
import dev.cococopi.watchlink.ble.BlePermissions
import dev.cococopi.watchlink.model.DiscoveredDevice
import dev.cococopi.watchlink.model.ScanUiState
import dev.cococopi.watchlink.ui.components.DeviceGlyphFor
import dev.cococopi.watchlink.ui.components.Pill
import dev.cococopi.watchlink.ui.components.SignalBars
import dev.cococopi.watchlink.ui.components.StatusRow
import java.util.Locale

@Composable
fun ScanScreen(
    state: ScanUiState,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onToggleFilter: () -> Unit,
    onSelectDevice: (String) -> Unit,
    onDismissError: () -> Unit,
) {
    val context = LocalContext.current
    var environment by remember { mutableStateOf(BleEnvironmentReader.read(context)) }
    val refreshEnvironment = { environment = BleEnvironmentReader.read(context) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val refreshed = BleEnvironmentReader.read(context)
        environment = refreshed
        if (refreshed.scanGranted && refreshed.connectGranted && refreshed.bluetoothEnabled) {
            onStartScan()
        }
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        refreshEnvironment()
    }

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        refreshEnvironment()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                environment = BleEnvironmentReader.read(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val needsPermission = !environment.scanGranted || !environment.connectGranted
    val needsLocationServices = !environment.locationServicesOn

    val filtered = remember(state.devices, state.appleOnly) {
        if (state.appleOnly) {
            state.devices.filter { it.isApple || it.watchNameMatch }
        } else {
            state.devices
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScanHeader()
        }

        item {
            Hero()
        }

        item {
            ActivationNotice()
        }

        item {
            ReadinessCard(
                environment = environment,
                onOpenSettings = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    )
                    runCatching { settingsLauncher.launch(intent) }
                        .onFailure {
                            Toast.makeText(context, "Could not open settings", Toast.LENGTH_SHORT).show()
                        }
                },
            )
        }

        item {
            ScanControls(
                state = state,
                environment = environment,
                needsPermission = needsPermission,
                needsLocationServices = needsLocationServices,
                onPrimaryAction = {
                    when {
                        !environment.supported -> Unit
                        state.isScanning -> onStopScan()
                        needsPermission -> permissionLauncher.launch(BlePermissions.required())
                        !environment.bluetoothEnabled -> runCatching {
                            enableBluetoothLauncher.launch(
                                Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),
                            )
                        }
                        needsLocationServices -> runCatching {
                            settingsLauncher.launch(
                                Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS),
                            )
                        }
                        else -> onStartScan()
                    }
                },
            )
        }

        if (state.error != null) {
            item {
                ErrorBanner(message = state.error, onDismiss = onDismissError)
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Nearby",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.width(8.dp))
                Pill(
                    text = filtered.size.toString(),
                    tint = if (filtered.isEmpty()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                Spacer(Modifier.weight(1f))
                FilterToggle(appleOnly = state.appleOnly, onToggle = onToggleFilter)
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyState(
                    state = state,
                    onToggleFilter = onToggleFilter,
                )
            }
        } else {
            items(filtered, key = { it.address }) { device ->
                DeviceCard(device = device, onClick = { onSelectDevice(device.address) })
            }
        }

        item {
            ScanFooter()
        }
    }
}

@Composable
private fun ScanHeader() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Filled.Bluetooth,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "WatchLink",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.weight(1f))
        Pill(text = "ON-DEVICE", tint = MaterialTheme.colorScheme.secondary)
    }
}

@Composable
private fun Hero() {
    Column {
        Text(
            text = "Inspect the watch link.",
            style = MaterialTheme.typography.displaySmall,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Discover nearby Apple devices, decode their Bluetooth LE " +
                "advertisements and inspect GATT services.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ActivationNotice() {
    val warning = MaterialTheme.colorScheme.tertiary
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = warning.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, warning.copy(alpha = 0.35f)),
    ) {
        Row(Modifier.padding(14.dp)) {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = warning,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "Activation is Apple-locked",
                    style = MaterialTheme.typography.titleMedium,
                    color = warning,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "This app can discover, decode and inspect a watch. " +
                        "Completing watchOS activation requires an iPhone and Apple's " +
                        "servers; a root-only research project is the sole exception, " +
                        "and it does not support Series 6.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ReadinessCard(
    environment: BleEnvironment,
    onOpenSettings: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Readiness",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Android ${environment.sdkInt}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))

            StatusRow(
                title = "Bluetooth LE",
                detail = if (environment.supported) {
                    "BLE hardware available"
                } else {
                    "Not supported by this phone"
                },
                ok = environment.supported,
            )

            StatusRow(
                title = "Bluetooth radio",
                detail = if (environment.bluetoothEnabled) "On" else "Off — tap the button below",
                ok = environment.bluetoothEnabled,
            )

            if (environment.sdkInt >= Build.VERSION_CODES.S) {
                StatusRow(
                    title = "Nearby devices",
                    detail = if (environment.scanGranted && environment.connectGranted) {
                        "Scan and connect granted"
                    } else {
                        "Permission required for BLE"
                    },
                    ok = environment.scanGranted && environment.connectGranted,
                )
            } else {
                StatusRow(
                    title = "Location permission",
                    detail = if (environment.scanGranted) {
                        "Granted (required for BLE before Android 12)"
                    } else {
                        "Required for BLE on this Android version"
                    },
                    ok = environment.scanGranted,
                )
                StatusRow(
                    title = "Location services",
                    detail = if (environment.locationServicesOn) {
                        "On"
                    } else {
                        "Off — BLE scans need it on Android 11 and lower"
                    },
                    ok = environment.locationServicesOn,
                )
            }

            if (!environment.scanGranted || !environment.connectGranted) {
                TextButton(onClick = onOpenSettings, contentPadding = PaddingValues(0.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Open app settings")
                }
            }
        }
    }
}

@Composable
private fun ScanControls(
    state: ScanUiState,
    environment: BleEnvironment,
    needsPermission: Boolean,
    needsLocationServices: Boolean,
    onPrimaryAction: () -> Unit,
) {
    val label = when {
        state.isScanning -> "Stop scan · ${state.secondsRemaining}s"
        !environment.supported -> "Bluetooth LE unavailable"
        needsPermission -> "Grant Bluetooth access"
        !environment.bluetoothEnabled -> "Turn on Bluetooth"
        needsLocationServices -> "Enable location services"
        else -> "Scan for devices"
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (state.isScanning) "Scanning" else "Scan",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.weight(1f))
                if (state.isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        text = "20 s · BLE only",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onPrimaryAction,
                enabled = environment.supported,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(15.dp),
            ) {
                Icon(
                    imageVector = when {
                        state.isScanning -> Icons.Filled.Stop
                        !environment.bluetoothEnabled -> Icons.Outlined.BluetoothDisabled
                        else -> Icons.Filled.Search
                    },
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(label, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(9.dp))
            Text(
                text = if (environment.sdkInt >= Build.VERSION_CODES.S) {
                    "Scanning never enables location access; WatchLink declares " +
                        "neverForLocation for its BLE scan."
                } else {
                    "Android 11 and lower treat BLE scan results as location data, " +
                        "so location must be enabled."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FilterToggle(appleOnly: Boolean, onToggle: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    ) {
        Row(Modifier.padding(2.dp)) {
            FilterOption(
                label = "Apple",
                selected = appleOnly,
                onClick = { if (!appleOnly) onToggle() },
            )
            FilterOption(
                label = "All",
                selected = !appleOnly,
                onClick = { if (appleOnly) onToggle() },
            )
        }
    }
}

@Composable
private fun FilterOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun DeviceCard(device: DiscoveredDevice, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val subtitle = when {
        device.apple != null -> "Apple · ${device.apple.typeName}"
        device.watchNameMatch -> "Name contains “watch” · not Apple-verified"
        device.manufacturerData.isNotEmpty() -> String.format(
            Locale.US,
            "Manufacturer 0x%04X",
            device.manufacturerData.keys.first(),
        )
        else -> "Bluetooth LE device"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.40f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DeviceGlyphFor(watchNameMatch = device.watchNameMatch)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = device.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (device.watchNameMatch) {
                        Spacer(Modifier.width(6.dp))
                        Pill(text = "WATCH NAME")
                    }
                }
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = device.address,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                SignalBars(rssi = device.rssi)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${device.rssi} dBm",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyState(state: ScanUiState, onToggleFilter: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.BluetoothSearching,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = when {
                    state.isScanning -> "Listening for advertisements…"
                    state.appleOnly && state.devices.isNotEmpty() ->
                        "No Apple advertisements found"
                    else -> "No devices yet"
                },
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    state.isScanning ->
                        "Keep the watch awake and within a metre of the phone."
                    state.appleOnly && state.devices.isNotEmpty() ->
                        "This scan saw ${state.devices.size} other BLE devices. " +
                            "Apple devices advertise manufacturer ID 0x004C."
                    else ->
                        "Start a scan, then bring the Apple Watch close. It advertises " +
                            "for pairing only after it has been erased and placed on its charger."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!state.isScanning && state.appleOnly && state.devices.isNotEmpty()) {
                TextButton(onClick = onToggleFilter) {
                    Text("Show all ${state.devices.size} devices")
                }
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String, onDismiss: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Dismiss",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ScanFooter() {
    Text(
        text = "Apple Watch uses a rotating private Bluetooth address, so the same " +
            "watch can appear with a different address on every scan. WatchLink does " +
            "not upload or store scan data.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
        modifier = Modifier.padding(top = 4.dp),
    )
}
