package com.example.data

import com.example.model.DtcCode
import com.example.model.DtcSeverity
import com.example.model.Kwp2101HistoryEntry
import com.example.model.KwpConfidence
import com.example.model.KwpDecodedParam
import com.example.model.MilStatus
import com.example.model.ParamHealth
import com.example.model.SsatParamId
import com.example.model.SsatParameterReading
import java.util.Locale

object ObdProtocolParser {

    private val ERROR_TOKENS = listOf(
        "NO DATA",
        "UNABLE TO CONNECT",
        "CAN ERROR",
        "BUS INIT",
        "BUS ERROR",
        "FB ERROR",
        "DATA ERROR",
        "STOPPED",
        "BUFFER FULL",
        "ERROR",
        "?"
    )

    fun isErrorResponse(raw: String): Boolean {
        val cleaned = raw.uppercase(Locale.US)
            .replace(Regex("BUS\\s*INIT\\s*:\\s*\\.{0,3}\\s*OK"), " ")
            .trim()
        if (cleaned.isEmpty()) return true
        if (isNegativeResponse(cleaned)) return true
        return ERROR_TOKENS.any { token ->
            if (token == "?") cleaned == "?" || cleaned.contains(" ?") else cleaned.contains(token)
        }
    }

    fun isNegativeResponse(raw: String): Boolean {
        val hex = stripKwpFrame(raw)
        // KWP2000 / UDS negative response frame: 7F <service> <nrc>
        // Ignore pure "7F xx 78" (Response Pending) only if followed by a real positive response
        if (hex.startsWith("7F") && hex.length >= 6) {
            val nrc = hex.substring(4, 6)
            if (nrc == "78" && hex.length > 6) return false
            return true
        }
        return false
    }

    fun describeNegativeResponse(raw: String): String? {
        val hex = stripKwpFrame(raw)
        if (!hex.startsWith("7F") || hex.length < 6) return null
        val sid = hex.substring(2, 4)
        val nrc = hex.substring(4, 6)
        val reason = when (nrc) {
            "10" -> "رد عمومی از ECU"
            "11" -> "سرویس ($sid) توسط SSAT پشتیبانی نمی‌شود"
            "12" -> "زیرسرویس نامعتبر یا پشتیبانی‌نشده"
            "13" -> "طول پیام نامعتبر است"
            "21" -> "ECU مشغول است، دوباره تلاش کنید"
            "22" -> "شرایط برقرار نیست (سوئیچ باز / موتور خاموش باشد)"
            "31" -> "درخواست خارج از محدوده"
            "33" -> "دسترسی امنیتی لازم است"
            "78" -> "ECU در حال پردازش پاسخ است"
            "7E" -> "زیرسرویس در این سشن فعال نیست"
            "7F" -> "سرویس ($sid) در این سشن فعال نیست"
            "80" -> "نیاز به شروع سشن دیاگ (10 81)"
            else -> "کد خطای پاسخ منفی ECU: 0x$nrc"
        }
        return "7F $sid $nrc — $reason"
    }

    fun isPositiveStartSession(raw: String): Boolean {
        if (isErrorResponse(raw)) return false
        val payload = stripKwpFrame(raw)
        if (payload.startsWith("5081") || payload.startsWith("50")) return true
        // Fallback if K-Line wake-up produced a leading garbage byte before "82 F1 11 50 81"
        val hex = normalizeHex(raw)
        return Regex("82F1[0-9A-F]{2}5081").containsMatchIn(hex) ||
            Regex("83F1[0-9A-F]{2}5081").containsMatchIn(hex)
    }

    fun isPositiveEcuResponse(raw: String): Boolean {
        val cleaned = raw.uppercase(Locale.US).trim()
        if (cleaned.isEmpty() || isErrorResponse(cleaned)) return false
        val hex = stripKwpFrame(cleaned)
        if (hex.length < 2) return false
        val first = hex.substring(0, 2)
        // Positive OBD-II / KWP2000 response service IDs:
        // 41 (Mode 01), 43/47 (DTC), 44 (Clear), 50 (StartSession),
        // 57/58 (KWP DTC), 54 (KWP Clear), 5A (ReadEcuId), 61 (Mode 21), 7E (TesterPresent), C1 (StartComm)
        return first in setOf("41", "43", "44", "47", "50", "54", "57", "58", "5A", "61", "7E", "C1") ||
            hex.contains("4100") || hex.contains("410C") || hex.contains("4105") ||
            isPositiveStartSession(cleaned)
    }

    fun normalizeHex(raw: String): String {
        val cleaned = raw
            .replace("\r", " ")
            .replace("\n", " ")
            .replace(">", " ")
            .uppercase(Locale.US)
            .replace(Regex("SEARCHING\\.{0,3}"), " ")
            .replace(Regex("BUS\\s*INIT\\s*:\\s*\\.{0,3}\\s*OK"), " ")
            .replace(Regex("(^|\\s)[0-9A-F]:"), " ")
            .replace(Regex("\\bOK\\b"), " ")
        // Keep only pure hexadecimal tokens so words like "BUS", "INIT:", "AUTO", "ELM327"
        // never inject stray 'A'-'F' nibbles before the KWP2000 format byte.
        val rawHex = cleaned
            .split(Regex("\\s+"))
            .filter { token ->
                token.isNotEmpty() &&
                    token.length % 2 == 0 &&
                    token.all { ch -> ch in '0'..'9' || ch in 'A'..'F' }
            }
            .joinToString("")
        // Strip leading KWP2000 "7F xx 78" ResponsePending preface only if a real reply follows it
        val stripped = rawHex.replace(Regex("^(7F[0-9A-F]{2}78)+"), "")
        return if (stripped.isNotEmpty()) stripped else rawHex
    }

    /**
     * Strips KWP2000 (ISO 14230-2) physical frame header (when ATH1 is enabled) and trailing checksum:
     *  - Short header (0x81..0xBF): `<fmt> <tgt> <src> <len bytes payload> <cks>`
     *  - Long header (0x80): `<80> <tgt> <src> <len> <len bytes payload> <cks>`
     * Returns the inner diagnostic payload hex (e.g. `5081`, `58011661E1`, `6101...`, `5A80...`).
     * Falls back to [normalizeHex] when headers are off (ATH0) or frame is already unwrapped.
     */
    fun stripKwpFrame(raw: String): String {
        val hex = normalizeHex(raw)
        if (hex.length < 8) return hex
        val fmt = hex.substring(0, 2).toIntOrNull(16) ?: return hex

        // Long 4-byte header: 80 <tgt> <src> <len> <payload...> [cks]
        if (fmt == 0x80 && hex.length >= 10) {
            val payloadLenBytes = hex.substring(6, 8).toIntOrNull(16) ?: return hex
            val payloadStart = 8
            val payloadEnd = payloadStart + payloadLenBytes * 2
            if (payloadLenBytes > 0 && hex.length >= payloadEnd) {
                return hex.substring(payloadStart, payloadEnd)
            }
            // Slightly truncated frame: strip 4-byte header only if it starts with a known KWP response SID
            val rest = hex.substring(payloadStart)
            if (rest.length >= 4 && rest.substring(0, 2) in setOf("50", "54", "57", "58", "5A", "61", "7E", "7F")) {
                return rest
            }
        }

        // Short 3-byte header: 81..BF <tgt> <src> <payload...> [cks]
        if (fmt in 0x81..0xBF) {
            val payloadLenBytes = fmt and 0x3F
            val payloadStart = 6
            val payloadEnd = payloadStart + payloadLenBytes * 2
            if (payloadLenBytes > 0 && hex.length >= payloadEnd && hex.length <= payloadEnd + 4) {
                return hex.substring(payloadStart, payloadEnd)
            }
        }

        return hex
    }

    /**
     * Extracts readable ASCII ECU identification string from KWP2000 `1A 80` (`5A 80 ...`) reply,
     * e.g. `I4A11120----KH-H43M-1-12` on Iranian SSAT H43M ECUs.
     */
    fun extractKwpEcuId(raw: String): String? {
        if (isErrorResponse(raw)) return null
        val payload = stripKwpFrame(raw)
        val idx5A80 = payload.indexOf("5A80")
        val idx5A = if (idx5A80 >= 0) idx5A80 + 4 else {
            val i = payload.indexOf("5A")
            if (i >= 0) i + 4 else return null
        }
        if (idx5A >= payload.length) return null

        val sb = StringBuilder()
        var i = idx5A
        while (i + 1 < payload.length) {
            val b = payload.substring(i, i + 2).toIntOrNull(16) ?: break
            if (b in 0x20..0x7E) {
                sb.append(b.toChar())
            } else if (sb.isNotEmpty() && sb.last() != ' ') {
                sb.append(' ')
            }
            i += 2
        }
        val tokens = sb.toString()
            .split(' ')
            .map { it.trim() }
            .filter { it.length >= 4 && it.any { ch -> ch.isLetterOrDigit() } }
        return tokens.maxByOrNull { it.length }
    }

    /**
     * Parses KWP2000 `21 01` (`61 01 <data...>`) response and returns raw data bytes after `61 01`.
     */
    fun parseKwp2101Payload(raw: String): List<Int>? {
        if (isErrorResponse(raw)) return null
        val payload = stripKwpFrame(raw)
        val idx = payload.indexOf("6101")
        if (idx < 0) return null
        val dataHex = payload.substring(idx + 4)
        if (dataHex.length < 2) return null
        val bytes = ArrayList<Int>(dataHex.length / 2)
        var i = 0
        while (i + 1 < dataHex.length) {
            val b = dataHex.substring(i, i + 2).toIntOrNull(16) ?: break
            bytes.add(b)
            i += 2
        }
        return bytes.takeIf { it.isNotEmpty() }
    }

    /**
     * Decodes live parameters from Iranian SSAT H43M (`I4A11120----KH-H43M-1-12`) KWP2000 `21 01`
     * 90-byte response payload (`61 01 <d[0]..d[89]>`).
     *
     * - `d[0] / 10.0` (Battery Voltage) is **VERIFIED** directly against `ATRV` across all captures.
     * - Other channels are marked **ESTIMATED** based on physical correlation between moving (~2000–2293 rpm)
     *   and stationary idle (~860–910 rpm) captures from the vehicle until cross-checked with a factory tool.
     */
    fun decodeKwp2101Parameters(bytes: List<Int>): List<KwpDecodedParam> {
        if (bytes.isEmpty()) return emptyList()
        val list = ArrayList<KwpDecodedParam>(12)

        fun u16Le(idx: Int): Int? {
            if (idx + 1 >= bytes.size) return null
            return bytes[idx] or (bytes[idx + 1] shl 8)
        }

        // d[0] / 10 -> Battery voltage (verified against ATRV across 7/7 captures)
        val vbat = bytes[0] / 10f
        if (vbat in 4.0f..28.0f) {
            list.add(
                KwpDecodedParam(
                    key = "vbat",
                    labelFa = "ولتاژ باتری / دینام",
                    byteOffset = "d[0]",
                    value = vbat,
                    formattedValue = String.format(Locale.US, "%.1f", vbat),
                    unit = "V",
                    confidence = KwpConfidence.VERIFIED,
                    health = evaluateHealth(SsatParamId.BATTERY_VOLTAGE, vbat)
                )
            )
        }

        // d[19..20] LE16 -> Engine RPM (860–910 idle vs 1991–2293 moving)
        u16Le(19)?.takeIf { it in 0..9000 }?.let { rpm ->
            val v = rpm.toFloat()
            list.add(
                KwpDecodedParam(
                    key = "rpm",
                    labelFa = "دور موتور",
                    byteOffset = "d[19..20]",
                    value = v,
                    formattedValue = rpm.toString(),
                    unit = "rpm",
                    confidence = KwpConfidence.ESTIMATED,
                    health = evaluateHealth(SsatParamId.RPM, v)
                )
            )
        }

        // d[21..22] LE16 -> Target idle RPM (856–863 stationary vs 1050 rolling anti-stall)
        u16Le(21)?.takeIf { it in 0..4000 }?.let { tgt ->
            list.add(
                KwpDecodedParam(
                    key = "target_idle_rpm",
                    labelFa = "دور هدف آرام",
                    byteOffset = "d[21..22]",
                    value = tgt.toFloat(),
                    formattedValue = tgt.toString(),
                    unit = "rpm",
                    confidence = KwpConfidence.ESTIMATED,
                    health = ParamHealth.NORMAL
                )
            )
        }

        // d[18] -> Vehicle speed (0 stationary, 29–31 at ~2000–2293 rpm in 2nd gear)
        bytes.getOrNull(18)?.let { spd ->
            val v = spd.toFloat()
            list.add(
                KwpDecodedParam(
                    key = "speed",
                    labelFa = "سرعت خودرو",
                    byteOffset = "d[18]",
                    value = v,
                    formattedValue = spd.toString(),
                    unit = "km/h",
                    confidence = KwpConfidence.ESTIMATED,
                    health = evaluateHealth(SsatParamId.VEHICLE_SPEED, v)
                )
            )
        }

        // d[4] - 40 -> Coolant temperature (82°C -> 63–64°C after 42 min cooldown)
        bytes.getOrNull(4)?.let { raw ->
            val tempC = raw - 40
            if (tempC in -40..150) {
                val v = tempC.toFloat()
                list.add(
                    KwpDecodedParam(
                        key = "coolant",
                        labelFa = "دمای آب موتور",
                        byteOffset = "d[4]",
                        value = v,
                        formattedValue = tempC.toString(),
                        unit = "°C",
                        confidence = KwpConfidence.ESTIMATED,
                        health = evaluateHealth(SsatParamId.COOLANT_TEMP, v)
                    )
                )
            }
        }

        // d[2] - 40 -> Intake air temperature (28–33°C across captures)
        bytes.getOrNull(2)?.let { raw ->
            val iatC = raw - 40
            if (iatC in -40..120) {
                val v = iatC.toFloat()
                list.add(
                    KwpDecodedParam(
                        key = "iat",
                        labelFa = "دمای هوای ورودی",
                        byteOffset = "d[2]",
                        value = v,
                        formattedValue = iatC.toString(),
                        unit = "°C",
                        confidence = KwpConfidence.ESTIMATED,
                        health = evaluateHealth(SsatParamId.IAT, v)
                    )
                )
            }
        }

        // d[11..12] LE16 / 100 -> Air mass flow (3.30–3.41 g/s idle vs 11.05–11.64 g/s moving)
        u16Le(11)?.let { raw ->
            val maf = raw / 100f
            list.add(
                KwpDecodedParam(
                    key = "airflow",
                    labelFa = "جریان هوا (MAF)",
                    byteOffset = "d[11..12]",
                    value = maf,
                    formattedValue = String.format(Locale.US, "%.2f", maf),
                    unit = "g/s",
                    confidence = KwpConfidence.ESTIMATED,
                    health = evaluateHealth(SsatParamId.MAF, maf)
                )
            )
        }

        // d[13..14] LE16 / 1000 -> Injector pulse width candidate (3.95–4.25 ms idle vs 4.19–4.57 ms moving)
        u16Le(13)?.let { raw ->
            val ms = raw / 1000f
            list.add(
                KwpDecodedParam(
                    key = "inj_pw",
                    labelFa = "زمان پاشش سوخت",
                    byteOffset = "d[13..14]",
                    value = ms,
                    formattedValue = String.format(Locale.US, "%.2f", ms),
                    unit = "ms",
                    confidence = KwpConfidence.ESTIMATED,
                    health = ParamHealth.UNKNOWN
                )
            )
        }

        // d[62] -> Throttle / load raw index (17–18 idle vs 101–111 moving)
        bytes.getOrNull(62)?.let { raw ->
            list.add(
                KwpDecodedParam(
                    key = "load_raw",
                    labelFa = "شاخص بار / دریچه",
                    byteOffset = "d[62]",
                    value = raw.toFloat(),
                    formattedValue = raw.toString(),
                    unit = "raw",
                    confidence = KwpConfidence.ESTIMATED,
                    health = ParamHealth.UNKNOWN
                )
            )
        }

        // d[72..73] LE16 -> Reference / sensor voltage (785–811 mV steady across captures)
        u16Le(72)?.let { mv ->
            list.add(
                KwpDecodedParam(
                    key = "ref_mv",
                    labelFa = "ولتاژ سنسور / مرجع",
                    byteOffset = "d[72..73]",
                    value = mv.toFloat(),
                    formattedValue = mv.toString(),
                    unit = "mV",
                    confidence = KwpConfidence.ESTIMATED,
                    health = ParamHealth.UNKNOWN
                )
            )
        }

        // d[33..40] (4 × LE16) -> 4-cylinder balanced channel average (689–746 idle vs 830–919 moving)
        if (bytes.size > 40) {
            val c1 = u16Le(33) ?: 0
            val c2 = u16Le(35) ?: 0
            val c3 = u16Le(37) ?: 0
            val c4 = u16Le(39) ?: 0
            val avg = (c1 + c2 + c3 + c4) / 4f
            list.add(
                KwpDecodedParam(
                    key = "cyl_avg",
                    labelFa = "میانگین ۴ سیلندر",
                    byteOffset = "d[33..40]",
                    value = avg,
                    formattedValue = String.format(Locale.US, "%.0f", avg),
                    unit = "raw",
                    confidence = KwpConfidence.ESTIMATED,
                    health = ParamHealth.UNKNOWN
                )
            )
        }

        return list
    }

    /**
     * Maps the primary decoded KWP2000 `21 01` channels into [SsatParameterReading] entries
     * so cockpit arc gauges stay live when standard OBD-II `01xx` PIDs are unsupported.
     */
    fun decodeKwp2101Readings(
        bytes: List<Int>,
        timestampMillis: Long = System.currentTimeMillis()
    ): Map<SsatParamId, SsatParameterReading> {
        val result = LinkedHashMap<SsatParamId, SsatParameterReading>()
        decodeKwp2101Parameters(bytes).forEach { p ->
            val targetId = when (p.key) {
                "vbat" -> SsatParamId.BATTERY_VOLTAGE
                "rpm" -> SsatParamId.RPM
                "speed" -> SsatParamId.VEHICLE_SPEED
                "coolant" -> SsatParamId.COOLANT_TEMP
                "iat" -> SsatParamId.IAT
                "airflow" -> SsatParamId.MAF
                else -> null
            } ?: return@forEach
            result[targetId] = buildReading(targetId, p.value, timestampMillis)
        }
        return result
    }

    fun formatKwp2101Summary(bytes: List<Int>): String {
        val byKey = decodeKwp2101Parameters(bytes).associateBy { it.key }
        val parts = mutableListOf<String>()
        byKey["vbat"]?.let { parts.add("${it.formattedValue}V") }
        byKey["rpm"]?.let { parts.add("~${it.formattedValue}rpm") }
        byKey["speed"]?.let { parts.add("~${it.formattedValue}km/h") }
        byKey["coolant"]?.let { parts.add("~${it.formattedValue}°C") }
        byKey["iat"]?.let { parts.add("IAT~${it.formattedValue}°C") }
        byKey["airflow"]?.let { parts.add("MAF~${it.formattedValue}g/s") }
        return parts.joinToString(" | ")
    }

    /**
     * Returns byte indices whose value changed at least once across [history].
     */
    fun getKwpChangingIndices(history: List<Kwp2101HistoryEntry>): List<Int> {
        if (history.size < 2) return emptyList()
        val maxLen = history.maxOfOrNull { it.bytes.size } ?: return emptyList()
        val changed = ArrayList<Int>()
        for (idx in 0 until maxLen) {
            var first: Int? = null
            var varies = false
            for (entry in history) {
                val v = entry.bytes.getOrNull(idx) ?: continue
                if (first == null) {
                    first = v
                } else if (v != first) {
                    varies = true
                    break
                }
            }
            if (varies) changed.add(idx)
        }
        return changed
    }

    /**
     * Formats a compact diagnostic report of all changing raw `21 01` bytes across [history]
     * for offline parameter calibration and reverse-engineering.
     */
    fun formatKwpChangingBytesReport(
        ecuId: String?,
        history: List<Kwp2101HistoryEntry>
    ): String {
        if (history.isEmpty()) return ""
        val latest = history.last()
        val changing = getKwpChangingIndices(history)
        val sb = StringBuilder()

        sb.appendLine("=== KeyLess SSAT 2101 Changing Bytes Log ===")
        sb.append("ECU: ${ecuId?.takeIf { it.isNotBlank() } ?: "Unknown"}")
        sb.append(" | Frames: ${history.size}")
        sb.appendLine(" | Changing: ${changing.size}/${latest.bytes.size}")

        if (history.size < 2 || changing.isEmpty()) {
            sb.appendLine("Note: No byte variation detected across recorded frames yet. Keep live polling on while revving or warming up.")
        } else {
            sb.appendLine()
            sb.appendLine("[Summary: min..max | values]")
            for (idx in changing) {
                val vals = history.mapNotNull { it.bytes.getOrNull(idx) }
                val minV = vals.minOrNull() ?: continue
                val maxV = vals.maxOrNull() ?: continue
                val preview = vals.takeLast(12).joinToString(",")
                sb.appendLine(
                    String.format(
                        Locale.US,
                        "d[%02d]: %3d..%3d (0x%02X..0x%02X) | %s",
                        idx, minV, maxV, minV, maxV, preview
                    )
                )
            }

            // Include aligned LE16 summaries for consecutive changing byte pairs (useful for RPM/MAF/inj/cyl)
            val pairStarts = changing.filter { idx -> (idx + 1) in changing }
            if (pairStarts.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine("[LE16 pairs among changing bytes]")
                for (idx in pairStarts) {
                    val vals = history.mapNotNull { entry ->
                        if (idx + 1 < entry.bytes.size) entry.bytes[idx] or (entry.bytes[idx + 1] shl 8) else null
                    }
                    if (vals.isNotEmpty()) {
                        val minW = vals.minOrNull()!!
                        val maxW = vals.maxOrNull()!!
                        val preview = vals.takeLast(10).joinToString(",")
                        sb.appendLine(
                            String.format(
                                Locale.US,
                                "LE16[%02d..%02d]: %d..%d | %s",
                                idx, idx + 1, minW, maxW, preview
                            )
                        )
                    }
                }
            }

            sb.appendLine()
            sb.appendLine("[Frames - changing bytes only]")
            history.takeLast(25).forEach { entry ->
                val vStr = entry.batteryVoltageAtrv?.let { String.format(Locale.US, " ATRV=%.1fV", it) }.orEmpty()
                val body = changing.mapNotNull { idx ->
                    entry.bytes.getOrNull(idx)?.let { v -> "d[$idx]=$v" }
                }.joinToString(" ")
                sb.appendLine("#${entry.pollCount} ${entry.timestamp}$vStr: $body")
            }
        }

        sb.appendLine()
        sb.appendLine("[Latest full 2101 hex (${latest.bytes.size}B)]")
        sb.appendLine(latest.bytes.joinToString(" ") { String.format(Locale.US, "%02X", it) })
        return sb.toString().trim()
    }

    fun parseVoltage(raw: String): Float? {
        val match = Regex("(\\d{1,2}(?:\\.\\d{1,2})?)\\s*V?", RegexOption.IGNORE_CASE).find(raw)
        val value = match?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: return null
        return if (value in 4.0f..28.0f) value else null
    }

    fun parseSupportedPids(rawResponse: String, basePid: Int = 0x00): Set<Int> {
        val bytes = parsePidBytes(rawResponse, 0x01, basePid) ?: return emptySet()
        if (bytes.size < 4) return emptySet()
        val supported = LinkedHashSet<Int>()
        for (byteIndex in 0 until 4) {
            val b = bytes[byteIndex]
            for (bit in 0 until 8) {
                if ((b and (1 shl (7 - bit))) != 0) {
                    supported.add(basePid + byteIndex * 8 + bit + 1)
                }
            }
        }
        return supported
    }

    fun parsePidBytes(raw: String, modeByte: Int, pidByte: Int): List<Int>? {
        if (isErrorResponse(raw)) return null
        val hex = normalizeHex(raw)
        val responsePrefix = String.format(Locale.US, "%02X%02X", modeByte + 0x40, pidByte)
        val startIdx = hex.indexOf(responsePrefix)
        if (startIdx < 0) return null
        val payloadHex = hex.substring(startIdx + responsePrefix.length)
        if (payloadHex.length < 2) return null
        val bytes = ArrayList<Int>(payloadHex.length / 2)
        var i = 0
        while (i + 1 < payloadHex.length) {
            val b = payloadHex.substring(i, i + 2).toIntOrNull(16) ?: break
            bytes.add(b)
            i += 2
        }
        return if (bytes.isNotEmpty()) bytes else null
    }

    fun parseSsatParameter(
        param: SsatParamId,
        rawResponse: String,
        timestampMillis: Long = System.currentTimeMillis()
    ): SsatParameterReading? {
        if (param == SsatParamId.BATTERY_VOLTAGE) {
            val v = parseVoltage(rawResponse) ?: return null
            return buildReading(param, v, timestampMillis)
        }
        if (param.command.length != 4) return null
        val mode = param.command.substring(0, 2).toIntOrNull(16) ?: return null
        val pid = param.command.substring(2, 4).toIntOrNull(16) ?: return null
        val bytes = parsePidBytes(rawResponse, mode, pid) ?: return null
        val a = bytes.getOrNull(0) ?: return null
        val b = bytes.getOrNull(1) ?: 0

        val value: Float = when (param) {
            SsatParamId.RPM -> {
                if (bytes.size < 2) return null
                ((a * 256) + b) / 4f
            }
            SsatParamId.COOLANT_TEMP, SsatParamId.IAT -> (a - 40).toFloat()
            SsatParamId.MAP, SsatParamId.VEHICLE_SPEED -> a.toFloat()
            SsatParamId.TPS, SsatParamId.ENGINE_LOAD -> (a * 100f) / 255f
            SsatParamId.IGNITION_ADVANCE -> (a / 2f) - 64f
            SsatParamId.O2_SENSOR -> a / 200f
            SsatParamId.STFT, SsatParamId.LTFT -> ((a - 128) * 100f) / 128f
            SsatParamId.MAF -> {
                if (bytes.size < 2) return null
                ((a * 256) + b) / 100f
            }
            SsatParamId.RUNTIME -> {
                if (bytes.size < 2) return null
                ((a * 256) + b).toFloat()
            }
            SsatParamId.BATTERY_VOLTAGE -> return null
        }

        return buildReading(param, value, timestampMillis)
    }

    fun parseMilStatus(rawResponse: String): MilStatus? {
        val bytes = parsePidBytes(rawResponse, 0x01, 0x01) ?: return null
        val a = bytes.firstOrNull() ?: return null
        val milOn = (a and 0x80) != 0
        val count = a and 0x7F
        return MilStatus(checkEngineOn = milOn, dtcCount = count)
    }

    fun parseDtcResponse(rawResponse: String, isPending: Boolean): List<DtcCode> {
        if (isErrorResponse(rawResponse)) return emptyList()
        val expectedHeader = if (isPending) "47" else "43"
        val hex = normalizeHex(rawResponse)
        val headerIdx = hex.indexOf(expectedHeader)
        if (headerIdx < 0) return emptyList()

        val payload = hex.substring(headerIdx + 2)
        val codes = LinkedHashSet<String>()

        // Handle optional byte-count prefix on CAN ISO-15765 responses (e.g. 43 02 01 18 03 00)
        var offset = 0
        val remainingHexLen = payload.length
        if (remainingHexLen >= 6 && remainingHexLen % 4 == 2) {
            val possibleCount = payload.substring(0, 2).toIntOrNull(16) ?: 0
            if (possibleCount * 4 == remainingHexLen - 2) {
                offset = 2
            }
        }

        while (offset + 3 < payload.length) {
            val wordHex = payload.substring(offset, offset + 4)
            offset += 4
            if (wordHex == "0000") continue
            decodeDtcWord(wordHex)?.let { codes.add(it) }
        }

        return codes.map { code -> SsatDtcDictionary.describe(code, isPending) }
    }

    /**
     * Parses KWP2000 (ISO 14230) proprietary DTC responses used by Iranian SSAT / Sagem / Siemens / Valeo ECUs:
     *  - Service 0x18 (ReadDTCByStatus): `58 <count> <DTC_H> <DTC_L> <status> ...` (3 bytes per DTC)
     *  - Service 0x17 (ReadStatusOfDTC / ReadDTC): `57 <count> <DTC_H> <DTC_L> ...` (2 bytes per DTC)
     */
    fun parseKwpDtcResponse(rawResponse: String): List<DtcCode> {
        if (isErrorResponse(rawResponse)) return emptyList()
        val hex = stripKwpFrame(rawResponse)
        val codes = LinkedHashMap<String, Boolean>() // code -> isPending

        val idx58 = hex.indexOf("58")
        if (idx58 >= 0 && hex.length >= idx58 + 4) {
            val count = hex.substring(idx58 + 2, idx58 + 4).toIntOrNull(16) ?: 0
            var offset = idx58 + 4
            var parsed = 0
            while (parsed < count && offset + 5 < hex.length) {
                val wordHex = hex.substring(offset, offset + 4)
                val statusByte = hex.substring(offset + 4, offset + 6).toIntOrNull(16) ?: 0
                offset += 6
                parsed++
                if (wordHex == "0000") continue
                decodeDtcWord(wordHex)?.let { code ->
                    // KWP2000 status bit 5/6 indicates stored/confirmed vs intermittent/pending
                    val isPending = (statusByte and 0x40) == 0 && (statusByte and 0x20) != 0
                    codes[code] = isPending
                }
            }
            if (codes.isNotEmpty() || count == 0) {
                return codes.map { (code, pending) -> SsatDtcDictionary.describe(code, pending) }
            }
        }

        val idx57 = hex.indexOf("57")
        if (idx57 >= 0 && hex.length >= idx57 + 4) {
            val count = hex.substring(idx57 + 2, idx57 + 4).toIntOrNull(16) ?: 0
            var offset = idx57 + 4
            var parsed = 0
            while (parsed < count && offset + 3 < hex.length) {
                val wordHex = hex.substring(offset, offset + 4)
                offset += 4
                parsed++
                if (wordHex == "0000") continue
                decodeDtcWord(wordHex)?.let { code ->
                    codes[code] = false
                }
            }
            return codes.map { (code, pending) -> SsatDtcDictionary.describe(code, pending) }
        }

        return emptyList()
    }

    fun isClearDtcSuccess(raw: String): Boolean {
        val hex = stripKwpFrame(raw)
        if (isErrorResponse(raw)) return false
        return hex.startsWith("44") || hex.startsWith("54")
    }

    private fun decodeDtcWord(wordHex: String): String? {
        if (wordHex.length != 4) return null
        val firstByte = wordHex.substring(0, 2).toIntOrNull(16) ?: return null
        val secondByte = wordHex.substring(2, 4).toIntOrNull(16) ?: return null
        val prefixChar = when ((firstByte ushr 6) and 0x03) {
            0 -> 'P'
            1 -> 'C'
            2 -> 'B'
            else -> 'U'
        }
        val digit1 = (firstByte ushr 4) and 0x03
        val digit2 = firstByte and 0x0F
        return String.format(Locale.US, "%c%d%X%02X", prefixChar, digit1, digit2, secondByte)
    }

    fun evaluateHealth(param: SsatParamId, value: Float): ParamHealth {
        if (param.maxCritical != null && value >= param.maxCritical) return ParamHealth.CRITICAL
        if (param.minCritical != null && value <= param.minCritical) return ParamHealth.CRITICAL
        if (value in param.minNormal..param.maxNormal) return ParamHealth.NORMAL
        return ParamHealth.WARNING
    }

    private fun buildReading(
        param: SsatParamId,
        value: Float,
        timestampMillis: Long
    ): SsatParameterReading {
        val formatted = if (param.decimals == 0) {
            String.format(Locale.US, "%.0f", value)
        } else {
            String.format(Locale.US, "%.${param.decimals}f", value)
        }
        return SsatParameterReading(
            id = param,
            value = value,
            formattedValue = formatted,
            health = evaluateHealth(param, value),
            updatedAtMillis = timestampMillis
        )
    }
}

object SsatDtcDictionary {

    private data class DtcInfo(
        val titleFa: String,
        val descriptionFa: String,
        val severity: DtcSeverity = DtcSeverity.WARNING
    )

    private val table = mapOf(
        "P0105" to DtcInfo("خطای مدار سنسور مپ (MAP)", "قطع یا اختلال در سیگنال سنسور فشار منیفولد هوا.", DtcSeverity.CRITICAL),
        "P0106" to DtcInfo("خروج عملکرد سنسور مپ از محدوده", "مقدار فشار منیفولد با دور موتور و دریچه گاز همخوانی ندارد."),
        "P0107" to DtcInfo("ولتاژ پایین سنسور مپ", "اتصال کوتاه به بدنه یا خرابی سنسور مپ / سیم‌کشی.", DtcSeverity.CRITICAL),
        "P0108" to DtcInfo("ولتاژ بالای سنسور مپ", "اتصال کوتاه به برق یا قطعی منفی سنسور مپ.", DtcSeverity.CRITICAL),
        "P0110" to DtcInfo("خطای سنسور دمای هوا (IAT)", "اختلال در مدار سنسور دمای هوای ورودی منیفولد."),
        "P0112" to DtcInfo("ولتاژ پایین سنسور دمای هوا", "اتصال کوتاه به بدنه در سنسور دمای هوای ورودی."),
        "P0113" to DtcInfo("ولتاژ بالای سنسور دمای هوا", "قطعی سوکت یا سیم سنسور دمای هوای ورودی."),
        "P0115" to DtcInfo("خطای مدار سنسور دمای آب", "مغایرت یا قطعی در سیگنال سنسور دمای آب موتور (فشنگی آب).", DtcSeverity.CRITICAL),
        "P0117" to DtcInfo("ولتاژ پایین سنسور دمای آب", "اتصال کوتاه به بدنه؛ احتمال روشن ماندن دائم فن‌ها.", DtcSeverity.CRITICAL),
        "P0118" to DtcInfo("ولتاژ بالای سنسور دمای آب", "قطعی سوکت یا خرابی سنسور دمای آب موتور.", DtcSeverity.CRITICAL),
        "P0120" to DtcInfo("خطای سنسور موقعیت دریچه گاز (TPS)", "اختلال در پتانسیومتر دریچه گاز یا دسته سیم.", DtcSeverity.CRITICAL),
        "P0121" to DtcInfo("محدوده غیرعادی دریچه گاز", "تغییرات غیرمنتظره یا ناهماهنگ در سیگنال TPS."),
        "P0122" to DtcInfo("ولتاژ پایین دریچه گاز", "اتصال کوتاه به بدنه در مدار سنسور دریچه گاز."),
        "P0123" to DtcInfo("ولتاژ بالای دریچه گاز", "قطعی یا اتصال به برق مثبت در مدار سنسور TPS."),
        "P0130" to DtcInfo("خطای سنسور اکسیژن بالا", "اختلال در عملکرد سنسور اکسیژن قبل از کاتالیزور."),
        "P0131" to DtcInfo("ولتاژ پایین سنسور اکسیژن", "مخلوط سوخت بیش از حد فقیر یا خرابی سنسور اکسیژن."),
        "P0132" to DtcInfo("ولتاژ بالای سنسور اکسیژن", "مخلوط سوخت غنی یا اتصال کوتاه در سیم سیگنال."),
        "P0134" to DtcInfo("عدم پاسخ سنسور اکسیژن", "سیگنال سنسور اکسیژن ثابت مانده یا قطع است."),
        "P0135" to DtcInfo("خطای گرم‌کن سنسور اکسیژن", "سوختگی المنت گرم‌کن سنسور اکسیژن یا قطعی فیوز."),
        "P0141" to DtcInfo("خطای گرم‌کن سنسور اکسیژن پایین", "خرابی گرم‌کن سنسور اکسیژن بعد از کاتالیزور."),
        "P0170" to DtcInfo("خطای اصلاح سوخت (Fuel Trim)", "عدم تعادل نسبت هوا و سوخت در ECU SSAT."),
        "P0171" to DtcInfo("مخلوط سوخت فقیر (Lean)", "هوای اضافی، نشتی منیفولد یا ضعف فشار پمپ بنزین."),
        "P0172" to DtcInfo("مخلوط سوخت غنی (Rich)", "چکه انژکتور، خرابی سنسور مپ یا فشار سوخت بالا."),
        "P0201" to DtcInfo("خطای مدار انژکتور سیلندر ۱", "قطعی یا اتصال کوتاه در سیم‌کشی یا سوزن انژکتور ۱.", DtcSeverity.CRITICAL),
        "P0202" to DtcInfo("خطای مدار انژکتور سیلندر ۲", "قطعی یا اتصال کوتاه در سیم‌کشی یا سوزن انژکتور ۲.", DtcSeverity.CRITICAL),
        "P0203" to DtcInfo("خطای مدار انژکتور سیلندر ۳", "قطعی یا اتصال کوتاه در سیم‌کشی یا سوزن انژکتور ۳.", DtcSeverity.CRITICAL),
        "P0204" to DtcInfo("خطای مدار انژکتور سیلندر ۴", "قطعی یا اتصال کوتاه در سیم‌کشی یا سوزن انژکتور ۴.", DtcSeverity.CRITICAL),
        "P0230" to DtcInfo("خطای مدار رله پمپ بنزین", "اختلال در تغذیه رله دوبل یا پمپ سوخت.", DtcSeverity.CRITICAL),
        "P0300" to DtcInfo("عدم احتراق تصادفی سیلندرها", "شمع، وایر، کویل یا انژکتورها بررسی شوند.", DtcSeverity.CRITICAL),
        "P0301" to DtcInfo("عدم احتراق سیلندر ۱", "میس‌فایر در سیلندر ۱ تشخیص داده شد.", DtcSeverity.CRITICAL),
        "P0302" to DtcInfo("عدم احتراق سیلندر ۲", "میس‌فایر در سیلندر ۲ تشخیص داده شد.", DtcSeverity.CRITICAL),
        "P0303" to DtcInfo("عدم احتراق سیلندر ۳", "میس‌فایر در سیلندر ۳ تشخیص داده شد.", DtcSeverity.CRITICAL),
        "P0304" to DtcInfo("عدم احتراق سیلندر ۴", "میس‌فایر در سیلندر ۴ تشخیص داده شد.", DtcSeverity.CRITICAL),
        "P0325" to DtcInfo("خطای سنسور ناک (ضربه)", "قطعی یا خرابی سنسور ضربه بلوک موتور."),
        "P0335" to DtcInfo("خطای سنسور دور موتور (میل‌لنگ)", "عدم دریافت پالس از سنسور دور موتور.", DtcSeverity.CRITICAL),
        "P0340" to DtcInfo("خطای سنسور میل‌سوپاپ", "اختلال در سیگنال فاز یا تایمینگ میل‌سوپاپ."),
        "P0351" to DtcInfo("خطای مدار کویل A (سیلندر ۱ و ۴)", "اختلال در سیم‌کشی اولیه یا خود کویل دوبل.", DtcSeverity.CRITICAL),
        "P0352" to DtcInfo("خطای مدار کویل B (سیلندر ۲ و ۳)", "اختلال در سیم‌کشی اولیه یا خود کویل دوبل.", DtcSeverity.CRITICAL),
        "P0443" to DtcInfo("خطای شیر برقی کنیستر", "قطعی یا اتصال کوتاه در مدار شیر برقی کنیستر."),
        "P0444" to DtcInfo("مدار باز شیر برقی کنیستر", "سوکت شیر کنیستر جدا یا سیم‌کشی قطع است."),
        "P0480" to DtcInfo("خطای رله دور کند فن", "اختلال در کنترل رله فن رادیاتور دور کند.", DtcSeverity.CRITICAL),
        "P0481" to DtcInfo("خطای رله دور تند فن", "اختلال در کنترل رله فن رادیاتور دور تند.", DtcSeverity.CRITICAL),
        "P0500" to DtcInfo("خطای سنسور سرعت (VSS)", "سیگنال سرعت از سنسور روی گیربکس دریافت نمی‌شود."),
        "P0505" to DtcInfo("خطای استپر موتور (کنترل دور آرام)", "گیرپاژ یا قطعی در مدار استپر موتور دور آرام."),
        "P0506" to DtcInfo("دور آرام پایین‌تر از حد مجاز", "کثیفی دریچه گاز یا خرابی استپر موتور."),
        "P0507" to DtcInfo("دور آرام بالاتر از حد مجاز", "نشتی هوای منیفولد یا باز ماندن استپر موتور."),
        "P0560" to DtcInfo("خطای ولتاژ تغذیه ECU", "ولتاژ سیستم خودرو خارج از محدوده ایمن است."),
        "P0562" to DtcInfo("ولتاژ پایین سیستم برق", "ضعف باتری یا شارژ نکردن صحیح دینام.", DtcSeverity.CRITICAL),
        "P0563" to DtcInfo("ولتاژ بالای سیستم برق", "احتمال خرابی آفتامات دینام (شارژ بیش از حد).", DtcSeverity.CRITICAL),
        "P0601" to DtcInfo("خطای حافظه داخلی ECU", "خطای چک‌سام در حافظه کنترل‌یونیت SSAT.", DtcSeverity.CRITICAL),
        "P0606" to DtcInfo("خطای پردازنده ECU", "اختلال سخت‌افزاری داخلی در ایسیو.", DtcSeverity.CRITICAL),
        "P0638" to DtcInfo("خطای دریچه گاز برقی", "عدم همخوانی موقعیت دریچه گاز برقی با فرمان ECU.", DtcSeverity.CRITICAL),
        "P1661" to DtcInfo(
            "خطای مدار تست خروجی / داخلی ایسیو (SSAT)",
            "ولتاژ پایین در سیگنال بررسی مدارهای خروجی ECU، یا خطای داخلی/دانلود و ایموبلایزر در SSAT (H43M). اتصالات بدنه، تغذیه و سوکت ایسیو را بررسی کنید؛ در صورت بازگشت خطا پس از پاک‌سازی، دانلود مجدد یا بررسی سخت‌افزاری ایسیو لازم است.",
            DtcSeverity.CRITICAL
        )
    )

    fun describe(code: String, isPending: Boolean): DtcCode {
        val normalized = code.uppercase(Locale.US).trim()
        val info = table[normalized]
        return if (info != null) {
            DtcCode(
                code = normalized,
                titleFa = info.titleFa,
                descriptionFa = info.descriptionFa,
                isPending = isPending,
                severity = info.severity
            )
        } else {
            val category = when (normalized.firstOrNull()) {
                'P' -> "مجموعه موتور و انتقال قدرت (Powertrain)"
                'C' -> "شاسی و سیستم ترمز (Chassis)"
                'B' -> "بدنه و تجهیزات داخلی (Body)"
                'U' -> "شبکه ارتباطی و مالتی‌پلکس (Network)"
                else -> "سیستم خودرو"
            }
            DtcCode(
                code = normalized,
                titleFa = "کد خطای $normalized",
                descriptionFa = "خطای ثبت‌شده در بخش $category؛ برای جزئیات تخصصی با دیاگ کارگاهی بررسی شود.",
                isPending = isPending,
                severity = if (isPending) DtcSeverity.INFO else DtcSeverity.WARNING
            )
        }
    }
}
