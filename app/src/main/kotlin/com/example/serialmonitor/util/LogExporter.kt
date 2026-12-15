package com.example.serialmonitor.util

import com.example.serialmonitor.data.model.DisplayMode
import com.example.serialmonitor.data.model.TerminalDirection
import com.example.serialmonitor.data.model.TerminalEntry
import com.example.serialmonitor.util.HexUtils.toHexString
import com.example.serialmonitor.util.HexUtils.toPrintableAscii
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LogExporter {

    private val timeFormat = ThreadLocal.withInitial {
        SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    }

    fun formatTimestamp(timestampMs: Long): String {
        return timeFormat.get()?.format(Date(timestampMs)) ?: ""
    }

    fun formatEntryContent(entry: TerminalEntry, displayMode: DisplayMode): String {
        if (entry.textOverride != null) return entry.textOverride
        return when (displayMode) {
            DisplayMode.ASCII -> entry.rawBytes.toPrintableAscii().trimEnd('\r', '\n')
            DisplayMode.HEX -> entry.rawBytes.toHexString()
        }
    }

    fun exportToText(
        entries: List<TerminalEntry>,
        displayMode: DisplayMode,
        includeTimestamps: Boolean = true,
    ): String {
        if (entries.isEmpty()) return ""
        return buildString(entries.size * 48) {
            for (entry in entries) {
                if (includeTimestamps) {
                    append('[')
                    append(formatTimestamp(entry.timestampMs))
                    append("] ")
                }
                append('[')
                append(
                    when (entry.direction) {
                        TerminalDirection.RX -> "RX"
                        TerminalDirection.TX -> "TX"
                        TerminalDirection.SYSTEM -> "SYS"
                        TerminalDirection.ERROR -> "ERR"
                    }
                )
                append("] ")
                appendLine(formatEntryContent(entry, displayMode))
            }
        }
    }
}
