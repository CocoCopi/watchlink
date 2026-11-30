package dev.cococopi.watchlink.ui

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.cococopi.watchlink.BuildConfig
import dev.cococopi.watchlink.ble.AppleAdvertisementParser
import dev.cococopi.watchlink.ble.BlePermissions
import dev.cococopi.watchlink.ble.BleScanner
import dev.cococopi.watchlink.ble.GattExplorer
import dev.cococopi.watchlink.model.BondPhase
import dev.cococopi.watchlink.model.BondUiState
import dev.cococopi.watchlink.model.DiscoveredDevice
import dev.cococopi.watchlink.model.GattInfoEntry
import dev.cococopi.watchlink.model.GattServiceInfo
import dev.cococopi.watchlink.model.GattStatus
import dev.cococopi.watchlink.model.GattUiState
import dev.cococopi.watchlink.model.LogEntry
import dev.cococopi.watchlink.model.LogLevel
import dev.cococopi.watchlink.model.ScanUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ScanViewModel(application: Application) : AndroidViewModel(application) {

    private val app: Application = application
    private val scanner = BleScanner(app)
    private val gattExplorer = GattExplorer(app)

    private val _state = MutableStateFlow(ScanUiState())
    val state: StateFlow<ScanUiState> = _state.asStateFlow()

    private var scanJob: Job? = null
    private val announcedAddresses = mutableSetOf<String>()

    private var bondReceiverRegistered = false

    init {
        log(
            "BLE Inspector ${BuildConfig.VERSION_NAME} started on Android " +
                "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        )
    }

    // region Scanning

    fun startScan() {
        if (_state.value.isScanning) return

        if (!scanner.isSupported()) {
            fail("This phone does not support Bluetooth LE.")
            return
        }
        if (!BlePermissions.allGranted(app)) {
            fail("Bluetooth permission is missing. Grant Nearby devices access to scan.", LogLevel.WARN)
            return
        }
        if (!scanner.isEnabled()) {
            fail("Bluetooth is turned off. Turn it on and try again.", LogLevel.WARN)
            return
        }

        announcedAddresses.clear()
        _state.update {
            it.copy(
                isScanning = true,
                secondsRemaining = SCAN_SECONDS,
                devices = emptyList(),
                selectedAddress = null,
                gatt = GattUiState(),
                bond = BondUiState(),
                error = null,
            )
        }
        log("Scanning for Bluetooth LE devices for $SCAN_SECONDS seconds")

        val started = scanner.start(
            onResult = ::handleScanResult,
            onFailure = { code ->
                viewModelScope.launch {
                    stopScanInternal()
                    fail(BleScanner.scanErrorText(code), LogLevel.ERROR)
                }
            },
        )

        if (!started) {
            _state.update { it.copy(isScanning = false, secondsRemaining = 0) }
            fail("The BLE scan could not start. Toggle Bluetooth and try again.")
            return
        }

        scanJob = viewModelScope.launch {
            for (remaining in SCAN_SECONDS downTo 1) {
                _state.update { it.copy(secondsRemaining = remaining) }
                delay(1_000L)
            }
            stopScanInternal()
            log("Scan finished")
        }
    }

    fun stopScan() {
        if (!_state.value.isScanning) return
        stopScanInternal()
        log("Scan stopped")
    }

    private fun stopScanInternal() {
        scanJob?.cancel()
        scanJob = null
        scanner.stop()
        _state.update { it.copy(isScanning = false, secondsRemaining = 0) }
    }

    private fun handleScanResult(result: android.bluetooth.le.ScanResult) {
        if (!_state.value.isScanning) return

        val device = try {
            toDiscoveredDevice(result)
        } catch (_: SecurityException) {
            return
        }

        val updated = (
            _state.value.devices.filterNot { it.address == device.address } + device
            ).sortedWith(deviceComparator)

        _state.update { it.copy(devices = updated) }

        if (device.isApple && announcedAddresses.add(device.address)) {
            log(
                "Apple advertisement: ${device.apple?.typeName ?: "unknown type"} " +
                    "(${device.address})",
                LogLevel.SUCCESS,
            )
        }
    }

    private fun toDiscoveredDevice(result: android.bluetooth.le.ScanResult): DiscoveredDevice {
        val record = result.scanRecord

        val manufacturerData = mutableMapOf<Int, List<Byte>>()
        record?.getManufacturerSpecificData()?.let { data ->
            for (index in 0 until data.size()) {
                manufacturerData[data.keyAt(index)] = data.valueAt(index).toList()
            }
        }

        val apple = manufacturerData[AppleAdvertisementParser.APPLE_COMPANY_ID]
            ?.toByteArray()
            ?.let(AppleAdvertisementParser::parse)

        val advertisedName = record?.deviceName?.takeIf { it.isNotBlank() }
        val resolvedName = advertisedName ?: try {
            result.device.name?.takeIf { it.isNotBlank() }
        } catch (_: SecurityException) {
            null
        }

        return DiscoveredDevice(
            address = result.device.address,
            name = resolvedName,
            rssi = result.rssi,
            apple = apple,
            watchNameMatch = resolvedName?.contains("watch", ignoreCase = true) == true,
            serviceUuids = record?.serviceUuids?.map { it.uuid.toString() }.orEmpty(),
            manufacturerData = manufacturerData,
            rawAdvertisement = record?.bytes?.toList().orEmpty(),
            lastSeen = System.currentTimeMillis(),
        )
    }

    fun toggleAppleOnly() {
        _state.update { it.copy(appleOnly = !it.appleOnly) }
    }

    // endregion

    // region Selection and GATT

    fun selectDevice(address: String) {
        if (_state.value.isScanning) {
            stopScanInternal()
            log("Scan stopped to inspect a device")
        }

        gattExplorer.disconnect()
        _state.update {
            it.copy(
                selectedAddress = address,
                gatt = GattUiState(),
                bond = BondUiState(),
                error = null,
            )
        }
        log("Selected ${deviceLabel(address)} ($address)")
    }

    fun clearSelection() {
        gattExplorer.disconnect()
        _state.update {
            it.copy(
                selectedAddress = null,
                gatt = GattUiState(),
                bond = BondUiState(),
            )
        }
    }

    fun connectSelected() {
        val selected = _state.value
        val address = selected.selectedAddress ?: return

        if (!BlePermissions.hasConnect(app)) {
            fail("Bluetooth connect permission is missing.", LogLevel.WARN)
            return
        }

        val device = scanner.remoteDevice(address) ?: run {
            fail("This device is no longer available. Scan again.")
            return
        }

        if (_state.value.isScanning) stopScanInternal()

        _state.update {
            it.copy(gatt = GattUiState(status = GattStatus.CONNECTING), bond = BondUiState())
        }

        log("Opening GATT connection to ${deviceLabel(address)}")
        gattExplorer.connect(device, gattListener)
    }

    fun disconnectGatt() {
        gattExplorer.disconnect()
        _state.update {
            it.copy(
                gatt = it.gatt.copy(
                    status = GattStatus.DISCONNECTED,
                    detail = "Disconnected from this device.",
                ),
            )
        }
        log("GATT disconnected by user")
    }

    private val gattListener = object : GattExplorer.Listener {
        override fun onStatus(status: GattStatus, detail: String?) {
            _state.update {
                it.copy(gatt = it.gatt.copy(status = status, detail = detail))
            }
            when (status) {
                GattStatus.READY -> log(
                    "GATT ready${detail?.let { ": $it" } ?: ""}",
                    LogLevel.SUCCESS,
                )
                GattStatus.FAILED -> log(detail ?: "GATT operation failed", LogLevel.ERROR)
                else -> Unit
            }
        }

        override fun onServices(services: List<GattServiceInfo>) {
            _state.update { it.copy(gatt = it.gatt.copy(services = services)) }
        }

        override fun onInfo(entry: GattInfoEntry) {
            _state.update { current ->
                val entries = current.gatt.info.filterNot { it.label == entry.label } + entry
                current.copy(gatt = current.gatt.copy(info = entries))
            }
        }

        override fun onDisconnected(gattStatus: Int) {
            val detail = GattExplorer.gattStatusText(gattStatus)
            _state.update {
                it.copy(gatt = it.gatt.copy(status = GattStatus.DISCONNECTED, detail = detail))
            }
            log("GATT link closed: $detail", LogLevel.WARN)
        }

        override fun onLog(message: String) {
            log(message)
        }
    }

    // endregion

    // region Bonding

    @SuppressLint("MissingPermission")
    fun requestBond() {
        val current = _state.value
        val address = current.selectedAddress ?: return

        if (!BlePermissions.hasConnect(app)) {
            fail("Bluetooth connect permission is missing.", LogLevel.WARN)
            return
        }
        if (current.bond.phase == BondPhase.BONDING) return

        val device = scanner.remoteDevice(address) ?: run {
            fail("This device is no longer available. Scan again.")
            return
        }

        registerBondReceiver()

        if (device.bondState == BluetoothDevice.BOND_BONDED) {
            _state.update {
                it.copy(
                    bond = BondUiState(
                        phase = BondPhase.BONDED,
                        detail = "Android already has a bond with this device.",
                    ),
                )
            }
            log("The device is already bonded at the Android level", LogLevel.WARN)
            return
        }

        val started = try {
            device.createBond()
        } catch (_: SecurityException) {
            false
        }

        if (started) {
            _state.update {
                it.copy(
                    bond = BondUiState(
                        phase = BondPhase.REQUESTED,
                        detail = "Waiting for the watch to answer the standard BLE bond request…",
                    ),
                )
            }
            log("Standard BLE bond requested for $address", LogLevel.WARN)
        } else {
            _state.update {
                it.copy(
                    bond = BondUiState(
                        phase = BondPhase.FAILED,
                        detail = "Android could not start a bond request for this device.",
                    ),
                )
            }
            log("Bond request could not be started", LogLevel.ERROR)
        }
    }

    private fun registerBondReceiver() {
        if (bondReceiverRegistered) return
        try {
            ContextCompat.registerReceiver(
                app,
                bondReceiver,
                IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            bondReceiverRegistered = true
        } catch (_: SecurityException) {
            log("Bond status receiver could not be registered", LogLevel.ERROR)
        }
    }

    @SuppressLint("MissingPermission")
    private val bondReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != BluetoothDevice.ACTION_BOND_STATE_CHANGED) return

            val device = IntentCompat.getParcelableExtra(
                intent,
                BluetoothDevice.EXTRA_DEVICE,
                BluetoothDevice::class.java,
            ) ?: return

            if (device.address != _state.value.selectedAddress) return

            when (device.bondState) {
                BluetoothDevice.BOND_BONDING -> {
                    _state.update {
                        it.copy(
                            bond = BondUiState(
                                phase = BondPhase.BONDING,
                                detail = "Android is bonding. The watch may reject this immediately.",
                            ),
                        )
                    }
                    log("Bond state: BONDING", LogLevel.WARN)
                }

                BluetoothDevice.BOND_BONDED -> {
                    _state.update {
                        it.copy(
                            bond = BondUiState(
                                phase = BondPhase.BONDED,
                                detail = "Android reports a standard BLE bond. No Apple credentials were exchanged.",
                            ),
                        )
                    }
                    log("Bond state: BONDED at the Android level", LogLevel.SUCCESS)
                }

                else -> {
                    val phase = _state.value.bond.phase
                    if (phase == BondPhase.REQUESTED || phase == BondPhase.BONDING) {
                        _state.update {
                            it.copy(
                                bond = BondUiState(
                                    phase = BondPhase.FAILED,
                                    detail = "No bond was established. The watch likely rejected " +
                                        "the standard pairing request.",
                                ),
                            )
                        }
                        log("Bond state: BOND_NONE (no bond established)", LogLevel.WARN)
                    }
                }
            }
        }
    }

    // endregion

    fun clearLogs() {
        _state.update { it.copy(logs = emptyList()) }
        log("Log cleared")
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    private fun deviceLabel(address: String): String =
        _state.value.devices.firstOrNull { it.address == address }?.displayName ?: address

    private fun fail(message: String, level: LogLevel = LogLevel.ERROR) {
        _state.update { it.copy(error = message) }
        log(message, level)
    }

    private fun log(message: String, level: LogLevel = LogLevel.INFO) {
        val entry = LogEntry(
            timestamp = System.currentTimeMillis(),
            level = level,
            message = message,
        )
        _state.update { it.copy(logs = (it.logs + entry).takeLast(MAX_LOG_ENTRIES)) }
    }

    override fun onCleared() {
        super.onCleared()
        scanJob?.cancel()
        scanner.stop()
        gattExplorer.disconnect()
        if (bondReceiverRegistered) {
            try {
                app.unregisterReceiver(bondReceiver)
            } catch (_: IllegalArgumentException) {
                // Already unregistered.
            }
            bondReceiverRegistered = false
        }
    }

    companion object {
        private const val SCAN_SECONDS = 20
        private const val MAX_LOG_ENTRIES = 300

        private val deviceComparator =
            compareByDescending<DiscoveredDevice> { it.watchNameMatch }
                .thenByDescending { it.isApple }
                .thenByDescending { it.rssi }
                .thenBy { it.address }
    }
}
