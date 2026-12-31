package com.example.viewmodel

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GpsSmsParser
import com.example.data.KeylessPreferencesRepository
import com.example.data.SmsCommandSender
import com.example.data.SmsSendResult
import com.example.data.VehicleSmsReader
import com.example.model.CarActionType
import com.example.model.CarVisualState
import com.example.model.GpsTrackPoint
import com.example.model.KeylessSettings
import com.example.model.SmsDispatchStatus
import com.example.model.SmsLogEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

sealed interface KeylessUiEvent {
    data class ShowMessage(val text: String, val isError: Boolean = false) : KeylessUiEvent
    data class RequestSmsPermission(val pendingAction: CarActionType?) : KeylessUiEvent
    data object RequestSmsReadPermissions : KeylessUiEvent
}

class KeylessViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = KeylessPreferencesRepository(application)
    private val smsSender = SmsCommandSender(application)

    private val _settings = MutableStateFlow(KeylessSettings())
    val settings: StateFlow<KeylessSettings> = _settings.asStateFlow()

    private val _isSettingsLoaded = MutableStateFlow(false)
    val isSettingsLoaded: StateFlow<Boolean> = _isSettingsLoaded.asStateFlow()

    private val _isAppUnlocked = MutableStateFlow(false)
    val isAppUnlocked: StateFlow<Boolean> = _isAppUnlocked.asStateFlow()

    val trackPoints: StateFlow<List<GpsTrackPoint>> = repository.trackHistoryFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    private val _selectedTrackPointId = MutableStateFlow<Long?>(null)
    val selectedTrackPointId: StateFlow<Long?> = _selectedTrackPointId.asStateFlow()

    private val _filterTrackerByCarPhone = MutableStateFlow(true)
    val filterTrackerByCarPhone: StateFlow<Boolean> = _filterTrackerByCarPhone.asStateFlow()

    private val _isSyncingSms = MutableStateFlow(false)
    val isSyncingSms: StateFlow<Boolean> = _isSyncingSms.asStateFlow()

    private val _carState = MutableStateFlow(CarVisualState())
    val carState: StateFlow<CarVisualState> = _carState.asStateFlow()

    private val _smsLogs = MutableStateFlow<List<SmsLogEntry>>(emptyList())
    val smsLogs: StateFlow<List<SmsLogEntry>> = _smsLogs.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _events = MutableSharedFlow<KeylessUiEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private var flasherJob: Job? = null
    private var smsReceiverRegistered = false
    private var pendingSmsAction: CarActionType? = null

    private val liveSmsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            try {
                val incoming = VehicleSmsReader.parseIncomingBroadcast(
                    intent = intent,
                    carPhoneNumber = settings.value.carPhoneNumber,
                    filterByCarPhone = _filterTrackerByCarPhone.value
                )
                if (incoming.isNotEmpty()) {
                    viewModelScope.launch {
                        mergeAndSavePoints(incoming)
                        _events.emit(
                            KeylessUiEvent.ShowMessage("موقعیت جدید خودرو از پیامک ورودی دریافت شد")
                        )
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    init {
        viewModelScope.launch {
            var initializedGate = false
            repository.settingsFlow.collect { loaded ->
                _settings.value = loaded
                if (!initializedGate) {
                    initializedGate = true
                    _isSettingsLoaded.value = true
                    _isAppUnlocked.value = !loaded.biometricLockEnabled || !loaded.onboardingCompleted
                }
            }
        }
        viewModelScope.launch {
            trackPoints.collect { list ->
                if (_selectedTrackPointId.value == null && list.isNotEmpty()) {
                    _selectedTrackPointId.value = list.first().id
                }
            }
        }
        registerSmsReceiverIfPermitted()
    }

    override fun onCleared() {
        super.onCleared()
        if (smsReceiverRegistered) {
            try {
                getApplication<Application>().unregisterReceiver(liveSmsReceiver)
            } catch (_: Exception) {
            }
            smsReceiverRegistered = false
        }
    }

    fun onBiometricUnlocked() {
        _isAppUnlocked.value = true
    }

    fun completeOnboarding(updated: KeylessSettings) {
        viewModelScope.launch {
            repository.saveSettings(updated.copy(onboardingCompleted = true))
            _isAppUnlocked.value = true
            _events.emit(KeylessUiEvent.ShowMessage("تنظیمات اولیه با موفقیت ذخیره شد"))
        }
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            repository.setOnboardingCompleted(true)
            _isAppUnlocked.value = true
        }
    }

    fun hasDirectSmsPermission(): Boolean = smsSender.hasSendSmsPermission()

    fun hasSmsReadPermission(): Boolean =
        VehicleSmsReader.hasReadSmsPermission(getApplication())

    fun registerSmsReceiverIfPermitted() {
        val app = getApplication<Application>()
        if (smsReceiverRegistered || !VehicleSmsReader.hasReceiveSmsPermission(app)) return
        try {
            val filter = IntentFilter(Telephony.Sms.Intents.SMS_RECEIVED_ACTION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                app.registerReceiver(liveSmsReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                app.registerReceiver(liveSmsReceiver, filter)
            }
            smsReceiverRegistered = true
        } catch (_: Exception) {
        }
    }

    fun callCar() {
        val cleanPhone = settings.value.carPhoneNumber.trim()
        if (cleanPhone.isEmpty()) {
            viewModelScope.launch {
                _events.emit(
                    KeylessUiEvent.ShowMessage(
                        "شماره سیم‌کارت خودرو در تنظیمات وارد نشده است",
                        isError = true
                    )
                )
            }
            return
        }
        try {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleanPhone)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(dialIntent)
        } catch (_: Exception) {
            viewModelScope.launch {
                _events.emit(
                    KeylessUiEvent.ShowMessage(
                        "برنامه شماره‌گیر تلفن در دستگاه یافت نشد",
                        isError = true
                    )
                )
            }
        }
    }

    fun toggleAntiTheft(enable: Boolean) {
        triggerAction(if (enable) CarActionType.ANTI_THEFT_ON else CarActionType.ANTI_THEFT_OFF)
    }

    fun triggerAction(action: CarActionType, bypassPermissionPrompt: Boolean = false) {
        val currentSettings = settings.value

        if (currentSettings.carPhoneNumber.isBlank()) {
            applyVisualReaction(action)
            viewModelScope.launch {
                val payload = currentSettings.resolveSmsPayload(action)
                appendLog(
                    action = action,
                    phone = "تنظیم نشده",
                    command = payload,
                    result = SmsSendResult(
                        SmsDispatchStatus.NO_PHONE,
                        "شماره سیم‌کارت خودرو وارد نشده است"
                    )
                )
                _events.emit(
                    KeylessUiEvent.ShowMessage(
                        "شماره سیم‌کارت خودرو در تنظیمات وارد نشده است (پیش‌نمایش واکنش خودرو نمایش داده شد)",
                        isError = true
                    )
                )
            }
            return
        }

        if (currentSettings.directSmsMode && !smsSender.hasSendSmsPermission() && !bypassPermissionPrompt) {
            pendingSmsAction = action
            viewModelScope.launch {
                _events.emit(KeylessUiEvent.RequestSmsPermission(action))
            }
            return
        }

        executeCommand(action, currentSettings)
    }

    fun requestGpsLocationSms() {
        val currentSettings = settings.value
        if (currentSettings.carPhoneNumber.isBlank()) {
            viewModelScope.launch {
                _events.emit(
                    KeylessUiEvent.ShowMessage(
                        "ابتدا شماره سیم‌کارت خودرو را در تنظیمات وارد کنید",
                        isError = true
                    )
                )
            }
            return
        }

        if (currentSettings.directSmsMode && !smsSender.hasSendSmsPermission()) {
            pendingSmsAction = null
            viewModelScope.launch {
                _events.emit(KeylessUiEvent.RequestSmsPermission(pendingAction = null))
            }
            return
        }

        executeGpsRequestCommand(currentSettings)
    }

    fun onPermissionResult(granted: Boolean, fallbackAction: CarActionType? = null) {
        val pendingAction = pendingSmsAction ?: fallbackAction
        pendingSmsAction = null
        val currentSettings = settings.value
        if (pendingAction == null) {
            if (granted) {
                executeGpsRequestCommand(currentSettings)
            } else {
                val payload = currentSettings.resolveGpsRequestPayload()
                val result = smsSender.openSmsComposer(currentSettings.carPhoneNumber, payload)
                viewModelScope.launch {
                    _events.emit(
                        KeylessUiEvent.ShowMessage(
                            result.message,
                            isError = result.status == SmsDispatchStatus.FAILED
                        )
                    )
                }
            }
            return
        }

        if (granted) {
            executeCommand(pendingAction, currentSettings)
        } else {
            executeComposerFallback(pendingAction, currentSettings)
        }
    }

    fun onSmsPermissionLaunchFailed() {
        pendingSmsAction = null
        viewModelScope.launch {
            _events.emit(
                KeylessUiEvent.ShowMessage(
                    "امکان نمایش پنجره مجوز پیامک وجود ندارد. مجوز را از تنظیمات گوشی فعال کنید.",
                    isError = true
                )
            )
        }
    }

    fun onSmsReadPermissionsResult(granted: Boolean) {
        if (granted) {
            registerSmsReceiverIfPermitted()
            syncInboxCoordinates()
        } else {
            viewModelScope.launch {
                _events.emit(
                    KeylessUiEvent.ShowMessage(
                        "مجوز خواندن پیامک داده نشد؛ می‌توانید از «تحلیل پیامک متنی» استفاده کنید",
                        isError = true
                    )
                )
            }
        }
    }

    fun syncInboxCoordinates() {
        val app = getApplication<Application>()
        if (!VehicleSmsReader.hasReadSmsPermission(app)) {
            viewModelScope.launch {
                _events.emit(KeylessUiEvent.RequestSmsReadPermissions)
            }
            return
        }

        registerSmsReceiverIfPermitted()
        viewModelScope.launch {
            _isSyncingSms.value = true
            val found = withContext(Dispatchers.IO) {
                VehicleSmsReader.readInboxCoordinates(
                    context = app,
                    carPhoneNumber = settings.value.carPhoneNumber,
                    filterByCarPhone = _filterTrackerByCarPhone.value
                )
            }
            if (found.isNotEmpty()) {
                mergeAndSavePoints(found)
                _events.emit(
                    KeylessUiEvent.ShowMessage("${found.size} پیامک موقعیت خودرو خوانده و روی نقشه ثبت شد")
                )
            } else {
                _events.emit(
                    KeylessUiEvent.ShowMessage(
                        "پیامکی با مختصات جغرافیایی در صندوق دریافت یافت نشد",
                        isError = true
                    )
                )
            }
            _isSyncingSms.value = false
        }
    }

    fun parseManualSmsText(rawText: String) {
        val parsed = GpsSmsParser.parse(
            rawMessage = rawText,
            senderPhone = settings.value.carPhoneNumber.ifBlank { "تحلیل دستی" },
            sourceLabel = "تحلیل پیامک"
        )
        viewModelScope.launch {
            if (parsed != null) {
                mergeAndSavePoints(listOf(parsed))
                _events.emit(
                    KeylessUiEvent.ShowMessage("مختصات جغرافیایی استخراج و روی نقشه آفلاین نمایش داده شد")
                )
            } else {
                _events.emit(
                    KeylessUiEvent.ShowMessage(
                        "مختصات جغرافیایی معتبری در متن واردشده پیدا نشد",
                        isError = true
                    )
                )
            }
        }
    }

    fun selectTrackPoint(point: GpsTrackPoint) {
        _selectedTrackPointId.value = point.id
    }

    fun setFilterTrackerByCarPhone(filter: Boolean) {
        _filterTrackerByCarPhone.value = filter
    }

    fun clearTrackHistory() {
        viewModelScope.launch {
            repository.saveTrackHistory(emptyList())
            _selectedTrackPointId.value = null
            _events.emit(KeylessUiEvent.ShowMessage("تاریخچه موقعیت‌های ردیاب پاک شد"))
        }
    }

    fun notifyCoordinatesCopied(coordText: String) {
        viewModelScope.launch {
            _events.emit(KeylessUiEvent.ShowMessage("مختصات کپی شد: $coordText"))
        }
    }

    private suspend fun mergeAndSavePoints(incoming: List<GpsTrackPoint>) {
        val existing = trackPoints.value
        val merged = (incoming + existing)
            .distinctBy { p ->
                val latKey = (p.latitude * 100_000.0).toLong()
                val lonKey = (p.longitude * 100_000.0).toLong()
                val secKey = p.timestampMillis / 5000L
                "$latKey:$lonKey:$secKey:${abs(p.rawMessage.hashCode())}"
            }
            .sortedByDescending { it.timestampMillis }
            .take(50)
        repository.saveTrackHistory(merged)
        merged.firstOrNull()?.let { _selectedTrackPointId.value = it.id }
    }

    private fun executeGpsRequestCommand(currentSettings: KeylessSettings) {
        val payload = currentSettings.resolveGpsRequestPayload()
        viewModelScope.launch {
            _isSending.value = true
            val result = if (currentSettings.directSmsMode && smsSender.hasSendSmsPermission()) {
                smsSender.sendDirectSms(currentSettings.carPhoneNumber, payload)
            } else {
                smsSender.openSmsComposer(currentSettings.carPhoneNumber, payload)
            }
            _isSending.value = false
            _events.emit(
                KeylessUiEvent.ShowMessage(
                    text = result.message,
                    isError = result.status == SmsDispatchStatus.FAILED ||
                        result.status == SmsDispatchStatus.NO_PHONE
                )
            )
        }
    }

    private fun executeComposerFallback(action: CarActionType, currentSettings: KeylessSettings) {
        val payload = currentSettings.resolveSmsPayload(action)
        applyVisualReaction(action)
        val result = smsSender.openSmsComposer(currentSettings.carPhoneNumber, payload)
        appendLog(action, currentSettings.carPhoneNumber, payload, result)
        viewModelScope.launch {
            _events.emit(
                KeylessUiEvent.ShowMessage(
                    result.message,
                    isError = result.status == SmsDispatchStatus.FAILED
                )
            )
        }
    }

    private fun executeCommand(action: CarActionType, currentSettings: KeylessSettings) {
        val payload = currentSettings.resolveSmsPayload(action)
        applyVisualReaction(action)

        viewModelScope.launch {
            _isSending.value = true
            val result = if (currentSettings.directSmsMode && smsSender.hasSendSmsPermission()) {
                smsSender.sendDirectSms(currentSettings.carPhoneNumber, payload)
            } else {
                smsSender.openSmsComposer(currentSettings.carPhoneNumber, payload)
            }
            _isSending.value = false

            appendLog(action, currentSettings.carPhoneNumber, payload, result)
            _events.emit(
                KeylessUiEvent.ShowMessage(
                    text = result.message,
                    isError = result.status == SmsDispatchStatus.FAILED ||
                        result.status == SmsDispatchStatus.NO_PHONE
                )
            )
        }
    }

    private fun applyVisualReaction(action: CarActionType) {
        when (action) {
            CarActionType.UNLOCK -> {
                _carState.update {
                    it.copy(
                        doorsLocked = false,
                        doorsOpen = true,
                        lastAction = action,
                        reactionBadgeText = "قفل باز شد • درهای خودرو باز شدند"
                    )
                }
                pulseFlashers(cycles = 3)
            }
            CarActionType.LOCK -> {
                _carState.update {
                    it.copy(
                        doorsLocked = true,
                        doorsOpen = false,
                        trunkOpen = false,
                        lastAction = action,
                        reactionBadgeText = "درها بسته و قفل امنیتی فعال شد"
                    )
                }
                pulseFlashers(cycles = 2)
            }
            CarActionType.ENGINE_START -> {
                _carState.update {
                    it.copy(
                        engineRunning = true,
                        lastAction = action,
                        reactionBadgeText = "موتور خودرو از راه دور روشن شد"
                    )
                }
                pulseFlashers(cycles = 3)
            }
            CarActionType.ENGINE_STOP -> {
                _carState.update {
                    it.copy(
                        engineRunning = false,
                        lastAction = action,
                        reactionBadgeText = "موتور خودرو خاموش شد"
                    )
                }
                pulseFlashers(cycles = 2)
            }
            CarActionType.TRUNK_OPEN -> {
                val nextTrunk = !_carState.value.trunkOpen
                _carState.update {
                    it.copy(
                        trunkOpen = nextTrunk,
                        lastAction = action,
                        reactionBadgeText = if (nextTrunk) "درب صندوق عقب باز شد" else "درب صندوق عقب بسته شد"
                    )
                }
                pulseFlashers(cycles = 2)
            }
            CarActionType.ANTI_THEFT_ON -> {
                _carState.update {
                    it.copy(
                        doorsLocked = true,
                        doorsOpen = false,
                        trunkOpen = false,
                        lastAction = action,
                        reactionBadgeText = "سیستم ضد سرقت خودرو فعال شد"
                    )
                }
                pulseFlashers(cycles = 2)
                viewModelScope.launch {
                    repository.setAntiTheftEnabled(true)
                }
            }
            CarActionType.ANTI_THEFT_OFF -> {
                _carState.update {
                    it.copy(
                        lastAction = action,
                        reactionBadgeText = "سیستم ضد سرقت خودرو غیرفعال شد"
                    )
                }
                pulseFlashers(cycles = 1)
                viewModelScope.launch {
                    repository.setAntiTheftEnabled(false)
                }
            }
        }
    }

    private fun pulseFlashers(cycles: Int) {
        flasherJob?.cancel()
        flasherJob = viewModelScope.launch {
            _carState.update { it.copy(flashersBlinking = true) }
            var count = 0
            while (count < cycles) {
                _carState.update { it.copy(flasherLightOn = true) }
                delay(280L)
                _carState.update { it.copy(flasherLightOn = false) }
                delay(240L)
                count++
            }
            _carState.update { it.copy(flashersBlinking = false, flasherLightOn = false) }
        }
    }

    private fun appendLog(
        action: CarActionType,
        phone: String,
        command: String,
        result: SmsSendResult
    ) {
        val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val entry = SmsLogEntry(
            id = System.nanoTime(),
            action = action,
            phoneNumber = phone,
            commandText = command,
            timestamp = formatter.format(Date()),
            status = result.status,
            statusMessage = result.message
        )
        _smsLogs.update { list -> (listOf(entry) + list).take(20) }
    }

    fun saveSettings(updated: KeylessSettings) {
        viewModelScope.launch {
            repository.saveSettings(updated.copy(onboardingCompleted = true))
            _events.emit(KeylessUiEvent.ShowMessage("تنظیمات پیامکی و امنیتی با موفقیت ذخیره شد"))
        }
    }

    fun resetCommandDefaults() {
        viewModelScope.launch {
            repository.resetDefaults()
            _events.emit(KeylessUiEvent.ShowMessage("دستورات پیامکی به حالت پیش‌فرض بازگشت"))
        }
    }
}
