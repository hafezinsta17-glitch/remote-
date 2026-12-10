package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.KeylessPreferencesRepository
import com.example.data.SmsCommandSender
import com.example.data.SmsSendResult
import com.example.model.CarActionType
import com.example.model.CarVisualState
import com.example.model.KeylessSettings
import com.example.model.SmsDispatchStatus
import com.example.model.SmsLogEntry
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface KeylessUiEvent {
    data class ShowMessage(val text: String, val isError: Boolean = false) : KeylessUiEvent
    data class RequestSmsPermission(val pendingAction: CarActionType) : KeylessUiEvent
}

class KeylessViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = KeylessPreferencesRepository(application)
    private val smsSender = SmsCommandSender(application)

    val settings: StateFlow<KeylessSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = KeylessSettings()
    )

    private val _carState = MutableStateFlow(CarVisualState())
    val carState: StateFlow<CarVisualState> = _carState.asStateFlow()

    private val _smsLogs = MutableStateFlow<List<SmsLogEntry>>(emptyList())
    val smsLogs: StateFlow<List<SmsLogEntry>> = _smsLogs.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _events = MutableSharedFlow<KeylessUiEvent>()
    val events = _events.asSharedFlow()

    private var flasherJob: Job? = null

    fun hasDirectSmsPermission(): Boolean = smsSender.hasSendSmsPermission()

    fun triggerAction(action: CarActionType, bypassPermissionPrompt: Boolean = false) {
        val currentSettings = settings.value

        if (currentSettings.carPhoneNumber.isBlank()) {
            // Still demonstrate visual car feedback while prompting user to configure phone number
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
            viewModelScope.launch {
                _events.emit(KeylessUiEvent.RequestSmsPermission(action))
            }
            return
        }

        executeCommand(action, currentSettings)
    }

    fun onPermissionResult(granted: Boolean, pendingAction: CarActionType?) {
        if (pendingAction == null) return
        val currentSettings = settings.value
        if (granted) {
            executeCommand(pendingAction, currentSettings)
        } else {
            // Fallback gracefully to SMS composer app (zero-permission intent)
            executeComposerFallback(pendingAction, currentSettings)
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
                pulseFlashers(cycles = 3, continuous = false)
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
                pulseFlashers(cycles = 2, continuous = false)
            }
            CarActionType.ENGINE_START -> {
                _carState.update {
                    it.copy(
                        engineRunning = true,
                        lastAction = action,
                        reactionBadgeText = "موتور خودرو از راه دور روشن شد"
                    )
                }
                pulseFlashers(cycles = 3, continuous = false)
            }
            CarActionType.ENGINE_STOP -> {
                _carState.update {
                    it.copy(
                        engineRunning = false,
                        lastAction = action,
                        reactionBadgeText = "موتور خودرو خاموش شد"
                    )
                }
                pulseFlashers(cycles = 2, continuous = false)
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
                pulseFlashers(cycles = 2, continuous = false)
            }
            CarActionType.FLASHER -> {
                val currentlyBlinking = _carState.value.flashersBlinking
                if (currentlyBlinking) {
                    stopFlashers()
                    _carState.update {
                        it.copy(
                            lastAction = action,
                            reactionBadgeText = "فلاشر خودرو خاموش شد"
                        )
                    }
                } else {
                    _carState.update {
                        it.copy(
                            lastAction = action,
                            reactionBadgeText = "فلاشرهای خودرو در حال چشمک‌زدن هستند"
                        )
                    }
                    pulseFlashers(cycles = 8, continuous = true)
                }
            }
        }
    }

    private fun pulseFlashers(cycles: Int, continuous: Boolean) {
        flasherJob?.cancel()
        flasherJob = viewModelScope.launch {
            _carState.update { it.copy(flashersBlinking = true) }
            var count = 0
            while (continuous || count < cycles) {
                _carState.update { it.copy(flasherLightOn = true) }
                delay(280L)
                _carState.update { it.copy(flasherLightOn = false) }
                delay(240L)
                count++
                if (continuous && count >= 24) break // Auto stop safety after ~12s
            }
            _carState.update { it.copy(flashersBlinking = false, flasherLightOn = false) }
        }
    }

    private fun stopFlashers() {
        flasherJob?.cancel()
        _carState.update { it.copy(flashersBlinking = false, flasherLightOn = false) }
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

    fun selectVehicle(carId: String, carNameFa: String) {
        viewModelScope.launch {
            val latest = settings.value
            repository.saveSettings(
                latest.copy(
                    selectedCarId = carId,
                    carName = carNameFa
                )
            )
            _events.emit(KeylessUiEvent.ShowMessage("خودرو به «$carNameFa» تغییر یافت"))
        }
    }

    fun saveSettings(updated: KeylessSettings) {
        viewModelScope.launch {
            repository.saveSettings(updated)
            _events.emit(KeylessUiEvent.ShowMessage("تنظیمات پیامکی با موفقیت ذخیره شد"))
        }
    }

    fun resetCommandDefaults() {
        viewModelScope.launch {
            repository.resetDefaults()
            _events.emit(KeylessUiEvent.ShowMessage("دستورات پیامکی به حالت پیش‌فرض بازگشت"))
        }
    }
}
