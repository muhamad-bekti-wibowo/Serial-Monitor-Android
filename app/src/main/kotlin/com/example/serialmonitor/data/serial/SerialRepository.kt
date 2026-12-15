package com.example.serialmonitor.data.serial

import android.content.Context
import android.hardware.usb.UsbDevice
import com.example.serialmonitor.data.model.ConnectionState
import com.example.serialmonitor.data.model.MacroCommand
import com.example.serialmonitor.data.model.SerialConfig
import com.example.serialmonitor.data.model.SerialDeviceInfo
import com.example.serialmonitor.data.model.TerminalDirection
import com.example.serialmonitor.data.model.TerminalEntry
import com.example.serialmonitor.data.preferences.SettingsRepository
import com.example.serialmonitor.util.HexUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SerialRepository(
    context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val usbManager = UsbSerialManager(context)
    private val settingsRepository = SettingsRepository(context)
    private val terminalBuffer = TerminalBuffer()

    private val _devices = MutableStateFlow<List<SerialDeviceInfo>>(emptyList())
    val devices: StateFlow<List<SerialDeviceInfo>> = _devices.asStateFlow()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _entries = MutableStateFlow<List<TerminalEntry>>(emptyList())
    val entries: StateFlow<List<TerminalEntry>> = _entries.asStateFlow()

    private val _config = MutableStateFlow(SerialConfig())
    val config: StateFlow<SerialConfig> = _config.asStateFlow()

    private val _macros = MutableStateFlow(MacroCommand.DEFAULT_MACROS)
    val macros: StateFlow<List<MacroCommand>> = _macros.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _rxByteCount = MutableStateFlow(0L)
    val rxByteCount: StateFlow<Long> = _rxByteCount.asStateFlow()

    private val _txByteCount = MutableStateFlow(0L)
    val txByteCount: StateFlow<Long> = _txByteCount.asStateFlow()

    private var pendingConnectDeviceId: Int? = null
    private var pendingConnectPortIndex: Int = 0

    private val usbListener = object : UsbSerialListener {
        override fun onDevicesChanged() {
            refreshDevices()
        }

        override fun onPermissionResult(device: UsbDevice, granted: Boolean) {
            refreshDevices()
            val pendingId = pendingConnectDeviceId
            if (pendingId == device.deviceId) {
                pendingConnectDeviceId = null
                if (granted) {
                    connectByDeviceId(device.deviceId, pendingConnectPortIndex)
                } else {
                    _connectionState.value = ConnectionState.Error("Izin USB ditolak oleh pengguna")
                    appendSystemMessage(
                        TerminalDirection.ERROR,
                        "Izin akses USB ditolak untuk ${device.productName ?: device.deviceName}"
                    )
                }
            }
        }

        override fun onDataReceived(data: ByteArray) {
            _rxByteCount.value += data.size
            if (!_isPaused.value) {
                _entries.value = terminalBuffer.appendRx(data)
            }
        }

        override fun onSerialError(error: Throwable) {
            val msg = error.message ?: "Kesalahan I/O serial"
            scope.launch {
                usbManager.disconnect()
                _connectionState.value = ConnectionState.Error(msg)
                appendSystemMessage(TerminalDirection.ERROR, "Koneksi terputus: $msg")
            }
        }

        override fun onDeviceDetached(device: UsbDevice) {
            _connectionState.value = ConnectionState.Disconnected
            appendSystemMessage(
                TerminalDirection.SYSTEM,
                "Perangkat USB dilepas (${device.productName ?: device.deviceName})"
            )
        }
    }

    init {
        usbManager.register(usbListener)
        refreshDevices()
        scope.launch {
            _config.value = settingsRepository.serialConfig.first()
            settingsRepository.serialConfig.collect { loaded ->
                _config.value = loaded
            }
        }
        scope.launch {
            settingsRepository.macros.collect { loaded ->
                _macros.value = loaded
            }
        }
    }

    fun refreshDevices() {
        _devices.value = usbManager.listDevices()
    }

    fun connect(device: SerialDeviceInfo, portIndex: Int = 0) {
        connectByDeviceId(device.deviceId, portIndex)
    }

    fun connectByDeviceId(deviceId: Int, portIndex: Int = 0) {
        val driver = usbManager.findDriverByDeviceId(deviceId)
        if (driver == null) {
            _connectionState.value = ConnectionState.Error("Driver serial tidak ditemukan untuk perangkat ini")
            appendSystemMessage(TerminalDirection.ERROR, "Driver tidak mendukung atau perangkat tidak ditemukan")
            refreshDevices()
            return
        }

        val info = _devices.value.firstOrNull { it.deviceId == deviceId } ?: SerialDeviceInfo(
            deviceId = driver.device.deviceId,
            deviceName = driver.device.deviceName,
            productName = driver.device.productName.orEmpty().ifBlank { driver.device.deviceName },
            manufacturerName = driver.device.manufacturerName.orEmpty(),
            vendorId = driver.device.vendorId,
            productId = driver.device.productId,
            driverName = driver.javaClass.simpleName.removeSuffix("SerialDriver"),
            portCount = driver.ports.size,
            hasPermission = usbManager.hasPermission(driver.device),
        )

        if (!usbManager.hasPermission(driver.device)) {
            pendingConnectDeviceId = deviceId
            pendingConnectPortIndex = portIndex
            _connectionState.value = ConnectionState.RequestingPermission(info)
            appendSystemMessage(TerminalDirection.SYSTEM, "Meminta izin USB untuk ${info.displayTitle}...")
            usbManager.requestPermission(driver.device)
            return
        }

        _connectionState.value = ConnectionState.Connecting(info)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    usbManager.connect(driver, portIndex, _config.value)
                }
            }
            result.onSuccess {
                _connectionState.value = ConnectionState.Connected(info.copy(hasPermission = true), portIndex)
                val cfg = _config.value
                appendSystemMessage(
                    TerminalDirection.SYSTEM,
                    "Terhubung ke ${info.displayTitle} [${info.driverName}] @ ${cfg.baudRate} bps (${cfg.dataBits}${cfg.parity.label.first()}${cfg.stopBits.label})"
                )
            }.onFailure { err ->
                val message = err.message ?: "Gagal menghubungkan perangkat"
                _connectionState.value = ConnectionState.Error(message)
                appendSystemMessage(TerminalDirection.ERROR, message)
            }
        }
    }

    fun disconnect() {
        usbManager.disconnect()
        if (_connectionState.value is ConnectionState.Connected ||
            _connectionState.value is ConnectionState.Connecting
        ) {
            appendSystemMessage(TerminalDirection.SYSTEM, "Koneksi diputus")
        }
        _connectionState.value = ConnectionState.Disconnected
    }

    fun updateConfig(transform: (SerialConfig) -> SerialConfig) {
        val updated = transform(_config.value)
        _config.value = updated
        scope.launch {
            settingsRepository.saveConfig(updated)
            if (_connectionState.value is ConnectionState.Connected) {
                withContext(Dispatchers.IO) {
                    runCatching { usbManager.updateParameters(updated) }
                }.onFailure { err ->
                    appendSystemMessage(
                        TerminalDirection.ERROR,
                        "Gagal menerapkan parameter port: ${err.message}"
                    )
                }
            }
        }
    }

    fun togglePause() {
        _isPaused.value = !_isPaused.value
    }

    fun clearLogs() {
        _entries.value = terminalBuffer.clear()
        _rxByteCount.value = 0L
        _txByteCount.value = 0L
    }

    fun sendText(text: String): Result<Unit> {
        val payload = HexUtils.encodeTextPayload(text, _config.value.lineEnding)
        return writeBytes(payload)
    }

    fun sendHex(hexInput: String): Result<Unit> {
        val parsed = runCatching { HexUtils.parseHexString(hexInput) }
        return parsed.fold(
            onSuccess = { bytes -> writeBytes(bytes) },
            onFailure = { err ->
                appendSystemMessage(TerminalDirection.ERROR, err.message ?: "Format HEX tidak valid")
                Result.failure(err)
            }
        )
    }

    fun sendMacro(macro: MacroCommand): Result<Unit> {
        return if (macro.isHex) {
            sendHex(macro.payload)
        } else {
            val payload = HexUtils.encodeTextPayload(macro.payload, macro.lineEnding)
            writeBytes(payload)
        }
    }

    private fun writeBytes(payload: ByteArray): Result<Unit> {
        if (_connectionState.value !is ConnectionState.Connected) {
            val err = IllegalStateException("Perangkat belum terhubung")
            appendSystemMessage(TerminalDirection.ERROR, "Tidak dapat mengirim: perangkat belum terhubung")
            return Result.failure(err)
        }
        if (payload.isEmpty()) return Result.success(Unit)

        scope.launch {
            val writeResult = withContext(Dispatchers.IO) {
                runCatching { usbManager.write(payload) }
            }
            writeResult.onSuccess {
                _txByteCount.value += payload.size
                _entries.value = terminalBuffer.appendTx(payload)
            }.onFailure { err ->
                appendSystemMessage(
                    TerminalDirection.ERROR,
                    "Gagal mengirim data: ${err.message}"
                )
            }
        }
        return Result.success(Unit)
    }

    fun addOrUpdateMacro(macro: MacroCommand) {
        val current = _macros.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.id == macro.id }
        if (existingIdx >= 0) {
            current[existingIdx] = macro
        } else {
            current.add(macro)
        }
        _macros.value = current
        scope.launch { settingsRepository.saveMacros(current) }
    }

    fun deleteMacro(id: String) {
        val updated = _macros.value.filterNot { it.id == id }
        _macros.value = updated
        scope.launch { settingsRepository.saveMacros(updated) }
    }

    private fun appendSystemMessage(direction: TerminalDirection, message: String) {
        _entries.value = terminalBuffer.appendMessage(direction, message)
    }

    companion object {
        @Volatile
        private var instance: SerialRepository? = null

        fun getInstance(context: Context): SerialRepository {
            return instance ?: synchronized(this) {
                instance ?: SerialRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
