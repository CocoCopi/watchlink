package dev.cococopi.watchlink.ble

import java.util.UUID

/** Human-readable names for standard Bluetooth SIG services and characteristics. */
object GattNames {

    val services: Map<String, String> = mapOf(
        "00001800-0000-1000-8000-00805f9b34fb" to "Generic Access",
        "00001801-0000-1000-8000-00805f9b34fb" to "Generic Attribute",
        "0000180a-0000-1000-8000-00805f9b34fb" to "Device Information",
        "0000180f-0000-1000-8000-00805f9b34fb" to "Battery Service",
        "0000180d-0000-1000-8000-00805f9b34fb" to "Heart Rate",
        "00001809-0000-1000-8000-00805f9b34fb" to "Health Thermometer",
        "00001816-0000-1000-8000-00805f9b34fb" to "Cycling Speed and Cadence",
        "0000180e-0000-1000-8000-00805f9b34fb" to "Blood Pressure",
        "00001810-0000-1000-8000-00805f9b34fb" to "Blood Glucose",
        "0000181c-0000-1000-8000-00805f9b34fb" to "User Data",
    )

    val characteristics: Map<String, String> = mapOf(
        "00002a00-0000-1000-8000-00805f9b34fb" to "Device Name",
        "00002a01-0000-1000-8000-00805f9b34fb" to "Appearance",
        "00002a04-0000-1000-8000-00805f9b34fb" to "Connection Parameters",
        "00002a05-0000-1000-8000-00805f9b34fb" to "Service Changed",
        "00002a19-0000-1000-8000-00805f9b34fb" to "Battery Level",
        "00002a23-0000-1000-8000-00805f9b34fb" to "System ID",
        "00002a24-0000-1000-8000-00805f9b34fb" to "Model Number",
        "00002a25-0000-1000-8000-00805f9b34fb" to "Serial Number",
        "00002a26-0000-1000-8000-00805f9b34fb" to "Firmware Revision",
        "00002a27-0000-1000-8000-00805f9b34fb" to "Hardware Revision",
        "00002a28-0000-1000-8000-00805f9b34fb" to "Software Revision",
        "00002a29-0000-1000-8000-00805f9b34fb" to "Manufacturer Name",
        "00002a2a-0000-1000-8000-00805f9b34fb" to "IEEE Regulatory Certification",
        "00002a50-0000-1000-8000-00805f9b34fb" to "PnP ID",
    )

    fun serviceName(uuid: UUID): String? = services[uuid.toString().lowercase()]

    fun characteristicName(uuid: UUID): String? = characteristics[uuid.toString().lowercase()]

    /** UUIDs worth reading automatically once services are discovered. */
    val readableDeviceInformation: List<String> = listOf(
        "00002a00-0000-1000-8000-00805f9b34fb",
        "00002a29-0000-1000-8000-00805f9b34fb",
        "00002a24-0000-1000-8000-00805f9b34fb",
        "00002a26-0000-1000-8000-00805f9b34fb",
        "00002a27-0000-1000-8000-00805f9b34fb",
        "00002a28-0000-1000-8000-00805f9b34fb",
        "00002a25-0000-1000-8000-00805f9b34fb",
    )

    fun describeProperties(properties: Int): List<String> {
        val result = mutableListOf<String>()
        if (properties and 0x01 != 0) result += "Broadcast"
        if (properties and 0x02 != 0) result += "Read"
        if (properties and 0x04 != 0) result += "Write without response"
        if (properties and 0x08 != 0) result += "Write"
        if (properties and 0x10 != 0) result += "Notify"
        if (properties and 0x20 != 0) result += "Indicate"
        if (properties and 0x40 != 0) result += "Signed write"
        return result
    }
}
