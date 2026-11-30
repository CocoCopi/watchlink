package dev.cococopi.watchlink.ui.screens

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.cococopi.watchlink.model.BondPhase
import dev.cococopi.watchlink.model.BondUiState
import dev.cococopi.watchlink.model.DiscoveredDevice
import dev.cococopi.watchlink.model.GattInfoEntry
import dev.cococopi.watchlink.model.GattServiceInfo
import dev.cococopi.watchlink.model.GattStatus
import dev.cococopi.watchlink.model.GattUiState
import dev.cococopi.watchlink.model.LogEntry
import dev.cococopi.watchlink.model.LogLevel
import dev.cococopi.watchlink.ui.components.DeviceGlyphFor
import dev.cococopi.watchlink.ui.components.Pill
import dev.cococopi.watchlink.ui.components.SectionHeader
import dev.cococopi.watchlink.ui.components.SignalBars
import dev.cococopi.watchlink.util.Hex
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DeviceDetailScreen(
    device: DiscoveredDevice,
    gatt: GattUiState,
    bond: BondUiState,
    logs: List<LogEntry>,
    onBack: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRequestBond: () -> Unit,
    onClearLogs: () -> Unit,
) {
    val context = LocalContext.current
    var showBondDialog by rememberSaveable { mutableStateOf(false) }
    var rawExpanded by rememberSaveable(device.address) { mutableStateOf(false) }
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    val connected = gatt.status == GattStatus.CONNECTED ||
        gatt.status == GattStatus.DISCOVERING ||
        gatt.status == GattStatus.READY
    val busy = gatt.status == GattStatus.CONNECTING

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Device detail",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Bluetooth LE inspection",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                CopyIconButton(text = device.address, description = "Copy address")
            }
        }

        item {
            DeviceHero(device)
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = if (connected) onDisconnect else onConnect,
                    enabled = !busy,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = when {
                            busy -> "Connecting…"
                            connected -> "Disconnect"
                            else -> "Connect & inspect"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = { showBondDialog = true },
                    enabled = gatt.status != GattStatus.CONNECTING &&
                        bond.phase != BondPhase.BONDING,
                    modifier = Modifier
                        .weight(0.72f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("BLE bond", maxLines = 1)
                }
            }
        }

        if (gatt.status != GattStatus.IDLE) {
            item {
                GattStatusCard(gatt)
            }
        }

        if (bond.phase != BondPhase.IDLE) {
            item {
                BondCard(bond)
            }
        }

        item {
            AdvertisementCard(
                device = device,
                rawExpanded = rawExpanded,
                onToggleRaw = { rawExpanded = !rawExpanded },
            )
        }

        item {
            SectionHeader(
                title = "GATT services",
                trailing = if (gatt.services.isEmpty()) null else gatt.services.size.toString(),
            )
        }

        if (gatt.services.isEmpty()) {
            item {
                EmptyGattCard(status = gatt.status)
            }
        } else {
            gatt.services.forEach { service ->
                item(key = "service-${service.uuid}") {
                    GattServiceCard(service)
                }
            }
        }

        if (gatt.info.isNotEmpty()) {
            item {
                DeviceInformationCard(gatt.info)
            }
        }

        item {
            RecentLogCard(
                logs = logs,
                timeFormat = timeFormat,
                onClearLogs = onClearLogs,
            )
        }

        item {
            LockedNotice()
        }
    }

    if (showBondDialog) {
        AlertDialog(
            onDismissRequest = { showBondDialog = false },
            icon = { Icon(Icons.Filled.Link, contentDescription = null) },
            title = { Text("Send a standard BLE bond?") },
            text = {
                Text(
                    "Android will send a normal Bluetooth LE bonding request. Apple " +
                        "Watch expects Apple's proprietary pairing handshake and will " +
                        "probably reject it. Nothing is written to the watch, and this " +
                        "does not unlock watchOS.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBondDialog = false
                        onRequestBond()
                    },
                ) {
                    Text("Request bond")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBondDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun DeviceHero(device: DiscoveredDevice) {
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
                DeviceGlyphFor(watchNameMatch = device.watchNameMatch, size = 52)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = device.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = device.address,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (device.apple != null) {
                    Pill(text = "APPLE 0x004C")
                }
                if (device.watchNameMatch) {
                    Pill(text = "WATCH NAME", tint = MaterialTheme.colorScheme.secondary)
                }
                if (device.serviceUuids.isNotEmpty()) {
                    Pill(
                        text = "${device.serviceUuids.size} ADVERTISED UUID",
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun GattStatusCard(gatt: GattUiState) {
    val (label, tone) = when (gatt.status) {
        GattStatus.CONNECTING -> "Connecting" to MaterialTheme.colorScheme.tertiary
        GattStatus.CONNECTED -> "Connected" to MaterialTheme.colorScheme.primary
        GattStatus.DISCOVERING -> "Discovering services" to MaterialTheme.colorScheme.tertiary
        GattStatus.READY -> "GATT ready" to MaterialTheme.colorScheme.primary
        GattStatus.DISCONNECTED -> "Disconnected" to MaterialTheme.colorScheme.onSurfaceVariant
        GattStatus.FAILED -> "Connection failed" to MaterialTheme.colorScheme.error
        GattStatus.IDLE -> "Idle" to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tone.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = when (gatt.status) {
                    GattStatus.FAILED -> Icons.Outlined.ErrorOutline
                    GattStatus.CONNECTED, GattStatus.READY -> Icons.Filled.CheckCircle
                    else -> Icons.Outlined.Info
                },
                contentDescription = null,
                tint = tone,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Spacer(Modifier.width(9.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = tone,
                )
                Text(
                    text = gatt.detail ?: when (gatt.status) {
                        GattStatus.READY ->
                            "${gatt.services.size} services discovered"
                        GattStatus.CONNECTING ->
                            "Waiting for the peripheral to accept the link."
                        GattStatus.DISCOVERING ->
                            "Reading the GATT service table."
                        else -> "No link."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BondCard(bond: BondUiState) {
    val tone = when (bond.phase) {
        BondPhase.BONDED -> MaterialTheme.colorScheme.primary
        BondPhase.FAILED -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.tertiary
    }
    val title = when (bond.phase) {
        BondPhase.REQUESTED -> "Bond requested"
        BondPhase.BONDING -> "Android is bonding"
        BondPhase.BONDED -> "Android bond established"
        BondPhase.FAILED -> "No bond established"
        BondPhase.IDLE -> "Bond"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = tone.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, tone.copy(alpha = 0.30f)),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = tone,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = bond.detail ?: "Standard Bluetooth LE bonding is not watchOS pairing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AdvertisementCard(
    device: DiscoveredDevice,
    rawExpanded: Boolean,
    onToggleRaw: () -> Unit,
) {
    val apple = device.apple
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.40f),
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Advertisement",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                if (apple != null) {
                    Pill(
                        text = String.format(Locale.US, "TYPE 0x%02X", apple.type),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            if (apple != null) {
                Text(
                    text = apple.typeName,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = apple.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))

                HexBlock(
                    label = "Continuity payload",
                    hex = Hex.encode(apple.payload),
                )
                Spacer(Modifier.height(8.dp))
                HexBlock(
                    label = "Manufacturer data (0x004C)",
                    hex = Hex.encode(listOf(apple.type.toByte()) + apple.payload),
                )
            } else {
                Text(
                    text = "No Apple manufacturer data in this advertisement.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (device.manufacturerData.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    device.manufacturerData.forEach { (companyId, bytes) ->
                        HexBlock(
                            label = String.format(Locale.US, "Manufacturer 0x%04X", companyId),
                            hex = Hex.encode(bytes),
                        )
                    }
                }
            }

            if (device.serviceUuids.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Advertised service UUIDs",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                SelectionContainer {
                    Column {
                        device.serviceUuids.forEach { uuid ->
                            Text(
                                text = uuid,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (device.rawAdvertisement.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onToggleRaw,
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Icon(
                            imageVector = if (rawExpanded) {
                                Icons.Filled.ExpandLess
                            } else {
                                Icons.Filled.ExpandMore
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (rawExpanded) "Hide raw advertisement" else "Show raw advertisement")
                    }
                    Spacer(Modifier.weight(1f))
                    CopyIconButton(
                        text = Hex.encode(device.rawAdvertisement),
                        description = "Copy raw advertisement",
                    )
                }
                if (rawExpanded) {
                    SelectionContainer {
                        Text(
                            text = Hex.encode(device.rawAdvertisement),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HexBlock(label: String, hex: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        CopyIconButton(text = hex, description = "Copy $label")
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        SelectionContainer {
            Text(
                text = hex.ifEmpty { "(empty)" },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun EmptyGattCard(status: GattStatus) {
    val text = when (status) {
        GattStatus.IDLE -> "Connect to enumerate the peripheral's GATT services."
        GattStatus.CONNECTING, GattStatus.CONNECTED, GattStatus.DISCOVERING ->
            "Reading the service table…"
        GattStatus.FAILED ->
            "Service discovery did not complete. The watch may restrict GATT access " +
                "until it is paired with an iPhone."
        GattStatus.DISCONNECTED ->
            "The link closed before services were read."
        GattStatus.READY ->
            "The peripheral exposed no services."
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.30f),
        ),
    ) {
        Row(Modifier.padding(16.dp)) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GattServiceCard(service: GattServiceInfo) {
    var expanded by remember(service.uuid) {
        mutableStateOf(service.characteristics.size <= 6)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
        ),
    ) {
        Column(Modifier.animateContentSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = service.label ?: "Custom service",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = service.uuid,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = service.characteristics.size.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = if (service.characteristics.size == 1) {
                            "char."
                        } else {
                            "chars."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) {
                        Icons.Filled.ExpandLess
                    } else {
                        Icons.Filled.ExpandMore
                    },
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (expanded) {
                Column {
                    service.characteristics.forEach { characteristic ->
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                        )
                        Column(
                            modifier = Modifier.padding(
                                start = 16.dp,
                                end = 14.dp,
                                top = 9.dp,
                                bottom = 9.dp,
                            ),
                        ) {
                            Text(
                                text = characteristic.label ?: "Characteristic",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = characteristic.uuid,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (characteristic.properties.isNotEmpty()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = characteristic.properties.joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceInformationCard(info: List<GattInfoEntry>) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.40f),
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = "Device information",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            info.forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.42f),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(0.58f)) {
                        SelectionContainer {
                            Text(
                                text = entry.value,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Read from Generic Access and Device Information services when exposed.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
    }
}

@Composable
private fun RecentLogCard(
    logs: List<LogEntry>,
    timeFormat: SimpleDateFormat,
    onClearLogs: () -> Unit,
) {
    val recent = logs.takeLast(6)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.40f),
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Session log",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClearLogs, enabled = logs.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Clear")
                }
            }
            if (recent.isEmpty()) {
                Text(
                    text = "No events yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                recent.forEach { entry ->
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = timeFormat.format(Date(entry.timestamp)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (entry.level == LogLevel.ERROR) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LockedNotice() {
    Row(
        modifier = Modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "watchOS pairing and activation are Apple-proprietary and require " +
                "an iPhone. A GATT connection or BLE bond cannot enable them.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun CopyIconButton(text: String, description: String) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    IconButton(
        onClick = {
            clipboard.setText(AnnotatedString(text))
            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
        },
        modifier = Modifier.size(34.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.ContentCopy,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}
