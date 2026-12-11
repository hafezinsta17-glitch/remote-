package com.example.model

enum class CarActionType(val labelFa: String, val shortFa: String) {
    UNLOCK("باز کردن درها", "باز"),
    LOCK("قفل کردن درها", "قفل"),
    ENGINE_START("روشن کردن خودرو", "استارت"),
    ENGINE_STOP("خاموش کردن خودرو", "خاموش"),
    TRUNK_OPEN("باز کردن صندوق", "صندوق"),
    ANTI_THEFT_ON("فعال‌سازی ضد سرقت", "ضد سرقت فعال"),
    ANTI_THEFT_OFF("غیرفعال‌سازی ضد سرقت", "ضد سرقت غیرفعال")
}

enum class SmsDispatchStatus {
    SENT,
    COMPOSER_OPENED,
    NO_PHONE,
    FAILED,
    SIMULATED_PREVIEW
}

data class KeylessSettings(
    val carName: String = "پژو ۴۰۵ SLX ایرانیزه",
    val carPhoneNumber: String = "",
    val securityPin: String = "",
    val autoPrefixPin: Boolean = false,
    val directSmsMode: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val antiTheftEnabled: Boolean = false,
    val portalUrl: String = "",
    val unlockCommand: String = "UNLOCK",
    val lockCommand: String = "LOCK",
    val engineStartCommand: String = "START",
    val engineStopCommand: String = "STOP",
    val trunkCommand: String = "TRUNK",
    val gpsCommand: String = "GPS",
    val antiTheftEnableCommand: String = "ARM",
    val antiTheftDisableCommand: String = "DISARM"
) {
    fun commandFor(action: CarActionType): String = when (action) {
        CarActionType.UNLOCK -> unlockCommand
        CarActionType.LOCK -> lockCommand
        CarActionType.ENGINE_START -> engineStartCommand
        CarActionType.ENGINE_STOP -> engineStopCommand
        CarActionType.TRUNK_OPEN -> trunkCommand
        CarActionType.ANTI_THEFT_ON -> antiTheftEnableCommand
        CarActionType.ANTI_THEFT_OFF -> antiTheftDisableCommand
    }

    fun resolveCustomPayload(command: String): String {
        val raw = command.trim()
        val pin = securityPin.trim()
        if (pin.isEmpty()) return raw.replace("{PIN}", "")
        if (raw.contains("{PIN}")) {
            return raw.replace("{PIN}", pin)
        }
        return if (autoPrefixPin) "$pin$raw" else raw
    }

    fun resolveSmsPayload(action: CarActionType): String =
        resolveCustomPayload(commandFor(action))

    fun resolveGpsRequestPayload(): String =
        resolveCustomPayload(gpsCommand)

    fun resolveAntiTheftPayload(enable: Boolean): String =
        resolveCustomPayload(if (enable) antiTheftEnableCommand else antiTheftDisableCommand)

    fun normalizedPortalUrl(): String {
        val trimmed = portalUrl.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return trimmed
        }
        if (lower.contains("://")) return ""
        val colonIdx = lower.indexOf(':')
        val slashIdx = lower.indexOf('/')
        if (colonIdx >= 0 && (slashIdx < 0 || colonIdx < slashIdx)) {
            val afterColon = lower.substring(colonIdx + 1)
            if (!Regex("^\\d{1,5}(/.*)?$").matches(afterColon)) {
                return ""
            }
        }
        return if (lower.startsWith("localhost") ||
            Regex("^\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?(/.*)?$").matches(lower)
        ) {
            "http://$trimmed"
        } else {
            "https://$trimmed"
        }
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

data class GpsTrackPoint(
    val id: Long,
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Float? = null,
    val batteryPercent: Int? = null,
    val accOn: Boolean? = null,
    val senderPhone: String,
    val rawMessage: String,
    val timestampMillis: Long,
    val formattedTime: String,
    val sourceLabel: String = "پیامک خودرو"
)
