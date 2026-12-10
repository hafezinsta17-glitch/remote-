package com.example.data

import com.example.model.GpsTrackPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object GpsSmsParser {

    private val mapUrlRegex = Regex(
        """(?:[?&](?:q|query|ll)=|geo:)([+-]?\d{1,2}\.\d{3,})\s*[,;+\s]\s*([+-]?\d{1,3}\.\d{3,})""",
        RegexOption.IGNORE_CASE
    )

    private val cardinalUrlOrTextRegex = Regex(
        """([NSns])\s*(\d{1,2}\.\d{3,})\s*[,;\s]+\s*([EWew])\s*(\d{1,3}\.\d{3,})"""
    )

    private val suffixCardinalRegex = Regex(
        """(\d{1,2}\.\d{3,})\s*([NSns])\s*[,;\s]+\s*(\d{1,3}\.\d{3,})\s*([EWew])"""
    )

    private val labeledLatLonRegex = Regex(
        """(?:lat(?:itude)?|عرض(?:\s*جغرافیایی)?)\s*[:=]\s*([+-]?\d{1,2}\.\d{3,}).*?(?:lon(?:g(?:itude)?)?|lng|طول(?:\s*جغرافیایی)?)\s*[:=]\s*([+-]?\d{1,3}\.\d{3,})""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val dmsRegex = Regex(
        """([NSns]?)\s*(\d{1,2})[°\s]+(\d{1,2})['′\s]+(\d{1,2}(?:\.\d+)?)\s*["″]?\s*([NSns]?)\s*[,;\s]+\s*([EWew]?)\s*(\d{1,3})[°\s]+(\d{1,2})['′\s]+(\d{1,2}(?:\.\d+)?)\s*["″]?\s*([EWew]?)"""
    )

    private val decimalPairRegex = Regex(
        """(?<![\d.])([+-]?\d{1,2}\.\d{3,})\s*[,;\s]+\s*([+-]?\d{1,3}\.\d{3,})(?![\d.])"""
    )

    private val speedRegex = Regex(
        """(?:speed|spd|سرعت)\s*[:=]?\s*(\d{1,3}(?:\.\d+)?)\s*(?:km/?h|kph)?""",
        RegexOption.IGNORE_CASE
    )

    private val batteryRegex = Regex(
        """(?:bat(?:tery)?|pwr|باتری)\s*[:=]?\s*(\d{1,3})\s*%""",
        RegexOption.IGNORE_CASE
    )

    private val accRegex = Regex(
        """(?:acc|ignition|سوئیچ)\s*[:=]?\s*(on|off|1|0|روشن|خاموش)""",
        RegexOption.IGNORE_CASE
    )

    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                '،' -> sb.append(',')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun normalizePhoneLast10(phone: String): String {
        val digits = normalizeDigits(phone).filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits
    }

    fun phoneNumbersMatch(phoneA: String, phoneB: String): Boolean {
        val normA = normalizePhoneLast10(phoneA)
        val normB = normalizePhoneLast10(phoneB)
        if (normA.isEmpty() || normB.isEmpty()) return false
        return normA == normB
    }

    fun extractCoordinates(rawText: String): Pair<Double, Double>? {
        val text = normalizeDigits(rawText)

        // 1. Google Maps / geo: URL format
        mapUrlRegex.find(text)?.let { match ->
            val lat = match.groupValues[1].toDoubleOrNull()
            val lon = match.groupValues[2].toDoubleOrNull()
            if (isValidLatLon(lat, lon)) return lat!! to lon!!
        }

        // 2. N35.6892, E51.3890
        cardinalUrlOrTextRegex.find(text)?.let { match ->
            val latSign = if (match.groupValues[1].equals("S", ignoreCase = true)) -1.0 else 1.0
            val latVal = match.groupValues[2].toDoubleOrNull()?.times(latSign)
            val lonSign = if (match.groupValues[3].equals("W", ignoreCase = true)) -1.0 else 1.0
            val lonVal = match.groupValues[4].toDoubleOrNull()?.times(lonSign)
            if (isValidLatLon(latVal, lonVal)) return latVal!! to lonVal!!
        }

        // 3. 35.6892N, 51.3890E
        suffixCardinalRegex.find(text)?.let { match ->
            val latSign = if (match.groupValues[2].equals("S", ignoreCase = true)) -1.0 else 1.0
            val latVal = match.groupValues[1].toDoubleOrNull()?.times(latSign)
            val lonSign = if (match.groupValues[4].equals("W", ignoreCase = true)) -1.0 else 1.0
            val lonVal = match.groupValues[3].toDoubleOrNull()?.times(lonSign)
            if (isValidLatLon(latVal, lonVal)) return latVal!! to lonVal!!
        }

        // 4. Labeled lat/lon
        labeledLatLonRegex.find(text)?.let { match ->
            val lat = match.groupValues[1].toDoubleOrNull()
            val lon = match.groupValues[2].toDoubleOrNull()
            if (isValidLatLon(lat, lon)) return lat!! to lon!!
        }

        // 5. DMS format (e.g. 35°41'21.1"N 51°23'20.4"E)
        dmsRegex.find(text)?.let { match ->
            val latDir = match.groupValues[1].ifEmpty { match.groupValues[5] }
            val latDeg = match.groupValues[2].toDoubleOrNull() ?: return@let
            val latMin = match.groupValues[3].toDoubleOrNull() ?: return@let
            val latSec = match.groupValues[4].toDoubleOrNull() ?: return@let

            val lonDir = match.groupValues[6].ifEmpty { match.groupValues[10] }
            val lonDeg = match.groupValues[7].toDoubleOrNull() ?: return@let
            val lonMin = match.groupValues[8].toDoubleOrNull() ?: return@let
            val lonSec = match.groupValues[9].toDoubleOrNull() ?: return@let

            if (latMin < 60.0 && latSec < 60.0 && lonMin < 60.0 && lonSec < 60.0) {
                var lat = latDeg + latMin / 60.0 + latSec / 3600.0
                if (latDir.equals("S", ignoreCase = true)) lat = -lat
                var lon = lonDeg + lonMin / 60.0 + lonSec / 3600.0
                if (lonDir.equals("W", ignoreCase = true)) lon = -lon
                if (isValidLatLon(lat, lon)) return lat to lon
            }
        }

        // 6. Plain decimal pair with >= 3 decimals
        for (match in decimalPairRegex.findAll(text)) {
            val lat = match.groupValues[1].toDoubleOrNull()
            val lon = match.groupValues[2].toDoubleOrNull()
            if (isValidLatLon(lat, lon)) return lat!! to lon!!
        }

        return null
    }

    fun parse(
        rawMessage: String,
        senderPhone: String,
        timestampMillis: Long = System.currentTimeMillis(),
        sourceLabel: String = "پیامک خودرو"
    ): GpsTrackPoint? {
        val coords = extractCoordinates(rawMessage) ?: return null
        val normalizedText = normalizeDigits(rawMessage)

        val speed = speedRegex.find(normalizedText)?.groupValues?.getOrNull(1)?.toFloatOrNull()
        val battery = batteryRegex.find(normalizedText)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.coerceIn(0, 100)
        val accRaw = accRegex.find(normalizedText)?.groupValues?.getOrNull(1)?.lowercase(Locale.US)
        val accOn = when (accRaw) {
            "on", "1", "روشن" -> true
            "off", "0", "خاموش" -> false
            else -> null
        }

        val formatter = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
        return GpsTrackPoint(
            id = timestampMillis * 1000L + (abs(rawMessage.hashCode()) % 1000),
            latitude = coords.first,
            longitude = coords.second,
            speedKmh = speed,
            batteryPercent = battery,
            accOn = accOn,
            senderPhone = senderPhone.ifBlank { "نامشخص" },
            rawMessage = rawMessage.trim(),
            timestampMillis = timestampMillis,
            formattedTime = formatter.format(Date(timestampMillis)),
            sourceLabel = sourceLabel
        )
    }

    private fun isValidLatLon(lat: Double?, lon: Double?): Boolean {
        if (lat == null || lon == null) return false
        if (lat.isNaN() || lon.isNaN()) return false
        if (lat == 0.0 && lon == 0.0) return false
        return lat in -90.0..90.0 && lon in -180.0..180.0
    }
}
