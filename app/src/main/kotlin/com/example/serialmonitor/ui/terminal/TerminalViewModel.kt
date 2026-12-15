package com.example.serialmonitor.ui.terminal

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.serialmonitor.data.model.ConnectionState
import com.example.serialmonitor.data.model.DisplayMode
import com.example.serialmonitor.data.model.InputMode
import com.example.serialmonitor.data.model.LineEnding
import com.example.serialmonitor.data.model.MacroCommand
import com.example.serialmonitor.data.model.Parity
import com.example.serialmonitor.data.model.SerialConfig
import com.example.serialmonitor.data.model.SerialDeviceInfo
import com.example.serialmonitor.data.model.StopBits
import com.example.serialmonitor.data.model.TerminalEntry
import com.example.serialmonitor.data.serial.SerialRepository
import com.example.serialmonitor.util.LogExporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.UUID

data class TerminalUiState(
    val devices: List<SerialDeviceInfo> = emptyList(),
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val entries: List<TerminalEntry> = emptyList(),
    val totalEntryCount: Int = 0,
    val config: SerialConfig = SerialConfig(),
    val macros: List<MacroCommand> = MacroCommand.DEFAULT_MACROS,
    val isPaused: Boolean = false,
    val rxByteCount: Long = 0L,
    val txByteCount: Long = 0L,
    val searchQuery: String = "",
    val isSearchVisible: Boolean = false,
    val inputText: String = "",
)

class TerminalViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SerialRepository.getInstance(application)

    private val _searchQuery = MutableStateFlow("")
    private val _isSearchVisible = MutableStateFlow(false)
    private val _inputText = MutableStateFlow("")

    private data class RepoSnapshot(
        val devices: List<SerialDeviceInfo>,
        val connectionState: ConnectionState,
        val entries: List<TerminalEntry>,
        val config: SerialConfig,
        val macros: List<MacroCommand>,
        val isPaused: Boolean,
        val rxBytes: Long,
        val txBytes: Long,
    )

    private val repoFlow = combine(
        repository.devices,
        repository.connectionState,
        repository.entries,
        repository.config,
        repository.macros,
    ) { devices, conn, entries, cfg, macros ->
        RepoSnapshot(
            devices = devices,
            connectionState = conn,
            entries = entries,
            config = cfg,
            macros = macros,
            isPaused = false,
            rxBytes = 0L,
            txBytes = 0L,
        )
    }.combine(repository.isPaused) { snap, paused ->
        snap.copy(isPaused = paused)
    }.combine(repository.rxByteCount) { snap, rx ->
        snap.copy(rxBytes = rx)
    }.combine(repository.txByteCount) { snap, tx ->
        snap.copy(txBytes = tx)
    }

    val uiState: StateFlow<TerminalUiState> = combine(
        repoFlow,
        _searchQuery,
        _isSearchVisible,
        _inputText,
    ) { snap, query, searchVisible, input ->
        val filteredEntries = if (query.isBlank()) {
            snap.entries
        } else {
            val lowerQuery = query.trim().lowercase()
            snap.entries.filter { entry ->
                LogExporter.formatEntryContent(entry, snap.config.displayMode)
                    .lowercase()
                    .contains(lowerQuery)
            }
        }
        TerminalUiState(
            devices = snap.devices,
            connectionState = snap.connectionState,
            entries = filteredEntries,
            totalEntryCount = snap.entries.size,
            config = snap.config,
            macros = snap.macros,
            isPaused = snap.isPaused,
            rxByteCount = snap.rxBytes,
            txByteCount = snap.txBytes,
            searchQuery = query,
            isSearchVisible = searchVisible,
            inputText = input,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TerminalUiState(),
    )

    fun refreshDevices() {
        repository.refreshDevices()
    }

    fun connect(device: SerialDeviceInfo, portIndex: Int = 0) {
        repository.connect(device, portIndex)
    }

    fun disconnect() {
        repository.disconnect()
    }

    fun updateInputText(value: String) {
        _inputText.value = value
    }

    fun sendCurrentInput() {
        val text = _inputText.value
        val result = when (uiState.value.config.inputMode) {
            InputMode.TEXT -> repository.sendText(text)
            InputMode.HEX -> repository.sendHex(text)
        }
        if (result.isSuccess) {
            _inputText.value = ""
        }
    }

    fun sendMacro(macro: MacroCommand) {
        repository.sendMacro(macro)
    }

    fun togglePause() {
        repository.togglePause()
    }

    fun clearLogs() {
        repository.clearLogs()
    }

    fun toggleSearch() {
        val next = !_isSearchVisible.value
        _isSearchVisible.value = next
        if (!next) {
            _searchQuery.value = ""
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setBaudRate(baudRate: Int) {
        if (baudRate > 0) {
            repository.updateConfig { it.copy(baudRate = baudRate) }
        }
    }

    fun setDataBits(dataBits: Int) {
        repository.updateConfig { it.copy(dataBits = dataBits) }
    }

    fun setStopBits(stopBits: StopBits) {
        repository.updateConfig { it.copy(stopBits = stopBits) }
    }

    fun setParity(parity: Parity) {
        repository.updateConfig { it.copy(parity = parity) }
    }

    fun setDtr(enabled: Boolean) {
        repository.updateConfig { it.copy(dtr = enabled) }
    }

    fun setRts(enabled: Boolean) {
        repository.updateConfig { it.copy(rts = enabled) }
    }

    fun setLineEnding(lineEnding: LineEnding) {
        repository.updateConfig { it.copy(lineEnding = lineEnding) }
    }

    fun setDisplayMode(mode: DisplayMode) {
        repository.updateConfig { it.copy(displayMode = mode) }
    }

    fun toggleDisplayMode() {
        val next = if (uiState.value.config.displayMode == DisplayMode.ASCII) {
            DisplayMode.HEX
        } else {
            DisplayMode.ASCII
        }
        setDisplayMode(next)
    }

    fun toggleInputMode() {
        val next = if (uiState.value.config.inputMode == InputMode.TEXT) {
            InputMode.HEX
        } else {
            InputMode.TEXT
        }
        repository.updateConfig { it.copy(inputMode = next) }
    }

    fun setShowTimestamp(show: Boolean) {
        repository.updateConfig { it.copy(showTimestamp = show) }
    }

    fun setAutoScroll(enabled: Boolean) {
        repository.updateConfig { it.copy(autoScroll = enabled) }
    }

    fun setFontSizeSp(sizeSp: Int) {
        repository.updateConfig { it.copy(fontSizeSp = sizeSp.coerceIn(10, 22)) }
    }

    fun saveMacro(id: String?, label: String, payload: String, isHex: Boolean, lineEnding: LineEnding) {
        val cleanLabel = label.trim().ifBlank { payload.trim().take(12).ifBlank { "Macro" } }
        repository.addOrUpdateMacro(
            MacroCommand(
                id = id ?: UUID.randomUUID().toString(),
                label = cleanLabel,
                payload = payload,
                isHex = isHex,
                lineEnding = lineEnding,
            )
        )
    }

    fun deleteMacro(id: String) {
        repository.deleteMacro(id)
    }

    fun buildExportText(): String {
        val state = uiState.value
        return LogExporter.exportToText(
            entries = state.entries,
            displayMode = state.config.displayMode,
            includeTimestamps = state.config.showTimestamp,
        )
    }
}
