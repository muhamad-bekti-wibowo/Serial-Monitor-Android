package com.example.serialmonitor.util

import com.example.serialmonitor.data.model.DisplayMode
import com.example.serialmonitor.data.model.TerminalDirection
import com.example.serialmonitor.data.model.TerminalEntry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogExporterTest {

    @Test
    fun exportToText_formatsAsciiAndHexModes() {
        val entries = listOf(
            TerminalEntry(id = 1L, timestampMs = 0L, direction = TerminalDirection.TX, rawBytes = "AT\r\n".encodeToByteArray()),
            TerminalEntry(id = 2L, timestampMs = 1000L, direction = TerminalDirection.RX, rawBytes = "OK\r\n".encodeToByteArray()),
            TerminalEntry(id = 3L, timestampMs = 2000L, direction = TerminalDirection.SYSTEM, textOverride = "Connected"),
        )

        val asciiExport = LogExporter.exportToText(entries, DisplayMode.ASCII, includeTimestamps = false)
        assertTrue(asciiExport.contains("[TX] AT"))
        assertTrue(asciiExport.contains("[RX] OK"))
        assertTrue(asciiExport.contains("[SYS] Connected"))

        val hexExport = LogExporter.exportToText(entries, DisplayMode.HEX, includeTimestamps = false)
        assertTrue(hexExport.contains("[TX] 41 54 0D 0A"))
        assertTrue(hexExport.contains("[RX] 4F 4B 0D 0A"))
        assertFalse(hexExport.contains("[TX] AT"))
    }
}
