package dev.cococopi.watchlink.ble

import dev.cococopi.watchlink.model.AppleAdvertisement

/**
 * Decodes Apple Continuity manufacturer data.
 *
 * The payload passed to [parse] is the manufacturer-specific byte array that
 * Android exposes through [android.bluetooth.le.ScanRecord.getManufacturerSpecificData],
 * which excludes the two-byte company identifier. The first remaining byte is
 * the Continuity message type.
 *
 * Type names below follow the community-documented Apple Continuity protocol.
 * Apple publishes no specification, so unknown types are labelled generically
 * rather than guessed at.
 */
object AppleAdvertisementParser {

    const val APPLE_COMPANY_ID = 0x004C

    private val typeNames = mapOf(
        0x01 to "Apple proximity",
        0x02 to "iBeacon",
        0x03 to "AirPrint",
        0x04 to "AirDrop",
        0x05 to "HomeKit",
        0x06 to "Apple device",
        0x07 to "Proximity pairing",
        0x08 to "Hey Siri",
        0x09 to "AirPlay target",
        0x0A to "AirPlay source",
        0x0B to "Magic switch",
        0x0C to "Handoff",
        0x0D to "Tethering target",
        0x0E to "Tethering source",
        0x0F to "Nearby action",
        0x10 to "Nearby info",
        0x12 to "Find My network",
        0x16 to "Proximity pairing",
        0x19 to "Find My accessory",
    )

    private val pairingRelatedTypes = setOf(0x07, 0x0F, 0x10, 0x16)

    fun parse(manufacturerPayload: ByteArray?): AppleAdvertisement? {
        if (manufacturerPayload == null || manufacturerPayload.isEmpty()) return null

        val type = manufacturerPayload[0].toInt() and 0xFF
        val body = manufacturerPayload.drop(1)
        val name = typeNames[type]
            ?: String.format(java.util.Locale.US, "Continuity message 0x%02X", type)

        return AppleAdvertisement(
            type = type,
            typeName = name,
            payload = body,
            summary = summaryFor(type),
            pairingRelated = type in pairingRelatedTypes,
        )
    }

    fun fromManufacturerData(companyId: Int, payload: ByteArray): AppleAdvertisement? =
        if (companyId == APPLE_COMPANY_ID) parse(payload) else null

    private fun summaryFor(type: Int): String = when (type) {
        0x02 -> "Location beacon. Usually unrelated to watch pairing."
        0x07, 0x16 -> "Pairing-style advertisement used by Apple accessories. " +
            "It does not grant access to watchOS activation."
        0x0F -> "Continuity action advertisement used for nearby device handoff."
        0x10 -> "State beacon used by Apple Continuity. Its flag layout is undocumented, " +
            "so the raw payload is shown without interpretation."
        0x12, 0x19 -> "Find My network advertisement."
        0x09, 0x0A -> "AirPlay discovery advertisement."
        0x0C -> "Handoff advertisement."
        0x0D, 0x0E -> "Tethering presence advertisement."
        0x05 -> "HomeKit accessory advertisement."
        else -> "Apple Continuity advertisement. The payload is shown raw."
    }
}
