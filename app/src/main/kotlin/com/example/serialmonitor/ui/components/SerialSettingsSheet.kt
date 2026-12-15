package com.example.serialmonitor.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.serialmonitor.data.model.DisplayMode
import com.example.serialmonitor.data.model.LineEnding
import com.example.serialmonitor.data.model.Parity
import com.example.serialmonitor.data.model.SerialConfig
import com.example.serialmonitor.data.model.StopBits
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SerialSettingsSheet(
    config: SerialConfig,
    onBaudRateChange: (Int) -> Unit,
    onDataBitsChange: (Int) -> Unit,
    onStopBitsChange: (StopBits) -> Unit,
    onParityChange: (Parity) -> Unit,
    onDtrChange: (Boolean) -> Unit,
    onRtsChange: (Boolean) -> Unit,
    onLineEndingChange: (LineEnding) -> Unit,
    onDisplayModeChange: (DisplayMode) -> Unit,
    onShowTimestampChange: (Boolean) -> Unit,
    onAutoScrollChange: (Boolean) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var customBaudText by remember(config.baudRate) {
        mutableStateOf(config.baudRate.toString())
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Pengaturan Port & Terminal",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            SectionTitle("Baud Rate")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SerialConfig.COMMON_BAUD_RATES.forEach { baud ->
                    FilterChip(
                        selected = config.baudRate == baud,
                        onClick = { onBaudRateChange(baud) },
                        label = { Text(baud.toString()) },
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = customBaudText,
                    onValueChange = { input ->
                        customBaudText = input.filter { it.isDigit() }
                    },
                    label = { Text("Custom Baud Rate") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        customBaudText.toIntOrNull()?.takeIf { it > 0 }?.let(onBaudRateChange)
                    },
                ) {
                    Text("Terapkan")
                }
            }

            HorizontalDivider()

            SectionTitle("Data Bits")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SerialConfig.DATA_BITS_OPTIONS.forEach { bits ->
                    FilterChip(
                        selected = config.dataBits == bits,
                        onClick = { onDataBitsChange(bits) },
                        label = { Text("$bits bit") },
                    )
                }
            }

            SectionTitle("Stop Bits")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StopBits.entries.forEach { stop ->
                    FilterChip(
                        selected = config.stopBits == stop,
                        onClick = { onStopBitsChange(stop) },
                        label = { Text(stop.label) },
                    )
                }
            }

            SectionTitle("Parity")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Parity.entries.forEach { parity ->
                    FilterChip(
                        selected = config.parity == parity,
                        onClick = { onParityChange(parity) },
                        label = { Text(parity.label) },
                    )
                }
            }

            HorizontalDivider()

            SectionTitle("Sinyal Kontrol Hardware")
            SwitchRow(
                title = "DTR (Data Terminal Ready)",
                subtitle = "Matikan jika board Arduino/ESP32 auto-reset saat terhubung",
                checked = config.dtr,
                onCheckedChange = onDtrChange,
            )
            SwitchRow(
                title = "RTS (Request To Send)",
                subtitle = "Kontrol jalur RTS / bootloader ESP32",
                checked = config.rts,
                onCheckedChange = onRtsChange,
            )

            HorizontalDivider()

            SectionTitle("Mode Tampilan & Kirim")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DisplayMode.entries.forEach { mode ->
                    FilterChip(
                        selected = config.displayMode == mode,
                        onClick = { onDisplayModeChange(mode) },
                        label = { Text("Tampilan ${mode.label}") },
                    )
                }
            }

            SectionTitle("Line Ending (TX)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LineEnding.entries.forEach { ending ->
                    FilterChip(
                        selected = config.lineEnding == ending,
                        onClick = { onLineEndingChange(ending) },
                        label = { Text(ending.label) },
                    )
                }
            }

            SwitchRow(
                title = "Tampilkan Timestamp",
                subtitle = "Menampilkan waktu HH:mm:ss.SSS pada setiap baris log",
                checked = config.showTimestamp,
                onCheckedChange = onShowTimestampChange,
            )
            SwitchRow(
                title = "Auto-scroll Terminal",
                subtitle = "Otomatis gulir ke data terbaru",
                checked = config.autoScroll,
                onCheckedChange = onAutoScrollChange,
            )

            Column {
                Text(
                    text = "Ukuran Font Terminal: ${config.fontSizeSp} sp",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Slider(
                    value = config.fontSizeSp.toFloat(),
                    onValueChange = { onFontSizeChange(it.roundToInt()) },
                    valueRange = 10f..22f,
                    steps = 11,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
