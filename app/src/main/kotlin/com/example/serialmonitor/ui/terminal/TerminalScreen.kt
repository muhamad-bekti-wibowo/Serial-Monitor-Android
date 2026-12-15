package com.example.serialmonitor.ui.terminal

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.UsbOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.serialmonitor.data.model.ConnectionState
import com.example.serialmonitor.data.model.DisplayMode
import com.example.serialmonitor.data.model.InputMode
import com.example.serialmonitor.data.model.LineEnding
import com.example.serialmonitor.data.model.MacroCommand
import com.example.serialmonitor.data.model.TerminalDirection
import com.example.serialmonitor.data.model.TerminalEntry
import com.example.serialmonitor.ui.components.DevicePickerDialog
import com.example.serialmonitor.ui.components.MacroBar
import com.example.serialmonitor.ui.components.MacroEditorDialog
import com.example.serialmonitor.ui.components.SerialSettingsSheet
import com.example.serialmonitor.util.LogExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TerminalBackground = Color(0xFF0D1117)
private val TerminalRxColor = Color(0xFF58D68D)
private val TerminalTxColor = Color(0xFF5DADE2)
private val TerminalSysColor = Color(0xFF8B949E)
private val TerminalErrColor = Color(0xFFFF6B6B)
private val TerminalTimestampColor = Color(0xFF6E7681)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(
    modifier: Modifier = Modifier,
    viewModel: TerminalViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showDevicePicker by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var editingMacro by remember { mutableStateOf<MacroCommand?>(null) }
    var showNewMacroDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val content = viewModel.buildExportText()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                } ?: error("Tidak dapat membuka file tujuan")
            }.onSuccess {
                Toast.makeText(context, "Log berhasil diekspor", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, "Gagal ekspor: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val isConnected = state.connectionState is ConnectionState.Connected

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatusDot(connectionState = state.connectionState)
                            Text(
                                text = when (val conn = state.connectionState) {
                                    is ConnectionState.Connected -> conn.device.displayTitle
                                    is ConnectionState.Connecting -> "Menghubungkan..."
                                    is ConnectionState.RequestingPermission -> "Izin USB..."
                                    is ConnectionState.Error -> "Serial Monitor (Error)"
                                    ConnectionState.Disconnected -> "Serial Monitor"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = buildStatusSubtitle(state),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { showSettingsSheet = true },
                        )
                    }
                },
                actions = {
                    if (isConnected) {
                        IconButton(onClick = { viewModel.disconnect() }) {
                            Icon(
                                imageVector = Icons.Default.UsbOff,
                                contentDescription = "Putuskan Koneksi",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                viewModel.refreshDevices()
                                showDevicePicker = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Usb,
                                contentDescription = "Hubungkan USB OTG",
                            )
                        }
                    }

                    IconButton(onClick = { viewModel.togglePause() }) {
                        Icon(
                            imageVector = if (state.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (state.isPaused) "Lanjutkan Stream" else "Jeda Stream",
                        )
                    }

                    IconButton(onClick = { viewModel.toggleSearch() }) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Cari Log",
                        )
                    }

                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu Lainnya")
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Pengaturan Port") },
                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showSettingsSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Pilih Perangkat USB") },
                                leadingIcon = { Icon(Icons.Default.Usb, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.refreshDevices()
                                    showDevicePicker = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Bersihkan Log") },
                                leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.clearLogs()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Ekspor Log (.txt)") },
                                leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                                enabled = state.entries.isNotEmpty(),
                                onClick = {
                                    showMoreMenu = false
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                                    exportLauncher.launch("serial_log_$stamp.txt")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Bagikan Log") },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                enabled = state.entries.isNotEmpty(),
                                onClick = {
                                    showMoreMenu = false
                                    val shareText = viewModel.buildExportText()
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Serial Monitor Log")
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Bagikan Log Serial"))
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            if (state.isSearchVisible) {
                SearchStrip(
                    query = state.searchQuery,
                    onQueryChange = viewModel::updateSearchQuery,
                    onClose = viewModel::toggleSearch,
                )
            }

            TelemetryStrip(
                rxBytes = state.rxByteCount,
                txBytes = state.txByteCount,
                displayMode = state.config.displayMode,
                isPaused = state.isPaused,
                onToggleDisplayMode = viewModel::toggleDisplayMode,
                onClearLogs = viewModel::clearLogs,
            )

            TerminalLogArea(
                entries = state.entries,
                displayMode = state.config.displayMode,
                showTimestamp = state.config.showTimestamp,
                autoScroll = state.config.autoScroll,
                isPaused = state.isPaused,
                fontSizeSp = state.config.fontSizeSp,
                isConnected = isConnected,
                onOpenDevicePicker = {
                    viewModel.refreshDevices()
                    showDevicePicker = true
                },
                modifier = Modifier.weight(1f),
            )

            HorizontalDivider()

            MacroBar(
                macros = state.macros,
                enabled = isConnected,
                onRunMacro = viewModel::sendMacro,
                onEditMacro = { editingMacro = it },
                onAddMacro = { showNewMacroDialog = true },
            )

            InputCommandBar(
                inputText = state.inputText,
                inputMode = state.config.inputMode,
                lineEnding = state.config.lineEnding,
                isConnected = isConnected,
                onInputChange = viewModel::updateInputText,
                onToggleInputMode = viewModel::toggleInputMode,
                onCycleLineEnding = {
                    val entries = LineEnding.entries
                    val next = entries[(entries.indexOf(state.config.lineEnding) + 1) % entries.size]
                    viewModel.setLineEnding(next)
                },
                onSend = viewModel::sendCurrentInput,
            )
        }
    }

    if (showDevicePicker) {
        DevicePickerDialog(
            devices = state.devices,
            onRefresh = viewModel::refreshDevices,
            onSelectDevice = { device ->
                showDevicePicker = false
                viewModel.connect(device)
            },
            onDismiss = { showDevicePicker = false },
        )
    }

    if (showSettingsSheet) {
        SerialSettingsSheet(
            config = state.config,
            onBaudRateChange = viewModel::setBaudRate,
            onDataBitsChange = viewModel::setDataBits,
            onStopBitsChange = viewModel::setStopBits,
            onParityChange = viewModel::setParity,
            onDtrChange = viewModel::setDtr,
            onRtsChange = viewModel::setRts,
            onLineEndingChange = viewModel::setLineEnding,
            onDisplayModeChange = viewModel::setDisplayMode,
            onShowTimestampChange = viewModel::setShowTimestamp,
            onAutoScrollChange = viewModel::setAutoScroll,
            onFontSizeChange = viewModel::setFontSizeSp,
            onDismiss = { showSettingsSheet = false },
        )
    }

    if (showNewMacroDialog || editingMacro != null) {
        MacroEditorDialog(
            initialMacro = editingMacro,
            onSave = viewModel::saveMacro,
            onDelete = if (editingMacro != null) viewModel::deleteMacro else null,
            onDismiss = {
                showNewMacroDialog = false
                editingMacro = null
            },
        )
    }
}

@Composable
private fun StatusDot(connectionState: ConnectionState) {
    val color = when (connectionState) {
        is ConnectionState.Connected -> Color(0xFF2ECC71)
        is ConnectionState.Connecting,
        is ConnectionState.RequestingPermission -> Color(0xFFF39C12)
        is ConnectionState.Error -> Color(0xFFE74C3C)
        ConnectionState.Disconnected -> Color(0xFF95A5A6)
    }
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(color),
    )
}

private fun buildStatusSubtitle(state: TerminalUiState): String {
    val cfg = state.config
    val frame = "${cfg.dataBits}${cfg.parity.label.first()}${cfg.stopBits.label}"
    val portInfo = "${cfg.baudRate} bps • $frame"
    return when (val conn = state.connectionState) {
        is ConnectionState.Connected -> "${conn.device.driverName} (${conn.device.vidPidLabel}) • $portInfo"
        is ConnectionState.Error -> "${conn.message} • $portInfo"
        else -> "Ketuk untuk atur port • $portInfo"
    }
}

@Composable
private fun SearchStrip(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Filter log...") },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Tutup pencarian")
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun TelemetryStrip(
    rxBytes: Long,
    txBytes: Long,
    displayMode: DisplayMode,
    isPaused: Boolean,
    onToggleDisplayMode: () -> Unit,
    onClearLogs: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "RX: $rxBytes B",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "TX: $txBytes B",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.secondary,
                )
                if (isPaused) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text(
                            text = "PAUSED",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.clickable(onClick = onToggleDisplayMode),
                ) {
                    Text(
                        text = displayMode.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                IconButton(
                    onClick = onClearLogs,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "Bersihkan Log",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TerminalLogArea(
    entries: List<TerminalEntry>,
    displayMode: DisplayMode,
    showTimestamp: Boolean,
    autoScroll: Boolean,
    isPaused: Boolean,
    fontSizeSp: Int,
    isConnected: Boolean,
    onOpenDevicePicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    LaunchedEffect(entries.size, entries.lastOrNull()?.rawBytes?.size, autoScroll, isPaused) {
        if (autoScroll && !isPaused && entries.isNotEmpty()) {
            listState.scrollToItem(entries.lastIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .background(TerminalBackground),
    ) {
        if (entries.isEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Default.Usb,
                    contentDescription = null,
                    tint = TerminalSysColor,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (isConnected) "Menunggu data serial..." else "Belum ada koneksi USB OTG",
                    color = Color(0xFFE6EDF3),
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isConnected) {
                        "Kirim perintah di bawah atau tunggu output dari mikrokontroler."
                    } else {
                        "Colokkan kabel OTG lalu ketuk di sini atau ikon USB di pojok kanan atas."
                    },
                    color = TerminalSysColor,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = if (!isConnected) Modifier.clickable(onClick = onOpenDevicePicker) else Modifier,
                )
            }
        } else {
            SelectionContainer {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(entries, key = { it.id }) { entry ->
                        TerminalLineRow(
                            entry = entry,
                            displayMode = displayMode,
                            showTimestamp = showTimestamp,
                            fontSizeSp = fontSizeSp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TerminalLineRow(
    entry: TerminalEntry,
    displayMode: DisplayMode,
    showTimestamp: Boolean,
    fontSizeSp: Int,
) {
    val contentColor = when (entry.direction) {
        TerminalDirection.RX -> TerminalRxColor
        TerminalDirection.TX -> TerminalTxColor
        TerminalDirection.SYSTEM -> TerminalSysColor
        TerminalDirection.ERROR -> TerminalErrColor
    }
    val prefix = when (entry.direction) {
        TerminalDirection.RX -> ""
        TerminalDirection.TX -> "> "
        TerminalDirection.SYSTEM -> "* "
        TerminalDirection.ERROR -> "! "
    }
    val text = LogExporter.formatEntryContent(entry, displayMode)

    val annotated = buildAnnotatedString {
        if (showTimestamp) {
            withStyle(SpanStyle(color = TerminalTimestampColor)) {
                append(LogExporter.formatTimestamp(entry.timestampMs))
                append(' ')
            }
        }
        withStyle(SpanStyle(color = contentColor)) {
            append(prefix)
            append(text)
        }
    }

    Text(
        text = annotated,
        fontFamily = FontFamily.Monospace,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp + 5).sp,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun InputCommandBar(
    inputText: String,
    inputMode: InputMode,
    lineEnding: LineEnding,
    isConnected: Boolean,
    onInputChange: (String) -> Unit,
    onToggleInputMode: () -> Unit,
    onCycleLineEnding: () -> Unit,
    onSend: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModePill(
                    text = "Mode: ${inputMode.label}",
                    onClick = onToggleInputMode,
                )
                if (inputMode == InputMode.TEXT) {
                    ModePill(
                        text = "EOL: ${lineEnding.label}",
                        onClick = onCycleLineEnding,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    placeholder = {
                        Text(
                            if (inputMode == InputMode.HEX) "Contoh: AA 55 0D 0A" else "Ketik perintah serial...",
                            fontFamily = FontFamily.Monospace,
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    modifier = Modifier.weight(1f),
                )

                FilledIconButton(
                    onClick = onSend,
                    enabled = isConnected || inputText.isNotBlank(),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Kirim",
                    )
                }
            }
        }
    }
}

@Composable
private fun ModePill(text: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
