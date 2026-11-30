package dev.cococopi.watchlink.model

/** A single entry in the in-app session log. */
data class LogEntry(
    val timestamp: Long,
    val level: LogLevel,
    val message: String,
)

enum class LogLevel { INFO, SUCCESS, WARN, ERROR }

/** An Apple Continuity advertisement decoded from manufacturer-specific data. */
data class AppleAdvertisement(
    val type: Int,
    val typeName: String,
    val payload: List<Byte>,
    val summary: String,
    val pairingRelated: Boolean,
)

/** A Bluetooth LE device observed during a scan. */
data class DiscoveredDevice(
    val address: String,
    val name: String?,
    val rssi: Int,
    val apple: AppleAdvertisement?,
    val watchNameMatch: Boolean,
    val serviceUuids: List<String>,
    val manufacturerData: Map<Int, List<Byte>>,
    val rawAdvertisement: List<Byte>,
    val lastSeen: Long,
) {
    val displayName: String
        get() = name?.takeIf { it.isNotBlank() }
            ?: apple?.typeName
            ?: "Unnamed device"

    val isApple: Boolean
        get() = apple != null
}

data class GattCharacteristicInfo(
    val uuid: String,
    val label: String?,
    val properties: List<String>,
    val readable: Boolean,
)

data class GattServiceInfo(
    val uuid: String,
    val label: String?,
    val characteristics: List<GattCharacteristicInfo>,
)

data class GattInfoEntry(
    val label: String,
    val value: String,
)

enum class GattStatus {
    IDLE,
    CONNECTING,
    CONNECTED,
    DISCOVERING,
    READY,
    DISCONNECTED,
    FAILED,
}

data class GattUiState(
    val status: GattStatus = GattStatus.IDLE,
    val services: List<GattServiceInfo> = emptyList(),
    val info: List<GattInfoEntry> = emptyList(),
    val detail: String? = null,
)

enum class BondPhase { IDLE, REQUESTED, BONDING, BONDED, FAILED }

data class BondUiState(
    val phase: BondPhase = BondPhase.IDLE,
    val detail: String? = null,
)

data class ScanUiState(
    val isScanning: Boolean = false,
    val secondsRemaining: Int = 0,
    val devices: List<DiscoveredDevice> = emptyList(),
    val appleOnly: Boolean = true,
    val selectedAddress: String? = null,
    val logs: List<LogEntry> = emptyList(),
    val gatt: GattUiState = GattUiState(),
    val bond: BondUiState = BondUiState(),
    val error: String? = null,
)
