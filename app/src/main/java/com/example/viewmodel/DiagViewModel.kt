package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Elm327Client
import com.example.data.ObdProtocolParser
import com.example.model.DiagTab
import com.example.model.DiagnosticLogEntry
import com.example.model.DtcCode
import com.example.model.ElmConnectionState
import com.example.model.ElmConnectionType
import com.example.model.ElmDeviceItem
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
                    it.copy(connectionState = ElmConnectionState.Connecting("در حال اتصال به آداپتور بلوتوث..."))
                }
                val result = client.connectBluetooth(
                    context = ctx,
                    macAddress = address,
                    protocol = state.selectedProtocol
                ) { step ->
                    _uiState.update { it.copy(connectionState = ElmConnectionState.Initializing(step)) }
                }
                handleConnectResult(address, result)
            }
        } else {
            val port = state.wifiPort.toIntOrNull() ?: 35000
            val endpoint = "${state.wifiHost.trim()}:$port"
            viewModelScope.launch {
                _uiState.update {
                    it.copy(connectionState = ElmConnectionState.Connecting("در حال اتصال به $endpoint..."))
                }
                val result = client.connectWifi(
                    host = state.wifiHost,
                    port = port,
                    protocol = state.selectedProtocol
                ) { step ->
                    _uiState.update { it.copy(connectionState = ElmConnectionState.Initializing(step)) }
                }
                handleConnectResult(endpoint, result)
            }
        }
    }

    private suspend fun handleConnectResult(
        endpoint: String,
        result: Result<com.example.data.ElmInitInfo>
    ) {
        result.onSuccess { info ->
            _uiState.update {
                it.copy(
                    connectionState = ElmConnectionState.Connected(
                        endpointLabel = endpoint,
                        adapterInfo = info.adapterInfo,
                        protocolLabel = info.protocolLabel,
                        batteryVoltage = info.batteryVoltage
                    )
                )
            }
            appendLog("INIT", "${info.adapterInfo} | ${info.protocolLabel}", isError = false)
            _events.emit(DiagEvent.Toast("اتصال به دیاگ ELM327 با موفقیت برقرار شد."))
            pollOnce()
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "خطا در اتصال به آداپتور ELM327"
            _uiState.update { it.copy(connectionState = ElmConnectionState.Error(msg)) }
            appendLog("CONNECT", msg, isError = true)
            _events.emit(DiagEvent.Toast(msg, isError = true))
        }
    }

    fun disconnect() {
        stopLivePolling()
        client.disconnect()
        _uiState.update {
            it.copy(
                connectionState = ElmConnectionState.Disconnected,
                isPollingLive = false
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
            // Fast rotating cycle prioritizes primary engine gauges every tick
            val fastParams = listOf(
                SsatParamId.RPM,
                SsatParamId.COOLANT_TEMP,
                SsatParamId.MAP,
                SsatParamId.TPS,
                SsatParamId.IGNITION_ADVANCE,
                SsatParamId.BATTERY_VOLTAGE,
                SsatParamId.VEHICLE_SPEED,
                SsatParamId.O2_SENSOR
            )
            val slowParams = listOf(
                SsatParamId.IAT,
                SsatParamId.ENGINE_LOAD,
                SsatParamId.STFT,
                SsatParamId.LTFT,
                SsatParamId.MAF,
                SsatParamId.RUNTIME
            )
            var cycle = 0
            while (isActive && client.isTransportOpen) {
                for (param in fastParams) {
                    if (!isActive || !client.isTransportOpen) break
                    querySingleParam(param)
                }
                val slow = slowParams[cycle % slowParams.size]
                if (isActive && client.isTransportOpen) {
                    querySingleParam(slow)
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
            SsatParamId.entries.forEach { param ->
                if (!client.isTransportOpen) return@forEach
                querySingleParam(param)
            }
        }
    }

    private suspend fun querySingleParam(param: SsatParamId) {
        val result = client.sendCommand(param.command, timeoutMs = 2000L)
        result.onSuccess { raw ->
            val reading = ObdProtocolParser.parseSsatParameter(param, raw)
            if (reading != null) {
                _uiState.update { state ->
                    val updatedConnected = if (param == SsatParamId.BATTERY_VOLTAGE && state.connectionState is ElmConnectionState.Connected) {
                        state.connectionState.copy(batteryVoltage = reading.value)
                    } else {
                        state.connectionState
                    }
                    state.copy(
                        connectionState = updatedConnected,
                        liveReadings = state.liveReadings + (param to reading)
                    )
                }
            }
        }.onFailure { err ->
            appendLog(param.command, err.localizedMessage ?: "خطای ارتباط", isError = true)
            stopLivePolling()
        }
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
            _uiState.update { it.copy(isScanningDtc = true) }

            val milResp = client.sendCommand("0101", timeoutMs = 2500L)
            val mil = milResp.getOrNull()?.let { ObdProtocolParser.parseMilStatus(it) }
            milResp.getOrNull()?.let { appendLog("0101", it, isError = ObdProtocolParser.isErrorResponse(it)) }

            val activeResp = client.sendCommand("03", timeoutMs = 3500L)
            val activeRaw = activeResp.getOrNull().orEmpty()
            appendLog("03", activeRaw.ifBlank { activeResp.exceptionOrNull()?.localizedMessage ?: "خطا" }, isError = activeResp.isFailure)
            val activeList = ObdProtocolParser.parseDtcResponse(activeRaw, isPending = false)

            val pendingResp = client.sendCommand("07", timeoutMs = 3500L)
            val pendingRaw = pendingResp.getOrNull().orEmpty()
            appendLog("07", pendingRaw.ifBlank { pendingResp.exceptionOrNull()?.localizedMessage ?: "خطا" }, isError = pendingResp.isFailure)
            val pendingList = ObdProtocolParser.parseDtcResponse(pendingRaw, isPending = true)

            _uiState.update {
                it.copy(
                    isScanningDtc = false,
                    hasScannedDtc = true,
                    milStatus = mil,
                    activeDtcs = activeList,
                    pendingDtcs = pendingList
                )
            }

            val total = activeList.size + pendingList.size
            val summary = if (total == 0) "هیچ کد خطایی در ECU یافت نشد." else "$total کد خطا شناسایی شد."
            _events.emit(DiagEvent.Toast(summary))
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
            val resp = client.sendCommand("04", timeoutMs = 4000L)
            val raw = resp.getOrNull().orEmpty()
            val ok = resp.isSuccess && (raw.contains("44") || !ObdProtocolParser.isErrorResponse(raw))
            appendLog("04", raw.ifBlank { resp.exceptionOrNull()?.localizedMessage ?: "خطا" }, isError = !ok)
            if (ok) {
                _uiState.update {
                    it.copy(
                        isScanningDtc = false,
                        activeDtcs = emptyList(),
                        pendingDtcs = emptyList(),
                        milStatus = MilStatus(checkEngineOn = false, dtcCount = 0)
                    )
                }
                _events.emit(DiagEvent.Toast("دستور پاک کردن خطاها ارسال شد. چراغ چک بازنشانی گردید."))
            } else {
                _uiState.update { it.copy(isScanningDtc = false) }
                _events.emit(DiagEvent.Toast("پاک کردن خطاها ناموفق بود. سوئیچ را باز و موتور را خاموش نگه دارید.", isError = true))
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
            val res = client.sendCommand(cmd, timeoutMs = 3500L)
            res.onSuccess { response ->
                val isErr = ObdProtocolParser.isErrorResponse(response)
                appendLog(cmd, response.ifBlank { "(پاسخ خالی)" }, isError = isErr)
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
            state.copy(terminalLogs = (listOf(entry) + state.terminalLogs).take(80))
        }
    }

    override fun onCleared() {
        stopLivePolling()
        client.disconnect()
        super.onCleared()
    }
}
