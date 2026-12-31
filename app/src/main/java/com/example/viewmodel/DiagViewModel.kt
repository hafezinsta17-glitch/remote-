package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Elm327Client
import com.example.data.ElmInitInfo
import com.example.data.ObdProtocolParser
import com.example.model.DiagTab
import com.example.model.DiagnosticLogEntry
import com.example.model.DtcCode
import com.example.model.ElmConnectionState
import com.example.model.ElmConnectionType
import com.example.model.ElmDeviceItem
import com.example.model.ElmHeaderProfile
import com.example.model.ElmProtocol
import com.example.model.Kwp2101HistoryEntry
import com.example.model.Kwp2101Snapshot
import com.example.model.MilStatus
import com.example.model.SsatParamId
import com.example.model.SsatParameterReading
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DiagUiState(
    val connectionType: ElmConnectionType = ElmConnectionType.BLUETOOTH_SPP,
    val selectedProtocol: ElmProtocol = ElmProtocol.KWP_FAST,
    val selectedHeaderProfile: ElmHeaderProfile = ElmHeaderProfile.SSAT_KWP_11,
    val activeTab: DiagTab = DiagTab.LIVE_PARAMS,
    val connectionState: ElmConnectionState = ElmConnectionState.Disconnected,
    val hasBluetoothPermission: Boolean = true,
    val isBluetoothEnabled: Boolean = false,
    val pairedDevices: List<ElmDeviceItem> = emptyList(),
    val selectedDeviceAddress: String = "",
    val wifiHost: String = "192.168.0.10",
    val wifiPort: String = "35000",
    val isPollingLive: Boolean = false,
    val isScanningDtc: Boolean = false,
    val isProbingEcu: Boolean = false,
    val supportedPids: Set<Int> = emptySet(),
    val ecuId: String? = null,
    val kwp2101Active: Boolean = false,
    val kwp2101Snapshot: Kwp2101Snapshot? = null,
    val kwp2101History: List<Kwp2101HistoryEntry> = emptyList(),
    val ecuDiagnosticHint: String? = null,
    val lastDtcMethodFa: String? = null,
    val liveReadings: Map<SsatParamId, SsatParameterReading> = emptyMap(),
    val activeDtcs: List<DtcCode> = emptyList(),
    val pendingDtcs: List<DtcCode> = emptyList(),
    val hasScannedDtc: Boolean = false,
    val milStatus: MilStatus? = null,
    val terminalLogs: List<DiagnosticLogEntry> = emptyList()
)

sealed interface DiagEvent {
    data class Toast(val message: String, val isError: Boolean = false) : DiagEvent
    data object RequestBluetoothPermissions : DiagEvent
    data object OpenAppSettings : DiagEvent
}

class DiagViewModel(application: Application) : AndroidViewModel(application) {

    private val client = Elm327Client()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val _uiState = MutableStateFlow(DiagUiState())
    val uiState: StateFlow<DiagUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<DiagEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<DiagEvent> = _events.asSharedFlow()

    private var pollingJob: Job? = null
    private var logCounter = 1L

    init {
        refreshBluetoothState()
    }

    fun refreshBluetoothState() {
        try {
            val ctx = getApplication<Application>()
            val hasPerm = client.hasBluetoothPermission(ctx)
            val enabled = hasPerm && client.isBluetoothEnabled(ctx)
            val paired = if (hasPerm && enabled) client.getPairedDevices(ctx) else emptyList()
            _uiState.update { state ->
                val selected = state.selectedDeviceAddress
                    .takeIf { addr -> paired.any { it.address == addr } }
                    ?: paired.firstOrNull()?.address.orEmpty()
                state.copy(
                    hasBluetoothPermission = hasPerm,
                    isBluetoothEnabled = enabled,
                    pairedDevices = paired,
                    selectedDeviceAddress = selected
                )
            }
        } catch (_: Exception) {
            _uiState.update {
                it.copy(
                    hasBluetoothPermission = false,
                    isBluetoothEnabled = false,
                    pairedDevices = emptyList()
                )
            }
        }
    }

    fun onBluetoothPermissionsResult(granted: Boolean, suppressedBySystem: Boolean = false) {
        refreshBluetoothState()
        if (!granted) {
            viewModelScope.launch {
                val msg = if (suppressedBySystem) {
                    "مجوز دستگاه‌های نزدیک توسط سیستم مسدود شده است؛ لطفاً از تنظیمات برنامه آن را فعال کنید."
                } else {
                    "مجوز بلوتوث برای اتصال به آداپتور ELM327 لازم است."
                }
                _events.emit(DiagEvent.Toast(msg, isError = true))
            }
        }
    }

    fun onBluetoothPermissionLaunchFailed() {
        refreshBluetoothState()
        viewModelScope.launch {
            _events.emit(
                DiagEvent.Toast(
                    "امکان نمایش پنجره مجوز بلوتوث وجود ندارد. لطفاً مجوز دستگاه‌های نزدیک را از تنظیمات برنامه فعال کنید.",
                    isError = true
                )
            )
            _events.emit(DiagEvent.OpenAppSettings)
        }
    }

    fun requestBluetoothPermissions() {
        viewModelScope.launch {
            _events.emit(DiagEvent.RequestBluetoothPermissions)
        }
    }

    fun openAppSettings() {
        viewModelScope.launch {
            _events.emit(DiagEvent.OpenAppSettings)
        }
    }

    fun setConnectionType(type: ElmConnectionType) {
        _uiState.update { it.copy(connectionType = type) }
    }

    fun setProtocol(protocol: ElmProtocol) {
        _uiState.update { it.copy(selectedProtocol = protocol) }
        if (_uiState.value.connectionState is ElmConnectionState.Connected) {
            sendManualCommand(protocol.command)
        }
    }

    fun setHeaderProfile(profile: ElmHeaderProfile) {
        _uiState.update { it.copy(selectedHeaderProfile = profile) }
        if (_uiState.value.connectionState is ElmConnectionState.Connected && profile.headerHex != null) {
            viewModelScope.launch {
                val res = client.sendCommand("ATSH${profile.headerHex}", timeoutMs = 1500L)
                res.onSuccess {
                    appendLog("HEADER", "تنظیم هدر ECU روی ${profile.labelFa}", isError = false)
                }.onFailure { err ->
                    appendLog("HEADER", err.localizedMessage ?: "خطای تنظیم هدر", isError = true)
                    handleFatalTransportError(err)
                }
            }
        }
    }

    fun setActiveTab(tab: DiagTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectBluetoothDevice(address: String) {
        _uiState.update { it.copy(selectedDeviceAddress = address) }
    }

    fun updateWifiHost(host: String) {
        _uiState.update { it.copy(wifiHost = host) }
    }

    fun updateWifiPort(port: String) {
        _uiState.update { it.copy(wifiPort = port.filter { ch -> ch.isDigit() }.take(5)) }
    }

    fun connect() {
        val state = _uiState.value
        val ctx = getApplication<Application>()

        if (state.connectionType == ElmConnectionType.BLUETOOTH_SPP) {
            if (!client.hasBluetoothPermission(ctx)) {
                requestBluetoothPermissions()
                return
            }
            refreshBluetoothState()
            val address = _uiState.value.selectedDeviceAddress
            if (address.isBlank()) {
                _uiState.update {
                    it.copy(
                        connectionState = ElmConnectionState.Error(
                            "هیچ آداپتور ELM327 جفت‌شده‌ای یافت نشد. ابتدا آداپتور را در تنظیمات بلوتوث گوشی Pair کنید."
                        )
                    )
                }
                return
            }
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        connectionState = ElmConnectionState.Connecting("در حال اتصال به آداپتور بلوتوث..."),
                        ecuDiagnosticHint = null
                    )
                }
                val result = client.connectBluetooth(
                    context = ctx,
                    macAddress = address,
                    protocol = state.selectedProtocol,
                    headerProfile = state.selectedHeaderProfile,
                    onStep = { step ->
                        _uiState.update { it.copy(connectionState = ElmConnectionState.Initializing(step)) }
                    },
                    onLog = { cmd, resp, isErr -> appendLog(cmd, resp, isErr) }
                )
                handleConnectResult(address, result)
            }
        } else {
            val port = state.wifiPort.toIntOrNull() ?: 35000
            val endpoint = "${state.wifiHost.trim()}:$port"
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        connectionState = ElmConnectionState.Connecting("در حال اتصال به $endpoint..."),
                        ecuDiagnosticHint = null
                    )
                }
                val result = client.connectWifi(
                    host = state.wifiHost,
                    port = port,
                    protocol = state.selectedProtocol,
                    headerProfile = state.selectedHeaderProfile,
                    onStep = { step ->
                        _uiState.update { it.copy(connectionState = ElmConnectionState.Initializing(step)) }
                    },
                    onLog = { cmd, resp, isErr -> appendLog(cmd, resp, isErr) }
                )
                handleConnectResult(endpoint, result)
            }
        }
    }

    fun autoProbeEcu() {
        val current = _uiState.value.connectionState as? ElmConnectionState.Connected
        if (current == null) {
            viewModelScope.launch {
                _events.emit(DiagEvent.Toast("ابتدا به آداپتور ELM327 متصل شوید.", isError = true))
            }
            return
        }
        stopLivePolling()
        viewModelScope.launch {
            _uiState.update { it.copy(isProbingEcu = true, ecuDiagnosticHint = "در حال جستجوی پروتکل و آدرس SSAT...") }
            val result = client.probeSsatSession(
                preferredProtocol = _uiState.value.selectedProtocol,
                preferredHeader = _uiState.value.selectedHeaderProfile,
                onStep = { step ->
                    _uiState.update { it.copy(ecuDiagnosticHint = step) }
                },
                onLog = { cmd, resp, isErr -> appendLog(cmd, resp, isErr) }
            )
            _uiState.update { it.copy(isProbingEcu = false) }
            result.onSuccess { info ->
                applyConnectedInfo(current.endpointLabel, info)
                if (info.ecuResponding) {
                    val label = info.ecuId ?: info.headerLabel
                    _events.emit(DiagEvent.Toast("ECU شناسایی شد ($label)."))
                    if (!info.kwp2101Active) {
                        pollOnce()
                    }
                } else {
                    _events.emit(DiagEvent.Toast("ECU پاسخ نداد؛ جزئیات را در ترمینال بررسی کنید.", isError = true))
                }
            }.onFailure { err ->
                if (!handleFatalTransportError(err)) {
                    _events.emit(DiagEvent.Toast(err.localizedMessage ?: "خطا در تشخیص خودکار ECU", isError = true))
                }
            }
        }
    }

    private suspend fun handleConnectResult(
        endpoint: String,
        result: Result<ElmInitInfo>
    ) {
        result.onSuccess { info ->
            applyConnectedInfo(endpoint, info)
            if (info.ecuResponding) {
                val label = info.ecuId ?: info.protocolLabel
                _events.emit(DiagEvent.Toast("اتصال به ECU ($label) برقرار شد."))
                if (!info.kwp2101Active) {
                    pollOnce()
                }
            } else {
                _events.emit(DiagEvent.Toast("آداپتور متصل شد اما ECU پاسخ نداد.", isError = true))
            }
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "خطا در اتصال به آداپتور ELM327"
            _uiState.update { it.copy(connectionState = ElmConnectionState.Error(msg)) }
            appendLog("CONNECT", msg, isError = true)
            _events.emit(DiagEvent.Toast(msg, isError = true))
        }
    }

    private fun applyConnectedInfo(endpoint: String, info: ElmInitInfo) {
        val now = System.currentTimeMillis()
        val initialVoltReading = info.batteryVoltage?.let { v ->
            ObdProtocolParser.parseSsatParameter(
                SsatParamId.BATTERY_VOLTAGE,
                String.format(Locale.US, "%.1fV", v),
                now
            )
        }
        val validInitialBytes = info.initialKwp2101Bytes.takeIf {
            it.isNotEmpty() && ObdProtocolParser.isValidKwp2101Frame(it, info.ecuId)
        }.orEmpty()
        val initialSnapshot = if (validInitialBytes.isNotEmpty()) {
            Kwp2101Snapshot(
                bytes = validInitialBytes,
                previousBytes = emptyList(),
                rawHex = info.initialKwp2101Raw,
                pollCount = 1,
                updatedAtMillis = now
            )
        } else {
            null
        }
        val kwpDecodedReadings = if (validInitialBytes.isNotEmpty()) {
            ObdProtocolParser.decodeKwp2101Readings(validInitialBytes, now)
        } else {
            emptyMap()
        }
        val initialHistoryEntry = if (validInitialBytes.isNotEmpty()) {
            Kwp2101HistoryEntry(
                pollCount = 1,
                timestamp = timeFormat.format(Date(now)),
                batteryVoltageAtrv = info.batteryVoltage,
                bytes = validInitialBytes
            )
        } else {
            null
        }
        _uiState.update { state ->
            val withVolt = if (initialVoltReading != null) {
                state.liveReadings + (SsatParamId.BATTERY_VOLTAGE to initialVoltReading)
            } else {
                state.liveReadings
            }
            val updatedReadings = if (kwpDecodedReadings.isNotEmpty()) {
                withVolt + kwpDecodedReadings
            } else {
                withVolt
            }
            val nextHistory = if (initialHistoryEntry != null) {
                listOf(initialHistoryEntry)
            } else if (info.kwp2101Active) {
                state.kwp2101History
            } else {
                emptyList()
            }
            state.copy(
                connectionState = ElmConnectionState.Connected(
                    endpointLabel = endpoint,
                    adapterInfo = info.adapterInfo,
                    protocolLabel = info.protocolLabel,
                    headerLabel = info.headerLabel,
                    batteryVoltage = kwpDecodedReadings[SsatParamId.BATTERY_VOLTAGE]?.value ?: info.batteryVoltage,
                    ecuResponding = info.ecuResponding,
                    supportedPidCount = info.supportedPids.size,
                    ecuId = info.ecuId,
                    kwp2101Active = info.kwp2101Active
                ),
                supportedPids = info.supportedPids,
                ecuId = info.ecuId,
                kwp2101Active = info.kwp2101Active,
                kwp2101Snapshot = initialSnapshot ?: if (info.kwp2101Active) state.kwp2101Snapshot else null,
                kwp2101History = nextHistory,
                liveReadings = updatedReadings,
                ecuDiagnosticHint = info.diagnosticHintFa
            )
        }
        val idSuffix = info.ecuId?.let { " | ID:$it" }.orEmpty()
        appendLog(
            "INIT",
            "${info.adapterInfo} | ${info.protocolLabel} | HDR:${info.headerLabel}$idSuffix | ECU:${if (info.ecuResponding) "OK" else "NO_RESP"}",
            isError = !info.ecuResponding
        )
    }

    fun disconnect() {
        stopLivePolling()
        client.disconnect()
        _uiState.update {
            it.copy(
                connectionState = ElmConnectionState.Disconnected,
                isPollingLive = false,
                isProbingEcu = false,
                ecuDiagnosticHint = null,
                supportedPids = emptySet(),
                ecuId = null,
                kwp2101Active = false,
                kwp2101Snapshot = null
            )
        }
    }

    private fun isFatalTransportError(err: Throwable): Boolean {
        if (!client.isTransportOpen) return true
        val msg = err.message.orEmpty()
        return msg.contains("Broken pipe", ignoreCase = true) ||
            msg.contains("socket closed", ignoreCase = true) ||
            msg.contains("ارتباط با دیاگ قطع شد") ||
            msg.contains("بسته است") ||
            msg.contains("اتصال به آداپتور ELM327 برقرار نیست")
    }

    private suspend fun handleFatalTransportError(err: Throwable, emitToast: Boolean = true): Boolean {
        if (!isFatalTransportError(err)) return false
        stopLivePolling()
        client.disconnect()
        val msg = "ارتباط بلوتوث با آداپتور قطع شد. دوباره متصل شوید."
        val alreadyErrored = _uiState.value.connectionState is ElmConnectionState.Error
        _uiState.update {
            it.copy(
                connectionState = ElmConnectionState.Error(msg),
                isPollingLive = false,
                isScanningDtc = false,
                isProbingEcu = false
            )
        }
        if (emitToast && !alreadyErrored) {
            _events.emit(DiagEvent.Toast(msg, isError = true))
        }
        return true
    }

    fun toggleLivePolling() {
        if (_uiState.value.isPollingLive) {
            stopLivePolling()
        } else {
            startLivePolling()
        }
    }

    private fun filterSupported(params: List<SsatParamId>): List<SsatParamId> {
        val supported = _uiState.value.supportedPids
        if (supported.isEmpty()) return params
        return params.filter { p -> p.pidByte == null || supported.contains(p.pidByte) }
    }

    fun startLivePolling() {
        if (_uiState.value.connectionState !is ElmConnectionState.Connected) {
            viewModelScope.launch {
                _events.emit(DiagEvent.Toast("ابتدا به آداپتور ELM327 متصل شوید.", isError = true))
            }
            return
        }
        pollingJob?.cancel()
        _uiState.update { it.copy(isPollingLive = true) }
        pollingJob = viewModelScope.launch {
            val fastBase = listOf(
                SsatParamId.RPM,
                SsatParamId.VEHICLE_SPEED,
                SsatParamId.COOLANT_TEMP,
                SsatParamId.MAP,
                SsatParamId.TPS,
                SsatParamId.IGNITION_ADVANCE,
                SsatParamId.BATTERY_VOLTAGE,
                SsatParamId.O2_SENSOR
            )
            val slowBase = listOf(
                SsatParamId.IAT,
                SsatParamId.ENGINE_LOAD,
                SsatParamId.STFT,
                SsatParamId.LTFT,
                SsatParamId.MAF,
                SsatParamId.RUNTIME
            )
            val fastParams = filterSupported(fastBase).ifEmpty { listOf(SsatParamId.RPM, SsatParamId.COOLANT_TEMP, SsatParamId.BATTERY_VOLTAGE) }
            val slowParams = filterSupported(slowBase)

            var cycle = 0
            if (_uiState.value.kwp2101Active) {
                while (isActive && client.isTransportOpen) {
                    pollKwp2101Once(logRaw = cycle == 0)
                    if (cycle % 5 == 0 && isActive && client.isTransportOpen) {
                        querySingleParam(SsatParamId.BATTERY_VOLTAGE, logOnFailure = false)
                    }
                    cycle++
                    delay(400)
                }
            } else {
                while (isActive && client.isTransportOpen) {
                    for (param in fastParams) {
                        if (!isActive || !client.isTransportOpen) break
                        querySingleParam(param, logOnFailure = cycle == 0)
                    }
                    if (slowParams.isNotEmpty() && isActive && client.isTransportOpen) {
                        val slow = slowParams[cycle % slowParams.size]
                        querySingleParam(slow, logOnFailure = cycle == 0)
                    }
                    cycle++
                    delay(180)
                }
            }
            _uiState.update { it.copy(isPollingLive = false) }
        }
    }

    fun stopLivePolling() {
        pollingJob?.cancel()
        pollingJob = null
        _uiState.update { it.copy(isPollingLive = false) }
    }

    fun pollOnce() {
        if (_uiState.value.connectionState !is ElmConnectionState.Connected) {
            viewModelScope.launch {
                _events.emit(DiagEvent.Toast("ابتدا به آداپتور ELM327 متصل شوید.", isError = true))
            }
            return
        }
        viewModelScope.launch {
            if (_uiState.value.kwp2101Active) {
                val ok = pollKwp2101Once(logRaw = true)
                if (!client.isTransportOpen) return@launch
                querySingleParam(SsatParamId.BATTERY_VOLTAGE, logOnFailure = false)
                if (!client.isTransportOpen) return@launch
                if (!ok) {
                    _events.emit(
                        DiagEvent.Toast(
                            "پاسخی از سرویس 2101 دریافت نشد. دکمه «تشخیص خودکار ECU» یا ترمینال را بررسی کنید.",
                            isError = true
                        )
                    )
                }
                return@launch
            }
            val params = filterSupported(SsatParamId.entries)
            var successCount = 0
            params.forEach { param ->
                if (!client.isTransportOpen) return@forEach
                if (querySingleParam(param, logOnFailure = true)) {
                    successCount++
                }
            }
            if (successCount <= 1 && _uiState.value.liveReadings.keys.none { it != SsatParamId.BATTERY_VOLTAGE }) {
                _events.emit(
                    DiagEvent.Toast(
                        "پارامتری از ECU دریافت نشد. دکمه «تشخیص خودکار ECU» یا ترمینال را امتحان کنید.",
                        isError = true
                    )
                )
            }
        }
    }

    private suspend fun pollKwp2101Once(logRaw: Boolean): Boolean {
        val result = client.sendKwpCommandWithRecovery(
            command = "2101",
            timeoutMs = 4500L,
            onSessionRecovered = { msg -> appendLog("KWP", msg, isError = false) }
        )
        return result.fold(
            onSuccess = { raw ->
                val bytes = ObdProtocolParser.parseKwp2101Payload(raw)
                if (bytes != null && bytes.isNotEmpty()) {
                    if (!ObdProtocolParser.isValidKwp2101Frame(bytes, _uiState.value.ecuId)) {
                        if (logRaw) {
                            appendLog("2101", "فریم ناقص یا شیفت‌خورده (${bytes.size}B) نادیده گرفته شد.", isError = true)
                        }
                        return@fold false
                    }
                    val now = System.currentTimeMillis()
                    val decodedReadings = ObdProtocolParser.decodeKwp2101Readings(bytes, now)
                    var count = 1
                    _uiState.update { state ->
                        val prev = state.kwp2101Snapshot
                        count = (prev?.pollCount ?: 0) + 1
                        val updatedConn = if (state.connectionState is ElmConnectionState.Connected) {
                            state.connectionState.copy(
                                ecuResponding = true,
                                kwp2101Active = true,
                                batteryVoltage = decodedReadings[SsatParamId.BATTERY_VOLTAGE]?.value
                                    ?: state.connectionState.batteryVoltage
                            )
                        } else {
                            state.connectionState
                        }
                        val historyEntry = Kwp2101HistoryEntry(
                            pollCount = count,
                            timestamp = timeFormat.format(Date(now)),
                            batteryVoltageAtrv = state.liveReadings[SsatParamId.BATTERY_VOLTAGE]?.value,
                            bytes = bytes
                        )
                        state.copy(
                            connectionState = updatedConn,
                            kwp2101Active = true,
                            liveReadings = state.liveReadings + decodedReadings,
                            kwp2101Snapshot = Kwp2101Snapshot(
                                bytes = bytes,
                                previousBytes = prev?.bytes ?: emptyList(),
                                rawHex = raw,
                                pollCount = count,
                                updatedAtMillis = now
                            ),
                            kwp2101History = (state.kwp2101History + historyEntry).takeLast(KWP_HISTORY_LIMIT)
                        )
                    }
                    if (logRaw) {
                        val summary = ObdProtocolParser.formatKwp2101Summary(bytes)
                        val preview = if (summary.isNotBlank()) summary else bytes.joinToString(" ") { String.format(Locale.US, "%02X", it) }
                        appendLog("2101 #$count", preview, isError = false)
                    }
                    true
                } else {
                    if (logRaw) {
                        val neg = ObdProtocolParser.describeNegativeResponse(raw)
                        appendLog("2101", neg ?: raw.ifBlank { "NO DATA" }, isError = true)
                    }
                    false
                }
            },
            onFailure = { err ->
                appendLog("2101", err.localizedMessage ?: "خطای ارتباط", isError = true)
                if (!handleFatalTransportError(err)) {
                    stopLivePolling()
                }
                false
            }
        )
    }

    private suspend fun querySingleParam(param: SsatParamId, logOnFailure: Boolean): Boolean {
        val result = client.sendCommand(param.command, timeoutMs = 2600L)
        return result.fold(
            onSuccess = { raw ->
                val reading = ObdProtocolParser.parseSsatParameter(param, raw)
                if (reading != null) {
                    _uiState.update { state ->
                        val updatedConnected = if (state.connectionState is ElmConnectionState.Connected) {
                            state.connectionState.copy(
                                batteryVoltage = if (param == SsatParamId.BATTERY_VOLTAGE) reading.value else state.connectionState.batteryVoltage,
                                ecuResponding = state.connectionState.ecuResponding || param != SsatParamId.BATTERY_VOLTAGE
                            )
                        } else {
                            state.connectionState
                        }
                        state.copy(
                            connectionState = updatedConnected,
                            liveReadings = state.liveReadings + (param to reading)
                        )
                    }
                    true
                } else {
                    if (logOnFailure) {
                        val neg = ObdProtocolParser.describeNegativeResponse(raw)
                        appendLog(param.command, neg ?: raw.ifBlank { "NO DATA" }, isError = true)
                    }
                    false
                }
            },
            onFailure = { err ->
                appendLog(param.command, err.localizedMessage ?: "خطای ارتباط", isError = true)
                if (!handleFatalTransportError(err)) {
                    stopLivePolling()
                }
                false
            }
        )
    }

    fun scanFaultCodes() {
        if (_uiState.value.connectionState !is ElmConnectionState.Connected) {
            viewModelScope.launch {
                _events.emit(DiagEvent.Toast("ابتدا به آداپتور ELM327 متصل شوید.", isError = true))
            }
            return
        }
        val resumePolling = _uiState.value.isPollingLive
        stopLivePolling()
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningDtc = true, lastDtcMethodFa = null) }

            var mil: MilStatus? = null
            var activeList: List<DtcCode> = emptyList()
            var pendingList: List<DtcCode> = emptyList()
            var methodLabel: String? = null

            val preferKwp = _uiState.value.kwp2101Active || client.hasActiveKwpSession

            if (preferKwp) {
                val kwp18 = scanKwpDtc18()
                if (!client.isTransportOpen) return@launch
                if (kwp18 != null) {
                    activeList = kwp18.filter { !it.isPending }
                    pendingList = kwp18.filter { it.isPending }
                    methodLabel = "KWP2000 (1800FF00)"
                } else {
                    val kwp17 = scanKwpDtc17()
                    if (!client.isTransportOpen) return@launch
                    if (kwp17 != null) {
                        activeList = kwp17
                        methodLabel = "KWP2000 (17FF00)"
                    }
                }
            }

            if (methodLabel == null) {
                // Standard OBD-II MIL (0101), Active DTCs (03), Pending DTCs (07)
                val milResp = client.sendCommand("0101", timeoutMs = 3000L)
                milResp.exceptionOrNull()?.let { if (handleFatalTransportError(it)) return@launch }
                val milRaw = milResp.getOrNull().orEmpty()
                mil = if (milRaw.isNotBlank()) ObdProtocolParser.parseMilStatus(milRaw) else null
                appendLog("0101", ObdProtocolParser.describeNegativeResponse(milRaw) ?: milRaw.ifBlank { "NO DATA" }, isError = mil == null)

                val activeResp = client.sendCommand("03", timeoutMs = 4500L)
                activeResp.exceptionOrNull()?.let { if (handleFatalTransportError(it)) return@launch }
                val activeRaw = activeResp.getOrNull().orEmpty()
                val activeObdOk = activeResp.isSuccess && !ObdProtocolParser.isErrorResponse(activeRaw)
                appendLog("03", ObdProtocolParser.describeNegativeResponse(activeRaw) ?: activeRaw.ifBlank { "NO DATA" }, isError = !activeObdOk)
                if (activeObdOk) {
                    activeList = ObdProtocolParser.parseDtcResponse(activeRaw, isPending = false)
                }

                val pendingResp = client.sendCommand("07", timeoutMs = 4000L)
                pendingResp.exceptionOrNull()?.let { if (handleFatalTransportError(it)) return@launch }
                val pendingRaw = pendingResp.getOrNull().orEmpty()
                val pendingObdOk = pendingResp.isSuccess && !ObdProtocolParser.isErrorResponse(pendingRaw)
                appendLog("07", ObdProtocolParser.describeNegativeResponse(pendingRaw) ?: pendingRaw.ifBlank { "NO DATA" }, isError = !pendingObdOk)
                if (pendingObdOk) {
                    pendingList = ObdProtocolParser.parseDtcResponse(pendingRaw, isPending = true)
                }

                if (activeObdOk || pendingObdOk) {
                    methodLabel = "OBD-II (03/07)"
                } else if (!preferKwp) {
                    val kwp18 = scanKwpDtc18()
                    if (!client.isTransportOpen) return@launch
                    if (kwp18 != null) {
                        activeList = kwp18.filter { !it.isPending }
                        pendingList = kwp18.filter { it.isPending }
                        methodLabel = "KWP2000 (1800FF00)"
                    } else {
                        val kwp17 = scanKwpDtc17()
                        if (!client.isTransportOpen) return@launch
                        if (kwp17 != null) {
                            activeList = kwp17
                            methodLabel = "KWP2000 (17FF00)"
                        }
                    }
                }
            }

            if (mil == null && methodLabel != null) {
                val totalCount = activeList.size + pendingList.size
                mil = MilStatus(checkEngineOn = activeList.isNotEmpty(), dtcCount = totalCount)
            }

            val anyEcuResponded = methodLabel != null || mil != null
            _uiState.update { state ->
                val updatedConn = if (state.connectionState is ElmConnectionState.Connected && anyEcuResponded) {
                    state.connectionState.copy(ecuResponding = true)
                } else {
                    state.connectionState
                }
                state.copy(
                    connectionState = updatedConn,
                    isScanningDtc = false,
                    hasScannedDtc = anyEcuResponded,
                    milStatus = mil,
                    activeDtcs = activeList,
                    pendingDtcs = pendingList,
                    lastDtcMethodFa = methodLabel,
                    ecuDiagnosticHint = if (!anyEcuResponded) {
                        "ECU به دستورات خواندن خطا (1800FF00 / 17FF00 / 03 / 07) پاسخی نداد. دکمه «تشخیص خودکار ECU» را بزنید یا هدر 8111F1 / 8110F1 را امتحان کنید."
                    } else {
                        state.ecuDiagnosticHint
                    }
                )
            }

            val summary = when {
                !anyEcuResponded -> "ECU به خواندن خطا پاسخ نداد. جزئیات در تب ترمینال ثبت شد."
                activeList.isEmpty() && pendingList.isEmpty() -> "هیچ کد خطایی یافت نشد ($methodLabel)."
                else -> "${activeList.size + pendingList.size} کد خطا شناسایی شد ($methodLabel)."
            }
            _events.emit(DiagEvent.Toast(summary, isError = !anyEcuResponded))
            if (resumePolling && client.isTransportOpen) {
                startLivePolling()
            }
        }
    }

    private suspend fun scanKwpDtc18(): List<DtcCode>? {
        val resp = client.sendKwpCommandWithRecovery(
            command = "1800FF00",
            timeoutMs = 4500L,
            onSessionRecovered = { msg -> appendLog("KWP", msg, isError = false) }
        )
        resp.exceptionOrNull()?.let { err ->
            appendLog("1800FF00", err.localizedMessage ?: "خطای ارتباط", isError = true)
            handleFatalTransportError(err)
            return null
        }
        val raw = resp.getOrNull().orEmpty()
        val payload = ObdProtocolParser.stripKwpFrame(raw)
        val ok = resp.isSuccess && !ObdProtocolParser.isErrorResponse(raw) && payload.startsWith("58")
        appendLog("1800FF00", ObdProtocolParser.describeNegativeResponse(raw) ?: raw.ifBlank { "NO DATA" }, isError = !ok)
        return if (ok) ObdProtocolParser.parseKwpDtcResponse(raw) else null
    }

    private suspend fun scanKwpDtc17(): List<DtcCode>? {
        val resp = client.sendKwpCommandWithRecovery(
            command = "17FF00",
            timeoutMs = 4500L,
            onSessionRecovered = { msg -> appendLog("KWP", msg, isError = false) }
        )
        resp.exceptionOrNull()?.let { err ->
            appendLog("17FF00", err.localizedMessage ?: "خطای ارتباط", isError = true)
            handleFatalTransportError(err)
            return null
        }
        val raw = resp.getOrNull().orEmpty()
        val payload = ObdProtocolParser.stripKwpFrame(raw)
        val ok = resp.isSuccess && !ObdProtocolParser.isErrorResponse(raw) && payload.startsWith("57")
        appendLog("17FF00", ObdProtocolParser.describeNegativeResponse(raw) ?: raw.ifBlank { "NO DATA" }, isError = !ok)
        return if (ok) ObdProtocolParser.parseKwpDtcResponse(raw) else null
    }

    fun clearFaultCodes() {
        if (_uiState.value.connectionState !is ElmConnectionState.Connected) {
            viewModelScope.launch {
                _events.emit(DiagEvent.Toast("ابتدا به آداپتور ELM327 متصل شوید.", isError = true))
            }
            return
        }
        stopLivePolling()
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningDtc = true) }

            val preferKwp = _uiState.value.kwp2101Active || client.hasActiveKwpSession
            var cleared = false
            var method = if (preferKwp) "14FF00" else "04"

            if (preferKwp) {
                val kwpResp = client.sendKwpCommandWithRecovery(
                    command = "14FF00",
                    timeoutMs = 4500L,
                    onSessionRecovered = { msg -> appendLog("KWP", msg, isError = false) }
                )
                kwpResp.exceptionOrNull()?.let { err ->
                    appendLog("14FF00", err.localizedMessage ?: "خطای ارتباط", isError = true)
                    if (handleFatalTransportError(err)) return@launch
                }
                val kwpRaw = kwpResp.getOrNull().orEmpty()
                val kwpOk = kwpResp.isSuccess && ObdProtocolParser.isClearDtcSuccess(kwpRaw)
                if (kwpResp.isSuccess) {
                    appendLog("14FF00", ObdProtocolParser.describeNegativeResponse(kwpRaw) ?: kwpRaw.ifBlank { "NO DATA" }, isError = !kwpOk)
                }
                if (kwpOk) {
                    cleared = true
                    method = "14FF00"
                }
            }

            if (!cleared) {
                val obdResp = client.sendCommand("04", timeoutMs = 4500L)
                obdResp.exceptionOrNull()?.let { err ->
                    appendLog("04", err.localizedMessage ?: "خطای ارتباط", isError = true)
                    if (handleFatalTransportError(err)) return@launch
                }
                val obdRaw = obdResp.getOrNull().orEmpty()
                val obdOk = obdResp.isSuccess && ObdProtocolParser.isClearDtcSuccess(obdRaw)
                if (obdResp.isSuccess) {
                    appendLog("04", ObdProtocolParser.describeNegativeResponse(obdRaw) ?: obdRaw.ifBlank { "NO DATA" }, isError = !obdOk)
                }
                if (obdOk) {
                    cleared = true
                    method = "04"
                }
            }

            if (!cleared && !preferKwp) {
                val kwpResp = client.sendKwpCommandWithRecovery(
                    command = "14FF00",
                    timeoutMs = 4500L,
                    onSessionRecovered = { msg -> appendLog("KWP", msg, isError = false) }
                )
                kwpResp.exceptionOrNull()?.let { err ->
                    appendLog("14FF00", err.localizedMessage ?: "خطای ارتباط", isError = true)
                    if (handleFatalTransportError(err)) return@launch
                }
                val kwpRaw = kwpResp.getOrNull().orEmpty()
                val kwpOk = kwpResp.isSuccess && ObdProtocolParser.isClearDtcSuccess(kwpRaw)
                if (kwpResp.isSuccess) {
                    appendLog("14FF00", ObdProtocolParser.describeNegativeResponse(kwpRaw) ?: kwpRaw.ifBlank { "NO DATA" }, isError = !kwpOk)
                }
                if (kwpOk) {
                    cleared = true
                    method = "14FF00"
                }
            }

            if (cleared) {
                _uiState.update {
                    it.copy(
                        isScanningDtc = false,
                        activeDtcs = emptyList(),
                        pendingDtcs = emptyList(),
                        milStatus = MilStatus(checkEngineOn = false, dtcCount = 0),
                        lastDtcMethodFa = "پاک‌شده با $method"
                    )
                }
                _events.emit(DiagEvent.Toast("کدهای خطا با دستور $method پاک شدند."))
            } else {
                _uiState.update { it.copy(isScanningDtc = false) }
                _events.emit(
                    DiagEvent.Toast(
                        "پاک کردن خطاها ناموفق بود (14FF00 و 04 پاسخی ندادند). سوئیچ باز و موتور خاموش باشد.",
                        isError = true
                    )
                )
            }
        }
    }

    fun sendManualCommand(rawCommand: String) {
        val cmd = rawCommand.trim().uppercase(Locale.US)
        if (cmd.isEmpty()) return
        if (_uiState.value.connectionState !is ElmConnectionState.Connected) {
            viewModelScope.launch {
                _events.emit(DiagEvent.Toast("ابتدا به آداپتور ELM327 متصل شوید.", isError = true))
            }
            return
        }
        viewModelScope.launch {
            val isKwpService = listOf("10", "14", "17", "18", "1A", "21").any { cmd.startsWith(it) }
            val res = if (isKwpService && client.hasActiveKwpSession) {
                client.sendKwpCommandWithRecovery(
                    command = cmd,
                    timeoutMs = 4500L,
                    onSessionRecovered = { msg -> appendLog("KWP", msg, isError = false) }
                )
            } else {
                client.sendCommand(cmd, timeoutMs = 4500L)
            }
            res.onSuccess { response ->
                val isErr = ObdProtocolParser.isErrorResponse(response)
                val display = ObdProtocolParser.describeNegativeResponse(response) ?: response.ifBlank { "(پاسخ خالی)" }
                appendLog(cmd, display, isError = isErr)

                if (!isErr && cmd == "1A80") {
                    ObdProtocolParser.extractKwpEcuId(response)?.let { id ->
                        appendLog("ID", "شناسه ایسیو: $id", isError = false)
                        _uiState.update { state ->
                            val conn = (state.connectionState as? ElmConnectionState.Connected)?.copy(ecuId = id)
                                ?: state.connectionState
                            state.copy(ecuId = id, connectionState = conn)
                        }
                    }
                } else if (!isErr && cmd == "2101") {
                    ObdProtocolParser.parseKwp2101Payload(response)?.let { bytes ->
                        if (!ObdProtocolParser.isValidKwp2101Frame(bytes, _uiState.value.ecuId)) {
                            appendLog("2101", "فریم ناقص یا شیفت‌خورده (${bytes.size}B) نادیده گرفته شد.", isError = true)
                            return@let
                        }
                        val now = System.currentTimeMillis()
                        val decodedReadings = ObdProtocolParser.decodeKwp2101Readings(bytes, now)
                        _uiState.update { state ->
                            val prev = state.kwp2101Snapshot
                            val conn = (state.connectionState as? ElmConnectionState.Connected)?.copy(
                                ecuResponding = true,
                                kwp2101Active = true,
                                batteryVoltage = decodedReadings[SsatParamId.BATTERY_VOLTAGE]?.value
                                    ?: state.connectionState.batteryVoltage
                            ) ?: state.connectionState
                            val nextCount = (prev?.pollCount ?: 0) + 1
                            val historyEntry = Kwp2101HistoryEntry(
                                pollCount = nextCount,
                                timestamp = timeFormat.format(Date(now)),
                                batteryVoltageAtrv = state.liveReadings[SsatParamId.BATTERY_VOLTAGE]?.value,
                                bytes = bytes
                            )
                            state.copy(
                                kwp2101Active = true,
                                connectionState = conn,
                                liveReadings = state.liveReadings + decodedReadings,
                                kwp2101Snapshot = Kwp2101Snapshot(
                                    bytes = bytes,
                                    previousBytes = prev?.bytes ?: emptyList(),
                                    rawHex = response,
                                    pollCount = nextCount,
                                    updatedAtMillis = now
                                ),
                                kwp2101History = (state.kwp2101History + historyEntry).takeLast(KWP_HISTORY_LIMIT)
                            )
                        }
                        val summary = ObdProtocolParser.formatKwp2101Summary(bytes)
                        if (summary.isNotBlank()) {
                            appendLog("2101 DECODED", summary, isError = false)
                        }
                    }
                } else if (!isErr && (cmd == "1800FF00" || cmd == "17FF00")) {
                    val codes = ObdProtocolParser.parseKwpDtcResponse(response)
                    if (codes.isNotEmpty()) {
                        appendLog("DTC", codes.joinToString(", ") { "${it.code}: ${it.titleFa}" }, isError = false)
                    }
                }
            }.onFailure { err ->
                appendLog(cmd, err.localizedMessage ?: "خطای ارسال", isError = true)
                handleFatalTransportError(err)
            }
        }
    }

    fun clearTerminalLogs() {
        _uiState.update { it.copy(terminalLogs = emptyList()) }
    }

    fun formatLogsForCopy(): String {
        val entries = _uiState.value.terminalLogs.asReversed()
        if (entries.isEmpty()) return ""
        val sb = StringBuilder()
        val conn = _uiState.value.connectionState
        sb.appendLine("=== KeyLess ELM327 / SSAT Log ===")
        when (conn) {
            is ElmConnectionState.Connected -> {
                sb.appendLine("Status: Connected (${conn.adapterInfo} | ${conn.protocolLabel} | HDR:${conn.headerLabel}${conn.ecuId?.let { " | ID:$it" }.orEmpty()})")
            }
            is ElmConnectionState.Error -> sb.appendLine("Status: Error (${conn.messageFa})")
            else -> sb.appendLine("Status: ${conn::class.simpleName}")
        }
        entries.forEach { entry ->
            sb.appendLine("${entry.timestamp} > ${entry.command}")
            sb.appendLine("${entry.timestamp} < ${entry.response}")
        }
        return sb.toString().trim()
    }

    fun formatKwpChangingBytesForCopy(): String {
        val state = _uiState.value
        val history = state.kwp2101History.ifEmpty {
            state.kwp2101Snapshot?.let { snap ->
                listOf(
                    Kwp2101HistoryEntry(
                        pollCount = snap.pollCount,
                        timestamp = timeFormat.format(Date(snap.updatedAtMillis)),
                        batteryVoltageAtrv = state.liveReadings[SsatParamId.BATTERY_VOLTAGE]?.value,
                        bytes = snap.bytes
                    )
                )
            }.orEmpty()
        }
        return ObdProtocolParser.formatKwpChangingBytesReport(
            ecuId = state.ecuId,
            history = history
        )
    }

    fun notifyKwpChangingBytesCopied() {
        viewModelScope.launch {
            _events.emit(DiagEvent.Toast("لاگ بایت‌های متغیر 2101 کپی شد."))
        }
    }

    fun notifyLogsCopied() {
        viewModelScope.launch {
            _events.emit(DiagEvent.Toast("لاگ ترمینال برای عیب‌یابی کپی شد."))
        }
    }

    companion object {
        private const val KWP_HISTORY_LIMIT = 60
    }

    private fun appendLog(command: String, response: String, isError: Boolean) {
        val entry = DiagnosticLogEntry(
            id = logCounter++,
            timestamp = timeFormat.format(Date()),
            command = command,
            response = response,
            isError = isError
        )
        _uiState.update { state ->
            state.copy(terminalLogs = (listOf(entry) + state.terminalLogs).take(250))
        }
    }

    override fun onCleared() {
        stopLivePolling()
        client.disconnect()
        super.onCleared()
    }
}
