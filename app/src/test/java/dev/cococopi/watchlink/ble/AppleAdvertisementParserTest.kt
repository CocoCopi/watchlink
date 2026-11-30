package dev.cococopi.watchlink.ble

import dev.cococopi.watchlink.util.Hex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleAdvertisementParserTest {

    @Test
    fun `returns null for null payload`() {
        assertNull(AppleAdvertisementParser.parse(null))
    }

    @Test
    fun `returns null for empty payload`() {
        assertNull(AppleAdvertisementParser.parse(byteArrayOf()))
    }

    @Test
    fun `decodes nearby info type`() {
        val advertisement = AppleAdvertisementParser.parse(
            byteArrayOf(0x10, 0x05, 0x01, 0x22),
        )

        requireNotNull(advertisement)
        assertEquals(0x10, advertisement.type)
        assertEquals("Nearby info", advertisement.typeName)
        assertEquals(listOf<Byte>(0x05, 0x01, 0x22), advertisement.payload)
        assertTrue(advertisement.pairingRelated)
        assertTrue(advertisement.summary.isNotBlank())
    }

    @Test
    fun `decodes proximity pairing type`() {
        val advertisement = AppleAdvertisementParser.parse(byteArrayOf(0x07, 0x01, 0x20))

        requireNotNull(advertisement)
        assertEquals("Proximity pairing", advertisement.typeName)
        assertTrue(advertisement.pairingRelated)
    }

    @Test
    fun `labels unknown types without guessing`() {
        val advertisement = AppleAdvertisementParser.parse(byteArrayOf(0x7F, 0x01))

        requireNotNull(advertisement)
        assertEquals(0x7F, advertisement.type)
        assertTrue(advertisement.typeName.contains("0x7F"))
        assertFalse(advertisement.pairingRelated)
        assertEquals(listOf<Byte>(0x01), advertisement.payload)
    }

    @Test
    fun `empty body is still a valid type`() {
        val advertisement = AppleAdvertisementParser.parse(byteArrayOf(0x02))

        requireNotNull(advertisement)
        assertEquals("iBeacon", advertisement.typeName)
        assertTrue(advertisement.payload.isEmpty())
    }

    @Test
    fun `rejects non Apple company id`() {
        assertNull(AppleAdvertisementParser.fromManufacturerData(0x0075, byteArrayOf(0x10)))
    }

    @Test
    fun `accepts Apple company id`() {
        val advertisement = AppleAdvertisementParser.fromManufacturerData(
            AppleAdvertisementParser.APPLE_COMPANY_ID,
            byteArrayOf(0x0F, 0x10),
        )

        requireNotNull(advertisement)
        assertEquals("Nearby action", advertisement.typeName)
    }

    @Test
    fun `hex encoder is uppercase and spaced`() {
        assertEquals("00 7F A5", Hex.encode(byteArrayOf(0x00, 0x7F, 0xA5.toByte())))
    }

    @Test
    fun `text decoder prefers printable strings`() {
        assertEquals("Watch", Hex.decodeTextOrHex("Watch".toByteArray()))
    }

    @Test
    fun `text decoder falls back to hex for binary`() {
        assertEquals("00 01 FF", Hex.decodeTextOrHex(byteArrayOf(0x00, 0x01, 0xFF.toByte())))
    }

    @Test
    fun `text decoder handles null and empty`() {
        assertEquals("(empty)", Hex.decodeTextOrHex(null))
        assertEquals("(empty)", Hex.decodeTextOrHex(byteArrayOf()))
    }
}
