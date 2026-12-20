package com.example.model

enum class ElmConnectionType(val labelFa: String) {
    BLUETOOTH_SPP("بلوتوث (SPP)"),
    WIFI_TCP("وای‌فای (TCP)")
}

enum class ElmProtocol(val command: String, val labelFa: String, val shortFa: String) {
    AUTO("ATSP0", "خودکار (ATSP0)", "خودکار"),
    KWP_FAST("ATSP5", "SSAT / KWP سریع (ATSP5)", "SSAT سریع"),
    KWP_5BAUD("ATSP4", "KWP ۵ بود (ATSP4)", "KWP 5B"),
    ISO_9141("ATSP3", "ISO 9141-2 (ATSP3)", "ISO 9141"),
    CAN_11BIT_500("ATSP6", "CAN 11-bit 500k (ATSP6)", "CAN 500k")
}

enum class DiagTab(val labelFa: String) {
    LIVE_PARAMS("پارامترهای SSAT"),
    FAULT_CODES("عیب‌یابی (DTC)"),
    TERMINAL("ترمینال و دستورات")
}

enum class ParamHealth {
    NORMAL,
    WARNING,
    CRITICAL,
    UNKNOWN
}

enum class DtcSeverity {
    INFO,
    WARNING,
    CRITICAL
}

sealed interface ElmConnectionState {
    data object Disconnected : ElmConnectionState
    data class Connecting(val statusFa: String) : ElmConnectionState
    data class Initializing(val stepFa: String) : ElmConnectionState
    data class Connected(
        val endpointLabel: String,
        val adapterInfo: String,
        val protocolLabel: String,
        val batteryVoltage: Float? = null
    ) : ElmConnectionState
    data class Error(val messageFa: String) : ElmConnectionState
}

data class ElmDeviceItem(
    val name: String,
    val address: String
)

enum class SsatParamId(
    val labelFa: String,
    val unit: String,
    val command: String,
    val minNormal: Float,
    val maxNormal: Float,
    val maxCritical: Float?,
    val minCritical: Float?,
    val decimals: Int = 0
) {
    RPM("دور موتور", "rpm", "010C", 700f, 3500f, 6000f, null, 0),
    COOLANT_TEMP("دمای آب موتور", "°C", "0105", 75f, 98f, 105f, null, 0),
    BATTERY_VOLTAGE("ولتاژ باتری / دینام", "V", "ATRV", 12.2f, 14.6f, 15.2f, 11.4f, 1),
    MAP("فشار منیفولد (MAP)", "kPa", "010B", 24f, 55f, 105f, 10f, 0),
    TPS("زاویه دریچه گاز (TPS)", "%", "0111", 0f, 85f, 98f, null, 1),
    IGNITION_ADVANCE("آوانس جرقه", "°", "010E", 2f, 32f, 48f, -12f, 1),
    VEHICLE_SPEED("سرعت خودرو", "km/h", "010D", 0f, 120f, 170f, null, 0),
    IAT("دمای هوای ورودی (IAT)", "°C", "010F", 5f, 55f, 75f, null, 0),
    O2_SENSOR("ولتاژ سنسور اکسیژن", "V", "0114", 0.1f, 0.9f, 1.15f, null, 2),
    ENGINE_LOAD("بار موتور", "%", "0104", 10f, 75f, 95f, null, 0),
    STFT("اصلاح سوخت کوتاه‌مدت", "%", "0106", -10f, 10f, 25f, -25f, 1),
    LTFT("اصلاح سوخت بلندمدت", "%", "0107", -10f, 10f, 20f, -20f, 1),
    MAF("جرم هوای ورودی (MAF)", "g/s", "0110", 1.5f, 45f, null, null, 1),
    RUNTIME("زمان کارکرد موتور", "s", "011F", 0f, 36000f, null, null, 0)
}

data class SsatParameterReading(
    val id: SsatParamId,
    val value: Float,
    val formattedValue: String,
    val health: ParamHealth,
    val updatedAtMillis: Long
)

data class DtcCode(
    val code: String,
    val titleFa: String,
    val descriptionFa: String,
    val isPending: Boolean,
    val severity: DtcSeverity
)

data class MilStatus(
    val checkEngineOn: Boolean,
    val dtcCount: Int
)

data class DiagnosticLogEntry(
    val id: Long,
    val timestamp: String,
    val command: String,
    val response: String,
    val isError: Boolean = false
)
