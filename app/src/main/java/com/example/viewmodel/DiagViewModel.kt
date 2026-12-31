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
    val selectedHeaderProfile: ElmHeaderProfile = ElmHeaderProfile.AUTO,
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

    fun onBluetoothPermissionsResult(granted: Boolean) {
        refreshBluetoothState()
        if (!granted) {
            viewModelScope.launch {
                _events.emit(DiagEvent.Toast("مجوز بلوتوث برای اتصال به آداپتور ELM327 لازم است.", isError = true))
            }
        }
    }

    fun onBluetoothPermissionLaunchFailed() {
        refreshBluetoothState()
        viewModelScope.launch {
            _events.emit(
                DiagEvent.Toast(
                    "امکان نمایش پنجره مجوز بلوتوث وجود ندارد. مجوز دستگاه‌های نزدیک را از تنظیمات گوشی فعال کنید.",
                    isError = true
                )
            )
        }
    }

    fun requestBluetoothPermissions() {
        viewModelScope.launch {
            _events.emit(DiagEvent.RequestBluetoothPermissions)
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
                client.sendCommand("ATSH ${profile.headerHex}", timeoutMs = 1500L)
                profile.targetAddressHex?.let { addr ->
                    client.sendCommand("ATIIA $addr", timeoutMs = 1500L)
                }
                if (profile.wakeupMsgHex != null) {
                    client.sendCommand("ATWM ${profile.wakeupMsgHex}", timeoutMs = 1500L)
                } else {
                    client.sendCommand("ATWM 00", timeoutMs = 1000L)
                }
                appendLog("HEADER", "تنظیم هدر ECU روی ${profile.labelFa}", isError = false)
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
                    _events.emit(DiagEvent.Toast("ECU شناسایی شد (${info.headerLabel})."))
                    pollOnce()
                } else {
                    _events.emit(DiagEvent.Toast("ECU پاسخ نداد؛ جزئیات را در ترمینال بررسی کنید.", isError = true))
                }
            }.onFailure { err ->
                _events.emit(DiagEvent.Toast(err.localizedMessage ?: "خطا در تشخیص خودکار ECU", isError = true))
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
                _events.emit(DiagEvent.Toast("اتصال به ECU (${info.protocolLabel}) برقرار شد."))
                pollOnce()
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
        _uiState.update {
            it.copy(
                connectionState = ElmConnectionState.Connected(
                    endpointLabel = endpoint,
                    adapterInfo = info.adapterInfo,
                    protocolLabel = info.protocolLabel,
                    headerLabel = info.headerLabel,
                    batteryVoltage = info.batteryVoltage,
                    ecuResponding = info.ecuResponding,
                    supportedPidCount = info.supportedPids.size
                ),
                supportedPids = info.supportedPids,
                ecuDiagnosticHint = info.diagnosticHintFa
            )
        }
        appendLog(
            "INIT",
            "${info.adapterInfo} | ${info.protocolLabel} | HDR:${info.headerLabel} | ECU:${if (info.ecuResponding) "OK" else "NO_RESP"}",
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
                supportedPids = emptySet()
            )
        }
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
                stopLivePolling()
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

            // 1) Try standard OBD-II MIL (0101), Active DTCs (03), Pending DTCs (07)
            val milResp = client.sendCommand("0101", timeoutMs = 3000L)
            val milRaw = milResp.getOrNull().orEmpty()
            val mil = if (milRaw.isNotBlank()) ObdProtocolParser.parseMilStatus(milRaw) else null
            appendLog("0101", ObdProtocolParser.describeNegativeResponse(milRaw) ?: milRaw.ifBlank { "NO DATA" }, isError = mil == null)

            val activeResp = client.sendCommand("03", timeoutMs = 4500L)
            val activeRaw = activeResp.getOrNull().orEmpty()
            val activeObdOk = activeResp.isSuccess && !ObdProtocolParser.isErrorResponse(activeRaw)
            appendLog("03", ObdProtocolParser.describeNegativeResponse(activeRaw) ?: activeRaw.ifBlank { "NO DATA" }, isError = !activeObdOk)
            var activeList = if (activeObdOk) ObdProtocolParser.parseDtcResponse(activeRaw, isPending = false) else emptyList()

            val pendingResp = client.sendCommand("07", timeoutMs = 4000L)
            val pendingRaw = pendingResp.getOrNull().orEmpty()
            val pendingObdOk = pendingResp.isSuccess && !ObdProtocolParser.isErrorResponse(pendingRaw)
            appendLog("07", ObdProtocolParser.describeNegativeResponse(pendingRaw) ?: pendingRaw.ifBlank { "NO DATA" }, isError = !pendingObdOk)
            var pendingList = if (pendingObdOk) ObdProtocolParser.parseDtcResponse(pendingRaw, isPending = true) else emptyList()

            var methodLabel = if (activeObdOk || pendingObdOk) "OBD-II (03/07)" else null

            // 2) KWP2000 SSAT / Sagem / Siemens fallback: 1800FF00 (response 58) & 17FF00 (response 57)
            if (!activeObdOk) {
                if (activeRaw.contains("7F", ignoreCase = true)) {
                    val sessResp = client.sendCommand("1081", timeoutMs = 2500L).getOrNull().orEmpty()
                    appendLog("1081", ObdProtocolParser.describeNegativeResponse(sessResp) ?: sessResp.ifBlank { "NO DATA" }, isError = ObdProtocolParser.isErrorResponse(sessResp))
                }

                val kwp18Resp = client.sendCommand("1800FF00", timeoutMs = 4500L)
                val kwp18Raw = kwp18Resp.getOrNull().orEmpty()
                val kwp18Ok = kwp18Resp.isSuccess && !ObdProtocolParser.isErrorResponse(kwp18Raw) && kwp18Raw.uppercase(Locale.US).contains("58")
                appendLog("1800FF00", ObdProtocolParser.describeNegativeResponse(kwp18Raw) ?: kwp18Raw.ifBlank { "NO DATA" }, isError = !kwp18Ok)

                if (kwp18Ok) {
                    val kwpDtcs = ObdProtocolParser.parseKwpDtcResponse(kwp18Raw)
                    activeList = kwpDtcs.filter { !it.isPending }
                    pendingList = kwpDtcs.filter { it.isPending }
                    methodLabel = "KWP2000 (1800FF00)"
                } else {
                    val kwp17Resp = client.sendCommand("17FF00", timeoutMs = 4500L)
                    val kwp17Raw = kwp17Resp.getOrNull().orEmpty()
                    val kwp17Ok = kwp17Resp.isSuccess && !ObdProtocolParser.isErrorResponse(kwp17Raw) && kwp17Raw.uppercase(Locale.US).contains("57")
                    appendLog("17FF00", ObdProtocolParser.describeNegativeResponse(kwp17Raw) ?: kwp17Raw.ifBlank { "NO DATA" }, isError = !kwp17Ok)
                    if (kwp17Ok) {
                        activeList = ObdProtocolParser.parseKwpDtcResponse(kwp17Raw)
                        methodLabel = "KWP2000 (17FF00)"
                    }
                }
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
                        "ECU به دستورات خواندن خطا (03 / 07 / 1800FF00 / 17FF00) پاسخی نداد. دکمه «تشخیص خودکار ECU» را بزنید یا هدر 81 10 F1 / 81 11 F1 را امتحان کنید."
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

            val obdResp = client.sendCommand("04", timeoutMs = 4500L)
            val obdRaw = obdResp.getOrNull().orEmpty()
            val obdOk = obdResp.isSuccess && ObdProtocolParser.isClearDtcSuccess(obdRaw)
            appendLog("04", ObdProtocolParser.describeNegativeResponse(obdRaw) ?: obdRaw.ifBlank { "NO DATA" }, isError = !obdOk)

            var cleared = obdOk
            var method = "04"

            if (!obdOk) {
                // KWP2000 ClearDiagnosticInformation fallback (14 FF 00 -> 54 FF 00)
                val kwpResp = client.sendCommand("14FF00", timeoutMs = 4500L)
                val kwpRaw = kwpResp.getOrNull().orEmpty()
                val kwpOk = kwpResp.isSuccess && ObdProtocolParser.isClearDtcSuccess(kwpRaw)
                appendLog("14FF00", ObdProtocolParser.describeNegativeResponse(kwpRaw) ?: kwpRaw.ifBlank { "NO DATA" }, isError = !kwpOk)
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
                        "پاک کردن خطاها ناموفق بود (04 و 14FF00 پاسخی ندادند). سوئیچ باز و موتور خاموش باشد.",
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
            val res = client.sendCommand(cmd, timeoutMs = 4000L)
            res.onSuccess { response ->
                val isErr = ObdProtocolParser.isErrorResponse(response)
                val display = ObdProtocolParser.describeNegativeResponse(response) ?: response.ifBlank { "(پاسخ خالی)" }
                appendLog(cmd, display, isError = isErr)
            }.onFailure { err ->
                appendLog(cmd, err.localizedMessage ?: "خطای ارسال", isError = true)
            }
        }
    }

    fun clearTerminalLogs() {
        _uiState.update { it.copy(terminalLogs = emptyList()) }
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
            state.copy(terminalLogs = (listOf(entry) + state.terminalLogs).take(120))
        }
    }

    override fun onCleared() {
        stopLivePolling()
        client.disconnect()
        super.onCleared()
    }
}
