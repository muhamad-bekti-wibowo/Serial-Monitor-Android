package com.example.serialmonitor.data.model

enum class StopBits(val label: String) {
    ONE("1"),
    ONE_AND_HALF("1.5"),
    TWO("2"),
}

enum class Parity(val label: String) {
    NONE("None"),
    ODD("Odd"),
    EVEN("Even"),
    MARK("Mark"),
    SPACE("Space"),
}

enum class LineEnding(val sequence: String, val label: String) {
    NONE("", "None"),
    LF("\n", "LF (\\n)"),
    CR("\r", "CR (\\r)"),
    CRLF("\r\n", "CRLF (\\r\\n)"),
}

enum class DisplayMode(val label: String) {
    ASCII("ASCII"),
    HEX("HEX"),
}

enum class InputMode(val label: String) {
    TEXT("Text"),
    HEX("HEX"),
}

data class SerialConfig(
    val baudRate: Int = 115200,
    val dataBits: Int = 8,
    val stopBits: StopBits = StopBits.ONE,
    val parity: Parity = Parity.NONE,
    val dtr: Boolean = true,
    val rts: Boolean = true,
    val lineEnding: LineEnding = LineEnding.CRLF,
    val displayMode: DisplayMode = DisplayMode.ASCII,
    val inputMode: InputMode = InputMode.TEXT,
    val showTimestamp: Boolean = true,
    val autoScroll: Boolean = true,
    val fontSizeSp: Int = 13,
) {
    companion object {
        val COMMON_BAUD_RATES = listOf(
            1200, 2400, 4800, 9600, 19200, 38400, 57600,
            115200, 230400, 460800, 921600
        )
        val DATA_BITS_OPTIONS = listOf(5, 6, 7, 8)
    }
}

data class SerialDeviceInfo(
    val deviceId: Int,
    val deviceName: String,
    val productName: String,
    val manufacturerName: String,
    val vendorId: Int,
    val productId: Int,
    val driverName: String,
    val portCount: Int,
    val hasPermission: Boolean,
) {
    val vidPidLabel: String
        get() = "%04X:%04X".format(vendorId, productId)

    val displayTitle: String
        get() = productName.ifBlank { driverName }
}

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class RequestingPermission(val device: SerialDeviceInfo) : ConnectionState
    data class Connecting(val device: SerialDeviceInfo) : ConnectionState
    data class Connected(val device: SerialDeviceInfo, val portIndex: Int = 0) : ConnectionState
    data class Error(val message: String) : ConnectionState
}

enum class TerminalDirection {
    RX,
    TX,
    SYSTEM,
    ERROR,
}

data class TerminalEntry(
    val id: Long,
    val timestampMs: Long,
    val direction: TerminalDirection,
    val rawBytes: ByteArray = ByteArray(0),
    val textOverride: String? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TerminalEntry) return false
        return id == other.id &&
            timestampMs == other.timestampMs &&
            direction == other.direction &&
            rawBytes.contentEquals(other.rawBytes) &&
            textOverride == other.textOverride
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + timestampMs.hashCode()
        result = 31 * result + direction.hashCode()
        result = 31 * result + rawBytes.contentHashCode()
        result = 31 * result + (textOverride?.hashCode() ?: 0)
        return result
    }
}

data class MacroCommand(
    val id: String,
    val label: String,
    val payload: String,
    val isHex: Boolean = false,
    val lineEnding: LineEnding = LineEnding.CRLF,
) {
    companion object {
        val DEFAULT_MACROS = listOf(
            MacroCommand(id = "at", label = "AT", payload = "AT", isHex = false, lineEnding = LineEnding.CRLF),
            MacroCommand(id = "help", label = "HELP", payload = "HELP", isHex = false, lineEnding = LineEnding.CRLF),
            MacroCommand(id = "status", label = "STATUS", payload = "STATUS", isHex = false, lineEnding = LineEnding.LF),
            MacroCommand(id = "ping_hex", label = "PING 0xAA", payload = "AA 55 01", isHex = true, lineEnding = LineEnding.NONE),
        )
    }
}
