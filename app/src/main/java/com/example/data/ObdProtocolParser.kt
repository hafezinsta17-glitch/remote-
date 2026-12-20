package com.example.data

import com.example.model.DtcCode
import com.example.model.DtcSeverity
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
        "STOPPED",
        "ERROR",
        "?"
    )

    fun isErrorResponse(raw: String): Boolean {
        val cleaned = raw.uppercase(Locale.US).trim()
        if (cleaned.isEmpty()) return true
        return ERROR_TOKENS.any { token ->
            if (token == "?") cleaned == "?" || cleaned.contains(" ?") else cleaned.contains(token)
        }
    }

    fun normalizeHex(raw: String): String {
        val upper = raw
            .replace("\r", " ")
            .replace("\n", " ")
            .replace(">", " ")
            .replace("SEARCHING...", "", ignoreCase = true)
            .replace("BUS INIT: OK", "", ignoreCase = true)
            .replace("BUS INIT: ...OK", "", ignoreCase = true)
            .uppercase(Locale.US)
        // Strip ISO-15765 frame index prefixes like "0:" "1:" when present
        val withoutFramePrefix = upper.replace(Regex("(^|\\s)[0-9A-F]:"), " ")
        return withoutFramePrefix.filter { it in '0'..'9' || it in 'A'..'F' }
    }

    fun parseVoltage(raw: String): Float? {
        val match = Regex("(\\d{1,2}(?:\\.\\d{1,2})?)\\s*V?", RegexOption.IGNORE_CASE).find(raw)
        val value = match?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: return null
        return if (value in 4.0f..28.0f) value else null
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

        // Extract payload bytes after all matching 43/47 headers across multi-ECU/frame responses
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
            if (wordHex == "0000" || wordHex.startsWith("43") || wordHex.startsWith("47")) continue
            val firstByte = wordHex.substring(0, 2).toIntOrNull(16) ?: continue
            val secondByte = wordHex.substring(2, 4).toIntOrNull(16) ?: continue
            val prefixChar = when ((firstByte ushr 6) and 0x03) {
                0 -> 'P'
                1 -> 'C'
                2 -> 'B'
                else -> 'U'
            }
            val digit1 = (firstByte ushr 4) and 0x03
            val digit2 = firstByte and 0x0F
            val code = String.format(Locale.US, "%c%d%X%02X", prefixChar, digit1, digit2, secondByte)
            codes.add(code)
        }

        return codes.map { code -> SsatDtcDictionary.describe(code, isPending) }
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
        "P0638" to DtcInfo("خطای دریچه گاز برقی", "عدم همخوانی موقعیت دریچه گاز برقی با فرمان ECU.", DtcSeverity.CRITICAL)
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
