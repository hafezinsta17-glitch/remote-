package com.example.model

enum class CarActionType(val labelFa: String, val shortFa: String) {
    UNLOCK("باز کردن درها", "باز"),
    LOCK("قفل کردن درها", "قفل"),
    ENGINE_START("روشن کردن خودرو", "استارت"),
    ENGINE_STOP("خاموش کردن خودرو", "خاموش"),
    FLASHER("فلاشر و ردیابی", "فلاشر"),
    TRUNK_OPEN("باز کردن صندوق", "صندوق")
}

enum class SmsDispatchStatus {
    SENT,
    COMPOSER_OPENED,
    NO_PHONE,
    FAILED,
    SIMULATED_PREVIEW
}

data class KeylessSettings(
    val selectedCarId: String = "ikco_peugeot_405",
    val selectedColorId: String = "silver",
    val carName: String = "پژو ۴۰۵ SLX ایرانیزه",
    val carPhoneNumber: String = "",
    val securityPin: String = "",
    val autoPrefixPin: Boolean = false,
    val directSmsMode: Boolean = true,
    val unlockCommand: String = "UNLOCK",
    val lockCommand: String = "LOCK",
    val engineStartCommand: String = "START",
    val engineStopCommand: String = "STOP",
    val flasherCommand: String = "FLASH",
    val trunkCommand: String = "TRUNK"
) {
    fun commandFor(action: CarActionType): String = when (action) {
        CarActionType.UNLOCK -> unlockCommand
        CarActionType.LOCK -> lockCommand
        CarActionType.ENGINE_START -> engineStartCommand
        CarActionType.ENGINE_STOP -> engineStopCommand
        CarActionType.FLASHER -> flasherCommand
        CarActionType.TRUNK_OPEN -> trunkCommand
    }

    fun resolveSmsPayload(action: CarActionType): String {
        val raw = commandFor(action).trim()
        val pin = securityPin.trim()
        if (pin.isEmpty()) return raw.replace("{PIN}", "")
        if (raw.contains("{PIN}")) {
            return raw.replace("{PIN}", pin)
        }
        return if (autoPrefixPin) "$pin$raw" else raw
    }
}

data class CarVisualState(
    val doorsLocked: Boolean = true,
    val doorsOpen: Boolean = false,
    val engineRunning: Boolean = false,
    val trunkOpen: Boolean = false,
    val flashersBlinking: Boolean = false,
    val flasherLightOn: Boolean = false,
    val lastAction: CarActionType? = null,
    val reactionBadgeText: String = "خودرو قفل و آماده دریافت دستور است"
)

data class SmsLogEntry(
    val id: Long,
    val action: CarActionType,
    val phoneNumber: String,
    val commandText: String,
    val timestamp: String,
    val status: SmsDispatchStatus,
    val statusMessage: String
)
