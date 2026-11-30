package dev.cococopi.watchlink.util

import java.util.Locale

/**
 * Formatting helpers for raw Bluetooth payloads. Hex output is always uppercase
 * and locale-independent so logs are reproducible across devices.
 */
object Hex {
    fun encode(bytes: ByteArray, separator: String = " "): String =
        bytes.joinToString(separator) { byte -> format(byte) }

    fun encode(bytes: List<Byte>, separator: String = " "): String =
        bytes.joinToString(separator) { byte -> format(byte) }

    fun decodeTextOrHex(bytes: ByteArray?): String {
        if (bytes == null || bytes.isEmpty()) return "(empty)"
        val printable = bytes.all { byte ->
            val value = byte.toInt() and 0xFF
            value == 0x09 || value == 0x0A || value == 0x0D || value in 0x20..0x7E
        }
        return if (printable) {
            String(bytes, Charsets.UTF_8).trim().ifEmpty { "(blank)" }
        } else {
            encode(bytes)
        }
    }

    private fun format(byte: Byte): String =
        String.format(Locale.US, "%02X", byte.toInt() and 0xFF)
}
