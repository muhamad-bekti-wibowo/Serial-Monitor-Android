package com.example.serialmonitor.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.serialmonitor.data.model.LineEnding
import com.example.serialmonitor.data.model.MacroCommand

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MacroBar(
    macros: List<MacroCommand>,
    enabled: Boolean,
    onRunMacro: (MacroCommand) -> Unit,
    onEditMacro: (MacroCommand) -> Unit,
    onAddMacro: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(macros, key = { it.id }) { macro ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (enabled) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                },
                modifier = Modifier.combinedClickable(
                    enabled = true,
                    onClick = { onRunMacro(macro) },
                    onLongClick = { onEditMacro(macro) },
                ),
            ) {
                Text(
                    text = macro.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
        item {
            IconButton(
                onClick = onAddMacro,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Tambah Macro",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MacroEditorDialog(
    initialMacro: MacroCommand?,
    onSave: (id: String?, label: String, payload: String, isHex: Boolean, lineEnding: LineEnding) -> Unit,
    onDelete: ((String) -> Unit)?,
    onDismiss: () -> Unit,
) {
    var label by remember(initialMacro) { mutableStateOf(initialMacro?.label.orEmpty()) }
    var payload by remember(initialMacro) { mutableStateOf(initialMacro?.payload.orEmpty()) }
    var isHex by remember(initialMacro) { mutableStateOf(initialMacro?.isHex ?: false) }
    var lineEnding by remember(initialMacro) { mutableStateOf(initialMacro?.lineEnding ?: LineEnding.CRLF) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialMacro == null) "Tambah Macro" else "Edit Macro") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label Tombol") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = payload,
                    onValueChange = { payload = it },
                    label = { Text(if (isHex) "Payload HEX (mis. AA 55 01)" else "Perintah Teks") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Kirim sebagai HEX", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isHex, onCheckedChange = { isHex = it })
                }
                if (!isHex) {
                    Text("Line Ending", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LineEnding.entries.forEach { ending ->
                            FilterChip(
                                selected = lineEnding == ending,
                                onClick = { lineEnding = ending },
                                label = { Text(ending.label) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (payload.isNotBlank()) {
                        onSave(initialMacro?.id, label, payload, isHex, lineEnding)
                        onDismiss()
                    }
                },
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            Row {
                if (initialMacro != null && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(initialMacro.id)
                            onDismiss()
                        },
                    ) {
                        Text("Hapus", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal")
                }
            }
        },
    )
}
