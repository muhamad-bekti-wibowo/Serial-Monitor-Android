package com.example.serialmonitor.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.serialmonitor.data.model.DisplayMode
import com.example.serialmonitor.data.model.InputMode
import com.example.serialmonitor.data.model.LineEnding
import com.example.serialmonitor.data.model.MacroCommand
import com.example.serialmonitor.data.model.Parity
import com.example.serialmonitor.data.model.SerialConfig
import com.example.serialmonitor.data.model.StopBits
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "serial_monitor_prefs")

class SettingsRepository(private val context: Context) {

    val serialConfig: Flow<SerialConfig> = context.dataStore.data.map { prefs ->
        SerialConfig(
            baudRate = prefs[KEY_BAUD_RATE] ?: 115200,
            dataBits = prefs[KEY_DATA_BITS] ?: 8,
            stopBits = prefs[KEY_STOP_BITS]?.let { runCatching { StopBits.valueOf(it) }.getOrNull() } ?: StopBits.ONE,
            parity = prefs[KEY_PARITY]?.let { runCatching { Parity.valueOf(it) }.getOrNull() } ?: Parity.NONE,
            dtr = prefs[KEY_DTR] ?: true,
            rts = prefs[KEY_RTS] ?: true,
            lineEnding = prefs[KEY_LINE_ENDING]?.let { runCatching { LineEnding.valueOf(it) }.getOrNull() } ?: LineEnding.CRLF,
            displayMode = prefs[KEY_DISPLAY_MODE]?.let { runCatching { DisplayMode.valueOf(it) }.getOrNull() } ?: DisplayMode.ASCII,
            inputMode = prefs[KEY_INPUT_MODE]?.let { runCatching { InputMode.valueOf(it) }.getOrNull() } ?: InputMode.TEXT,
            showTimestamp = prefs[KEY_SHOW_TIMESTAMP] ?: true,
            autoScroll = prefs[KEY_AUTO_SCROLL] ?: true,
            fontSizeSp = prefs[KEY_FONT_SIZE] ?: 13,
        )
    }

    val macros: Flow<List<MacroCommand>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_MACROS_JSON]
        if (raw.isNullOrBlank()) {
            MacroCommand.DEFAULT_MACROS
        } else {
            runCatching { decodeMacros(raw) }.getOrElse { MacroCommand.DEFAULT_MACROS }
        }
    }

    suspend fun saveConfig(config: SerialConfig) {
        context.dataStore.edit { prefs ->
            prefs[KEY_BAUD_RATE] = config.baudRate
            prefs[KEY_DATA_BITS] = config.dataBits
            prefs[KEY_STOP_BITS] = config.stopBits.name
            prefs[KEY_PARITY] = config.parity.name
            prefs[KEY_DTR] = config.dtr
            prefs[KEY_RTS] = config.rts
            prefs[KEY_LINE_ENDING] = config.lineEnding.name
            prefs[KEY_DISPLAY_MODE] = config.displayMode.name
            prefs[KEY_INPUT_MODE] = config.inputMode.name
            prefs[KEY_SHOW_TIMESTAMP] = config.showTimestamp
            prefs[KEY_AUTO_SCROLL] = config.autoScroll
            prefs[KEY_FONT_SIZE] = config.fontSizeSp
        }
    }

    suspend fun saveMacros(macros: List<MacroCommand>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_MACROS_JSON] = encodeMacros(macros)
        }
    }

    private fun encodeMacros(macros: List<MacroCommand>): String {
        val arr = JSONArray()
        for (macro in macros) {
            arr.put(
                JSONObject().apply {
                    put("id", macro.id)
                    put("label", macro.label)
                    put("payload", macro.payload)
                    put("isHex", macro.isHex)
                    put("lineEnding", macro.lineEnding.name)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeMacros(raw: String): List<MacroCommand> {
        val arr = JSONArray(raw)
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    MacroCommand(
                        id = obj.getString("id"),
                        label = obj.getString("label"),
                        payload = obj.getString("payload"),
                        isHex = obj.optBoolean("isHex", false),
                        lineEnding = runCatching {
                            LineEnding.valueOf(obj.optString("lineEnding", LineEnding.CRLF.name))
                        }.getOrDefault(LineEnding.CRLF),
                    )
                )
            }
        }
    }

    private companion object {
        val KEY_BAUD_RATE = intPreferencesKey("baud_rate")
        val KEY_DATA_BITS = intPreferencesKey("data_bits")
        val KEY_STOP_BITS = stringPreferencesKey("stop_bits")
        val KEY_PARITY = stringPreferencesKey("parity")
        val KEY_DTR = booleanPreferencesKey("dtr")
        val KEY_RTS = booleanPreferencesKey("rts")
        val KEY_LINE_ENDING = stringPreferencesKey("line_ending")
        val KEY_DISPLAY_MODE = stringPreferencesKey("display_mode")
        val KEY_INPUT_MODE = stringPreferencesKey("input_mode")
        val KEY_SHOW_TIMESTAMP = booleanPreferencesKey("show_timestamp")
        val KEY_AUTO_SCROLL = booleanPreferencesKey("auto_scroll")
        val KEY_FONT_SIZE = intPreferencesKey("font_size")
        val KEY_MACROS_JSON = stringPreferencesKey("macros_json")
    }
}
