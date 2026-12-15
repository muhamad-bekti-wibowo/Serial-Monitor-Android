package com.example.serialmonitor.data.serial

import com.example.serialmonitor.data.model.TerminalDirection
import com.example.serialmonitor.data.model.TerminalEntry
import java.util.concurrent.atomic.AtomicLong

/**
 * Thread-safe bounded ring buffer for terminal log entries.
 * Coalesces fragmented RX chunks up to newline boundaries so streaming serial lines
 * render coherently without splitting mid-word.
 */
class TerminalBuffer(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    private val lock = Any()
    private val entries = ArrayDeque<TerminalEntry>()
    private val nextId = AtomicLong(1L)
    private var openRxLine = false

    fun appendRx(bytes: ByteArray, timestampMs: Long = System.currentTimeMillis()): List<TerminalEntry> {
        if (bytes.isEmpty()) return snapshot()
        synchronized(lock) {
            var start = 0
            for (i in bytes.indices) {
                if (bytes[i] == NEWLINE_BYTE) {
                    val segment = bytes.copyOfRange(start, i + 1)
                    appendRxSegment(segment, timestampMs)
                    openRxLine = false
                    start = i + 1
                }
            }
            if (start < bytes.size) {
                val trailing = bytes.copyOfRange(start, bytes.size)
                appendRxSegment(trailing, timestampMs)
                openRxLine = true
            }
            return entries.toList()
        }
    }

    private fun appendRxSegment(segment: ByteArray, timestampMs: Long) {
        val last = entries.lastOrNull()
        if (openRxLine && last != null && last.direction == TerminalDirection.RX && last.rawBytes.size < MAX_COALESCED_LINE_BYTES) {
            entries[entries.lastIndex] = last.copy(
                rawBytes = last.rawBytes + segment,
                timestampMs = timestampMs,
            )
        } else {
            pushEntry(
                TerminalEntry(
                    id = nextId.getAndIncrement(),
                    timestampMs = timestampMs,
                    direction = TerminalDirection.RX,
                    rawBytes = segment,
                )
            )
        }
    }

    fun appendTx(bytes: ByteArray, timestampMs: Long = System.currentTimeMillis()): List<TerminalEntry> {
        synchronized(lock) {
            openRxLine = false
            pushEntry(
                TerminalEntry(
                    id = nextId.getAndIncrement(),
                    timestampMs = timestampMs,
                    direction = TerminalDirection.TX,
                    rawBytes = bytes.copyOf(),
                )
            )
            return entries.toList()
        }
    }

    fun appendMessage(
        direction: TerminalDirection,
        message: String,
        timestampMs: Long = System.currentTimeMillis(),
    ): List<TerminalEntry> {
        synchronized(lock) {
            openRxLine = false
            pushEntry(
                TerminalEntry(
                    id = nextId.getAndIncrement(),
                    timestampMs = timestampMs,
                    direction = direction,
                    textOverride = message,
                )
            )
            return entries.toList()
        }
    }

    fun clear(): List<TerminalEntry> {
        synchronized(lock) {
            entries.clear()
            openRxLine = false
            return emptyList()
        }
    }

    fun snapshot(): List<TerminalEntry> = synchronized(lock) { entries.toList() }

    private fun pushEntry(entry: TerminalEntry) {
        if (entries.size >= maxEntries) {
            entries.removeFirst()
        }
        entries.addLast(entry)
    }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 5000
        private const val MAX_COALESCED_LINE_BYTES = 4096
        private const val NEWLINE_BYTE: Byte = '\n'.code.toByte()
    }
}
