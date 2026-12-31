package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ObdProtocolParser
import com.example.model.DiagTab
import com.example.model.ElmConnectionState
import com.example.model.SsatParamId
import com.example.ui.components.DtcCodeCard
import com.example.ui.components.ElmConnectionCard
import com.example.ui.components.Kwp2101DecodedSection
import com.example.ui.components.Kwp2101LivePanel
import com.example.ui.components.SsatArcGauge
import com.example.ui.components.SsatParamCard
import com.example.ui.components.TerminalLogRow
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitObsidian
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldEngine
import com.example.ui.theme.IceWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateSilver
import com.example.viewmodel.DiagUiState
import com.example.viewmodel.DiagViewModel

private val QUICK_COMMANDS = listOf(
    "ATZ", "ATI", "ATRV", "ATDP", "ATSP5", "ATSH8111F1", "ATH1", "ATS1",
    "1081", "1A80", "2101", "1800FF00", "17FF00", "14FF00",
    "0100", "0101", "010C", "03", "07", "3E", "ATFI", "ATSH8110F1", "ATSHC133F1"
)

@Composable
fun DiagnosticsScreen(
    onBack: () -> Unit,
    diagViewModel: DiagViewModel = viewModel()
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by diagViewModel.uiState.collectAsStateWithLifecycle()
    var showClearDialog by remember { mutableStateOf(false) }
    var customCommand by remember { mutableStateOf("") }
    var kwpOnlyChanged by remember { mutableStateOf(false) }
    var showRawKwpBytes by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                diagViewModel.refreshBluetoothState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val copyLogsToClipboard: () -> Unit = {
        val text = diagViewModel.formatLogsForCopy()
        if (text.isNotBlank()) {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText("KeyLess ELM327 Log", text))
            diagViewModel.notifyLogsCopied()
        }
    }

    val copyKwpChangingBytes: () -> Unit = {
        val text = diagViewModel.formatKwpChangingBytesForCopy()
        if (text.isNotBlank()) {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText("KeyLess SSAT 2101 Changing Bytes", text))
            diagViewModel.notifyKwpChangingBytesCopied()
        }
    }

    val isConnected = state.connectionState is ElmConnectionState.Connected

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CockpitObsidian)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            DiagTopBar(
                isConnected = isConnected,
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "connection_card") {
                    ElmConnectionCard(
                        state = state,
                        onSelectConnectionType = diagViewModel::setConnectionType,
                        onSelectProtocol = diagViewModel::setProtocol,
                        onSelectHeaderProfile = diagViewModel::setHeaderProfile,
                        onAutoProbeEcu = diagViewModel::autoProbeEcu,
                        onSelectDevice = diagViewModel::selectBluetoothDevice,
                        onRefreshBluetooth = diagViewModel::refreshBluetoothState,
                        onRequestPermission = diagViewModel::requestBluetoothPermissions,
                        onOpenAppSettings = diagViewModel::openAppSettings,
                        onWifiHostChange = diagViewModel::updateWifiHost,
                        onWifiPortChange = diagViewModel::updateWifiPort,
                        onConnect = diagViewModel::connect,
                        onDisconnect = diagViewModel::disconnect
                    )
                }

                item(key = "tabs") {
                    DiagTabBar(
                        activeTab = state.activeTab,
                        onSelectTab = diagViewModel::setActiveTab
                    )
                }

                when (state.activeTab) {
                    DiagTab.LIVE_PARAMS -> {
                        item(key = "live_controls") {
                            LiveParamsControls(
                                isConnected = isConnected,
                                isPolling = state.isPollingLive,
                                onTogglePolling = diagViewModel::toggleLivePolling,
                                onPollOnce = diagViewModel::pollOnce
                            )
                        }

                        val connectedState = state.connectionState as? ElmConnectionState.Connected
                        if (connectedState != null && !connectedState.ecuResponding && !state.ecuDiagnosticHint.isNullOrBlank()) {
                            item(key = "live_ecu_hint") {
                                EcuHintBanner(hint = state.ecuDiagnosticHint!!)
                            }
                        }

                        if (!isConnected && state.liveReadings.isEmpty() && state.kwp2101Snapshot == null) {
                            item(key = "live_empty") {
                                EmptyConnectionBanner(
                                    title = "آداپتور ELM327 متصل نیست",
                                    body = "برای نمایش زنده پارامترهای ECU (SSAT)، ابتدا آداپتور را به پورت OBD خودرو وصل کرده و از بخش بالا متصل شوید. هدر پیش‌فرض برای SSAT H43M روی 81 11 F1 تنظیم شده است."
                                )
                            }
                        } else if (state.kwp2101Active && state.kwp2101Snapshot != null) {
                            val snapshot = state.kwp2101Snapshot!!
                            item(key = "kwp_hero_gauges") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SsatArcGauge(
                                        title = "دور موتور ~",
                                        reading = state.liveReadings[SsatParamId.RPM],
                                        minValue = 0f,
                                        maxValue = 7000f,
                                        unit = "RPM",
                                        accentColor = ElectricCyan,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SsatArcGauge(
                                        title = "سرعت ~",
                                        reading = state.liveReadings[SsatParamId.VEHICLE_SPEED],
                                        minValue = 0f,
                                        maxValue = 180f,
                                        unit = "km/h",
                                        accentColor = EmeraldEngine,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SsatArcGauge(
                                        title = "ولتاژ باتری",
                                        reading = state.liveReadings[SsatParamId.BATTERY_VOLTAGE],
                                        minValue = 10f,
                                        maxValue = 16f,
                                        unit = "V",
                                        accentColor = AmberFlasher,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            item(key = "kwp_decoded_section") {
                                val decodedParams = remember(snapshot.bytes) {
                                    ObdProtocolParser.decodeKwp2101Parameters(snapshot.bytes)
                                }
                                Kwp2101DecodedSection(
                                    decodedParams = decodedParams,
                                    pollCount = snapshot.pollCount,
                                    byteCount = snapshot.bytes.size
                                )
                            }
                            item(key = "kwp_raw_actions") {
                                val sessionChangedCount = remember(state.kwp2101History) {
                                    ObdProtocolParser.getKwpChangingIndices(state.kwp2101History).size
                                }
                                val historyFrameCount = state.kwp2101History.size.coerceAtLeast(1)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = copyKwpChangingBytes,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("diag_kwp_copy_changing_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, AmberFlasher.copy(alpha = 0.8f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = "کپی لاگ بایت‌های متغیر 2101",
                                            tint = AmberFlasher,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "کپی لاگ بایت‌های متغیر ($sessionChangedCount بایت / $historyFrameCount فریم)",
                                            color = AmberFlasher,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { showRawKwpBytes = !showRawKwpBytes },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("diag_kwp_toggle_raw_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, if (showRawKwpBytes) ElectricCyan else CockpitOutline)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Terminal,
                                            contentDescription = null,
                                            tint = if (showRawKwpBytes) ElectricCyan else SlateSilver,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (showRawKwpBytes) {
                                                "مخفی کردن بایت‌های خام 2101 (${snapshot.bytes.size})"
                                            } else {
                                                "نمایش بایت‌های خام 2101 (${snapshot.bytes.size})"
                                            },
                                            color = if (showRawKwpBytes) ElectricCyan else SlateSilver,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            if (showRawKwpBytes) {
                                item(key = "kwp_2101_panel") {
                                    val sessionChangedCount = remember(state.kwp2101History) {
                                        ObdProtocolParser.getKwpChangingIndices(state.kwp2101History).size
                                    }
                                    Kwp2101LivePanel(
                                        snapshot = snapshot,
                                        onlyChanged = kwpOnlyChanged,
                                        onToggleOnlyChanged = { kwpOnlyChanged = it },
                                        historyFrameCount = state.kwp2101History.size.coerceAtLeast(1),
                                        sessionChangedCount = sessionChangedCount,
                                        onCopyChangingBytes = copyKwpChangingBytes
                                    )
                                }
                            }
                        } else {
                            item(key = "hero_gauges") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SsatArcGauge(
                                        title = "دور موتور",
                                        reading = state.liveReadings[SsatParamId.RPM],
                                        minValue = 0f,
                                        maxValue = 7000f,
                                        unit = "RPM",
                                        accentColor = ElectricCyan,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SsatArcGauge(
                                        title = "دمای آب",
                                        reading = state.liveReadings[SsatParamId.COOLANT_TEMP],
                                        minValue = 40f,
                                        maxValue = 120f,
                                        unit = "°C",
                                        accentColor = EmeraldEngine,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SsatArcGauge(
                                        title = "ولتاژ باتری",
                                        reading = state.liveReadings[SsatParamId.BATTERY_VOLTAGE],
                                        minValue = 10f,
                                        maxValue = 16f,
                                        unit = "V",
                                        accentColor = AmberFlasher,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            val gridParams = SsatParamId.entries.chunked(2)
                            items(gridParams, key = { pair -> pair.joinToString("_") { it.name } }) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SsatParamCard(
                                        param = pair[0],
                                        reading = state.liveReadings[pair[0]],
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (pair.size > 1) {
                                        SsatParamCard(
                                            param = pair[1],
                                            reading = state.liveReadings[pair[1]],
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        if (state.kwp2101History.isNotEmpty() && !(state.kwp2101Active && state.kwp2101Snapshot != null)) {
                            item(key = "kwp_saved_history_copy") {
                                val savedChanged = remember(state.kwp2101History) {
                                    ObdProtocolParser.getKwpChangingIndices(state.kwp2101History).size
                                }
                                OutlinedButton(
                                    onClick = copyKwpChangingBytes,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("diag_kwp_copy_saved_changing_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, AmberFlasher.copy(alpha = 0.8f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "کپی لاگ بایت‌های متغیر ذخیره‌شده",
                                        tint = AmberFlasher,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "کپی لاگ بایت‌های متغیر ذخیره‌شده ($savedChanged بایت / ${state.kwp2101History.size} فریم)",
                                        color = AmberFlasher,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    DiagTab.FAULT_CODES -> {
                        item(key = "dtc_actions") {
                            FaultCodesControls(
                                state = state,
                                isConnected = isConnected,
                                onScan = diagViewModel::scanFaultCodes,
                                onRequestClear = { showClearDialog = true }
                            )
                        }

                        val connectedState = state.connectionState as? ElmConnectionState.Connected
                        if (connectedState != null && !connectedState.ecuResponding && !state.ecuDiagnosticHint.isNullOrBlank()) {
                            item(key = "dtc_ecu_hint") {
                                EcuHintBanner(hint = state.ecuDiagnosticHint!!)
                            }
                        }

                        if (!state.lastDtcMethodFa.isNullOrBlank()) {
                            item(key = "dtc_method_badge") {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = ElectricCyanContainer.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "روش خواندن خطا: ${state.lastDtcMethodFa}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        if (!isConnected && !state.hasScannedDtc) {
                            item(key = "dtc_empty_disconnected") {
                                EmptyConnectionBanner(
                                    title = "آماده عیب‌یابی ECU",
                                    body = "پس از اتصال به آداپتور ELM327 و باز بودن سوئیچ خودرو، دکمه «اسکن خطاها» را بزنید تا خطاهای فعال (03)، معلق (07) و همچنین سرویس‌های KWP2000 (1800FF00 / 17FF00) خوانده شوند."
                                )
                            }
                        } else if (state.hasScannedDtc && state.activeDtcs.isEmpty() && state.pendingDtcs.isEmpty()) {
                            item(key = "dtc_clean") {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = EmeraldContainer.copy(alpha = 0.5f),
                                    border = BorderStroke(1.dp, EmeraldEngine.copy(alpha = 0.55f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = EmeraldEngine,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = "هیچ کد خطایی ثبت نشده است",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = EmeraldEngine
                                            )
                                            Text(
                                                text = "حافظه خطای فعال و معلق ECU پاک است.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SlateSilver
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            val allDtcs = state.activeDtcs + state.pendingDtcs
                            items(allDtcs, key = { "${it.code}_${it.isPending}" }) { dtc ->
                                DtcCodeCard(dtc = dtc)
                            }
                        }
                    }

                    DiagTab.TERMINAL -> {
                        item(key = "terminal_controls") {
                            TerminalControls(
                                command = customCommand,
                                isConnected = isConnected,
                                logCount = state.terminalLogs.size,
                                onCommandChange = { customCommand = it },
                                onSend = { cmd ->
                                    diagViewModel.sendManualCommand(cmd)
                                    customCommand = ""
                                },
                                onQuickCommand = diagViewModel::sendManualCommand,
                                onCopyLogs = copyLogsToClipboard,
                                onClearLogs = diagViewModel::clearTerminalLogs
                            )
                        }

                        if (state.terminalLogs.isEmpty()) {
                            item(key = "terminal_empty") {
                                EmptyConnectionBanner(
                                    title = "ترمینال خام AT / KWP2000",
                                    body = "اینجا می‌توانید دستورات مستقیم مانند ATZ، ATRV، 0100 یا 2101 (خواندن بلاک‌های اختصاصی SSAT) را به آداپتور ارسال کرده و پاسخ هگز را مشاهده کنید."
                                )
                            }
                        } else {
                            items(state.terminalLogs, key = { it.id }) { entry ->
                                TerminalLogRow(entry = entry)
                            }
                        }
                    }
                }

                item(key = "bottom_space") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = CockpitSurface,
            titleContentColor = IceWhite,
            textContentColor = SlateSilver,
            icon = {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = AmberFlasher
                )
            },
            title = { Text("پاک کردن کدهای خطای ECU") },
            text = {
                Text("قبل از ارسال دستور 04 مطمئن شوید سوئیچ باز است و موتور خودرو خاموش می‌باشد. با این کار چراغ چک و داده‌های خطا بازنشانی می‌شوند. ادامه می‌دهید؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        diagViewModel.clearFaultCodes()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonLock,
                        contentColor = IceWhite
                    ),
                    modifier = Modifier.testTag("diag_confirm_clear_dtc")
                ) {
                    Text("بله، پاک کن")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("انصراف", color = SlateSilver)
                }
            }
        )
    }
}

@Composable
private fun DiagTopBar(
    isConnected: Boolean,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CockpitCard)
                    .border(1.dp, CockpitOutline, RoundedCornerShape(12.dp))
                    .testTag("diag_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "بازگشت به ریموت",
                    tint = IceWhite
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "دیاگ ELM327 و SSAT",
                    style = MaterialTheme.typography.titleMedium,
                    color = IceWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "عیب‌یابی ECU و نمایش زنده پارامترها",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = if (isConnected) EmeraldContainer else CockpitCard,
            border = BorderStroke(1.dp, if (isConnected) EmeraldEngine else CockpitOutline)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isConnected) EmeraldEngine else SlateMuted)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isConnected) "متصل" else "قطع",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isConnected) EmeraldEngine else SlateSilver
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiagTabBar(
    activeTab: DiagTab,
    onSelectTab: (DiagTab) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CockpitSurface,
        border = BorderStroke(1.dp, CockpitOutline)
    ) {
        PrimaryTabRow(
            selectedTabIndex = activeTab.ordinal,
            containerColor = CockpitSurface,
            contentColor = ElectricCyan,
            divider = {}
        ) {
            DiagTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val icon = when (tab) {
                    DiagTab.LIVE_PARAMS -> Icons.Filled.Speed
                    DiagTab.FAULT_CODES -> Icons.Filled.Build
                    DiagTab.TERMINAL -> Icons.Filled.Terminal
                }
                Tab(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("diag_tab_${tab.name.lowercase()}"),
                    selectedContentColor = ElectricCyan,
                    unselectedContentColor = SlateSilver,
                    icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    text = {
                        Text(
                            text = tab.labelFa,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun LiveParamsControls(
    isConnected: Boolean,
    isPolling: Boolean,
    onTogglePolling: () -> Unit,
    onPollOnce: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onTogglePolling,
            enabled = isConnected,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("diag_toggle_live_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isPolling) AmberFlasher else EmeraldEngine,
                contentColor = CockpitObsidian,
                disabledContainerColor = CockpitCard,
                disabledContentColor = SlateMuted
            )
        ) {
            Icon(
                imageVector = if (isPolling) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isPolling) "توقف خوانش زنده" else "شروع خوانش زنده",
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        OutlinedButton(
            onClick = onPollOnce,
            enabled = isConnected,
            modifier = Modifier
                .height(48.dp)
                .testTag("diag_poll_once_button"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, if (isConnected) ElectricCyan else CockpitOutline)
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "خوانش لحظه‌ای",
                tint = if (isConnected) ElectricCyan else SlateMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "خوانش لحظه‌ای",
                color = if (isConnected) ElectricCyan else SlateMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FaultCodesControls(
    state: DiagUiState,
    isConnected: Boolean,
    onScan: () -> Unit,
    onRequestClear: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.milStatus?.let { mil ->
            val color = if (mil.checkEngineOn) CrimsonLock else EmeraldEngine
            val bg = if (mil.checkEngineOn) CrimsonContainer.copy(alpha = 0.55f) else EmeraldContainer.copy(alpha = 0.5f)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = bg,
                border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (mil.checkEngineOn) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (mil.checkEngineOn) "چراغ چک موتور (MIL) روشن است" else "چراغ چک موتور (MIL) خاموش است",
                            style = MaterialTheme.typography.titleSmall,
                            color = color
                        )
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "DTC: ${mil.dtcCount}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = IceWhite
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onScan,
                enabled = isConnected && !state.isScanningDtc,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("diag_scan_dtc_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = CockpitObsidian,
                    disabledContainerColor = CockpitCard,
                    disabledContentColor = SlateMuted
                )
            ) {
                if (state.isScanningDtc) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ElectricCyan
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("اسکن خطاها", fontWeight = FontWeight.Bold, maxLines = 1)
            }

            OutlinedButton(
                onClick = onRequestClear,
                enabled = isConnected && !state.isScanningDtc,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("diag_clear_dtc_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (isConnected) CrimsonLock.copy(alpha = 0.8f) else CockpitOutline)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "پاک کردن خطاها",
                    tint = if (isConnected) CrimsonLock else SlateMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "پاک کردن (04)",
                    color = if (isConnected) CrimsonLock else SlateMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TerminalControls(
    command: String,
    isConnected: Boolean,
    logCount: Int,
    onCommandChange: (String) -> Unit,
    onSend: (String) -> Unit,
    onQuickCommand: (String) -> Unit,
    onCopyLogs: () -> Unit,
    onClearLogs: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QUICK_COMMANDS.forEach { cmd ->
                AssistChip(
                    onClick = { onQuickCommand(cmd) },
                    enabled = isConnected,
                    label = {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = cmd,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp
                            )
                        }
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = CockpitCard,
                        labelColor = ElectricCyan,
                        disabledContainerColor = CockpitSurface,
                        disabledLabelColor = SlateMuted
                    ),
                    border = BorderStroke(1.dp, CockpitOutline),
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = command,
                    onValueChange = onCommandChange,
                    placeholder = { Text("e.g. 010C or ATDP", fontFamily = JetBrainsMonoFontFamily) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = CockpitOutline,
                        focusedTextColor = IceWhite,
                        unfocusedTextColor = IceWhite
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("diag_terminal_input")
                )
            }

            IconButton(
                onClick = { onSend(command) },
                enabled = isConnected && command.isNotBlank(),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isConnected && command.isNotBlank()) ElectricCyanContainer else CockpitCard)
                    .border(1.dp, if (isConnected && command.isNotBlank()) ElectricCyan else CockpitOutline, RoundedCornerShape(14.dp))
                    .testTag("diag_terminal_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "ارسال دستور",
                    tint = if (isConnected && command.isNotBlank()) ElectricCyan else SlateMuted
                )
            }
        }

        if (logCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyLogs,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("diag_terminal_copy_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "کپی لاگ ترمینال",
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "کپی لاگ ترمینال ($logCount)",
                        color = ElectricCyan,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onClearLogs,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("diag_terminal_clear_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CockpitOutline)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "پاک کردن لاگ ترمینال",
                        tint = SlateSilver,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "پاک کردن",
                        color = SlateSilver,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyConnectionBanner(
    title: String,
    body: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CockpitCard.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, CockpitOutline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Speed,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = IceWhite,
                textAlign = TextAlign.Center
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = SlateSilver,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun EcuHintBanner(hint: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = AmberContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, AmberFlasher.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = AmberFlasher,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = IceWhite
            )
        }
    }
}
