package com.example.serialmonitor.util

import com.example.serialmonitor.data.model.LineEnding

object HexUtils {

    private val HEX_CHARS = "0123456789ABCDEF".toCharArray()

    /**
     * Converts a byte array to a readable hexadecimal representation.
     */
    fun ByteArray.toHexString(separator: String = " "): String {
        if (isEmpty()) return ""
        val sb = StringBuilder(size * (2 + separator.length))
        for (i in indices) {
            if (i > 0 && separator.isNotEmpty()) sb.append(separator)
            val v = this[i].toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }

    /**
     * Parses a user-supplied hex string (supports spaces, commas, colons, and `0x` prefixes)
     * into a [ByteArray]. Throws [IllegalArgumentException] if the input is malformed.
     */
    fun parseHexString(input: String): ByteArray {
        val cleaned = input
            .replace("0x", "", ignoreCase = true)
            .replace(Regex("[\\s,:-]+"), "")

        require(cleaned.isNotEmpty()) { "Input HEX tidak boleh kosong" }
        require(cleaned.length % 2 == 0) { "Jumlah digit HEX harus genap (contoh: 0A FF)" }

        return ByteArray(cleaned.length / 2) { index ->
            val high = hexDigitToInt(cleaned[index * 2])
            val low = hexDigitToInt(cleaned[index * 2 + 1])
            ((high shl 4) or low).toByte()
        }
    }

    private fun hexDigitToInt(ch: Char): Int = when (ch) {
        in '0'..'9' -> ch - '0'
        in 'a'..'f' -> ch - 'a' + 10
        in 'A'..'F' -> ch - 'A' + 10
        else -> throw IllegalArgumentException("Karakter HEX tidak valid: '$ch'")
    }

    /**
     * Decodes UTF-8 bytes while replacing non-printable ASCII control bytes
     * (except tab, LF, CR) with a middle dot so terminal rendering stays safe.
     */
    fun ByteArray.toPrintableAscii(): String {
        if (isEmpty()) return ""
        val decoded = decodeToString()
        val sb = StringBuilder(decoded.length)
        for (ch in decoded) {
            when {
                ch == '\n' || ch == '\r' || ch == '\t' -> sb.append(ch)
                ch.code < 0x20 || ch.code == 0x7F -> sb.append('·')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun appendLineEnding(bytes: ByteArray, lineEnding: LineEnding): ByteArray {
        if (lineEnding == LineEnding.NONE) return bytes
        val endingBytes = lineEnding.sequence.encodeToByteArray()
        return bytes + endingBytes
    }

    fun encodeTextPayload(text: String, lineEnding: LineEnding): ByteArray {
        return appendLineEnding(text.encodeToByteArray(), lineEnding)
    }
}
