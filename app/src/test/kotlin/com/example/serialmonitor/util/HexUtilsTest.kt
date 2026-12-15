package com.example.serialmonitor.util

import com.example.serialmonitor.data.model.LineEnding
import com.example.serialmonitor.util.HexUtils.toHexString
import com.example.serialmonitor.util.HexUtils.toPrintableAscii
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HexUtilsTest {

    @Test
    fun toHexString_formatsBytesUppercaseWithSpaces() {
        val bytes = byteArrayOf(0x00, 0x0A, 0x55, 0xFF.toByte())
        assertEquals("00 0A 55 FF", bytes.toHexString())
    }

    @Test
    fun toHexString_emptyArrayReturnsEmptyString() {
        assertEquals("", ByteArray(0).toHexString())
    }

    @Test
    fun parseHexString_handlesSpacesPrefixesAndSeparators() {
        val result = HexUtils.parseHexString("0xAA 55,0d:0a-FF")
        assertArrayEquals(byteArrayOf(0xAA.toByte(), 0x55, 0x0D, 0x0A, 0xFF.toByte()), result)
    }

    @Test
    fun parseHexString_throwsOnOddLength() {
        assertThrows(IllegalArgumentException::class.java) {
            HexUtils.parseHexString("ABC")
        }
    }

    @Test
    fun parseHexString_throwsOnInvalidCharacters() {
        assertThrows(IllegalArgumentException::class.java) {
            HexUtils.parseHexString("ZZ")
        }
    }

    @Test
    fun toPrintableAscii_replacesControlCharsExceptWhitespace() {
        val input = byteArrayOf(0x48, 0x69, 0x00, 0x07, 0x09, 0x0A, 0x7F)
        assertEquals("Hi··\t\n·", input.toPrintableAscii())
    }

    @Test
    fun encodeTextPayload_appendsConfiguredLineEnding() {
        assertArrayEquals("AT\r\n".encodeToByteArray(), HexUtils.encodeTextPayload("AT", LineEnding.CRLF))
        assertArrayEquals("AT\n".encodeToByteArray(), HexUtils.encodeTextPayload("AT", LineEnding.LF))
        assertArrayEquals("AT\r".encodeToByteArray(), HexUtils.encodeTextPayload("AT", LineEnding.CR))
        assertArrayEquals("AT".encodeToByteArray(), HexUtils.encodeTextPayload("AT", LineEnding.NONE))
    }
}
