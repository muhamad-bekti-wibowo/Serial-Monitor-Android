package com.example.serialmonitor.data.serial

import com.example.serialmonitor.data.model.TerminalDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class TerminalBufferTest {

    @Test
    fun appendRx_coalescesFragmentsUntilNewline() {
        val buffer = TerminalBuffer()
        buffer.appendRx("Temp: ".encodeToByteArray(), timestampMs = 100L)
        val entries = buffer.appendRx("25.4\nNext".encodeToByteArray(), timestampMs = 200L)

        assertEquals(2, entries.size)
        assertEquals("Temp: 25.4\n", entries[0].rawBytes.decodeToString())
        assertEquals("Next", entries[1].rawBytes.decodeToString())
    }

    @Test
    fun appendTx_closesOpenRxLine() {
        val buffer = TerminalBuffer()
        buffer.appendRx("Prompt> ".encodeToByteArray(), timestampMs = 100L)
        buffer.appendTx("AT\r\n".encodeToByteArray(), timestampMs = 150L)
        val entries = buffer.appendRx("OK\n".encodeToByteArray(), timestampMs = 200L)

        assertEquals(3, entries.size)
        assertEquals(TerminalDirection.RX, entries[0].direction)
        assertEquals(TerminalDirection.TX, entries[1].direction)
        assertEquals(TerminalDirection.RX, entries[2].direction)
    }

    @Test
    fun ringBuffer_evictsOldestBeyondMaxEntries() {
        val buffer = TerminalBuffer(maxEntries = 3)
        buffer.appendMessage(TerminalDirection.SYSTEM, "1")
        buffer.appendMessage(TerminalDirection.SYSTEM, "2")
        buffer.appendMessage(TerminalDirection.SYSTEM, "3")
        val entries = buffer.appendMessage(TerminalDirection.SYSTEM, "4")

        assertEquals(3, entries.size)
        assertEquals(listOf("2", "3", "4"), entries.map { it.textOverride })
    }
}
