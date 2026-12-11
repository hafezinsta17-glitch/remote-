package com.example.data

import android.content.Context
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class PlaceTier(val level: Int, val labelFa: String) {
    PROVINCE_CAPITAL(1, "مرکز استان"),
    COUNTY_CENTER(2, "مرکز شهرستان"),
    DISTRICT_CENTER(3, "مرکز بخش"),
    VILLAGE(4, "روستا");

    companion object {
        fun fromLevel(level: Int): PlaceTier = when (level) {
            1 -> PROVINCE_CAPITAL
            2 -> COUNTY_CENTER
            3 -> DISTRICT_CENTER
            else -> VILLAGE
        }
    }
}

data class OfflinePlace(
    val nameFa: String,
    val regionFa: String,
    val tier: PlaceTier,
    val lat: Double,
    val lon: Double
) {
    val normalizedName: String = OfflineIranGazetteer.normalizePersian(nameFa)
    val normalizedRegion: String = OfflineIranGazetteer.normalizePersian(regionFa)
}

data class NearestPlaceMatch(
    val place: OfflinePlace,
    val distanceKm: Double
) {
    fun formatPersianLocation(): String {
        val prefix = if (place.tier == PlaceTier.VILLAGE) "روستای ${place.nameFa}" else place.nameFa
        return when {
            distanceKm < 2.5 -> "$prefix • ${place.regionFa}"
            distanceKm < 10.0 -> {
                val formatted = String.format(Locale.US, "%.1f", distanceKm)
                "$formatted کیلومتری $prefix (${place.regionFa})"
            }
            else -> "${distanceKm.toInt()} کیلومتری $prefix (${place.regionFa})"
        }
    }
}

object OfflineIranGazetteer {

    private const val CORE_ASSET_FILE = "iran_offline_places.tsv"
    private const val VILLAGES_ASSET_FILE = "iran_villages_fa.tsv.gz"
    private const val EARTH_RADIUS_KM = 6371.0

    @Volatile
    private var cachedPlaces: List<OfflinePlace>? = null

    @Volatile
    private var cachedCorePlaces: List<OfflinePlace> = emptyList()

    @Volatile
    private var cachedVillageGrid: Map<Int, List<OfflinePlace>> = emptyMap()

    fun load(context: Context): List<OfflinePlace> {
        cachedPlaces?.let { return it }
        return synchronized(this) {
            cachedPlaces?.let { return it }

            val core = try {
                context.assets.open(CORE_ASSET_FILE).use { stream ->
                    parseFromStream(stream)
                }
            } catch (_: Exception) {
                emptyList()
            }

            val villages = try {
                context.assets.open(VILLAGES_ASSET_FILE).use { raw ->
                    GZIPInputStream(raw).use { gz ->
                        parseFromStream(gz)
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }

            val effectiveCore = if (core.isNotEmpty()) core else fallbackCapitals
            val combined = ArrayList<OfflinePlace>(effectiveCore.size + villages.size).apply {
                addAll(effectiveCore)
                addAll(villages)
            }

            val grid = HashMap<Int, MutableList<OfflinePlace>>(4096)
            for (v in villages) {
                val key = cellKey(v.lat, v.lon)
                grid.getOrPut(key) { ArrayList(16) }.add(v)
            }

            cachedCorePlaces = effectiveCore
            cachedVillageGrid = grid
            cachedPlaces = combined
            combined
        }
    }

    fun parseFromStream(inputStream: InputStream): List<OfflinePlace> {
        val list = ArrayList<OfflinePlace>(1024)
        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).useLines { lines ->
            lines.forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEach
                val parts = line.split('\t')
                if (parts.size < 5) return@forEach
                val name = parts[0].trim()
                val region = parts[1].trim()
                val tierNum = parts[2].trim().toIntOrNull() ?: return@forEach
                val lat = parts[3].trim().toDoubleOrNull() ?: return@forEach
                val lon = parts[4].trim().toDoubleOrNull() ?: return@forEach
                if (name.isNotEmpty()) {
                    list.add(
                        OfflinePlace(
                            nameFa = name,
                            regionFa = region,
                            tier = PlaceTier.fromLevel(tierNum),
                            lat = lat,
                            lon = lon
                        )
                    )
                }
            }
        }
        return list
    }

    fun visiblePlaces(
        places: List<OfflinePlace>,
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double,
        maxTierLevel: Int,
        maxVillages: Int = 90
    ): List<OfflinePlace> {
        if (places.isEmpty()) return emptyList()

        if (places === cachedPlaces) {
            val result = ArrayList<OfflinePlace>(120)
            for (place in cachedCorePlaces) {
                if (place.tier.level <= maxTierLevel &&
                    place.lat in minLat..maxLat &&
                    place.lon in minLon..maxLon
                ) {
                    result.add(place)
                }
            }
            if (maxTierLevel >= PlaceTier.VILLAGE.level && cachedVillageGrid.isNotEmpty()) {
                val minLatCell = floor(minLat * 2.0).toInt()
                val maxLatCell = floor(maxLat * 2.0).toInt()
                val minLonCell = floor(minLon * 2.0).toInt()
                val maxLonCell = floor(maxLon * 2.0).toInt()
                var villageCount = 0
                outer@ for (latC in minLatCell..maxLatCell) {
                    for (lonC in minLonCell..maxLonCell) {
                        val bucket = cachedVillageGrid[packCell(latC, lonC)] ?: continue
                        for (v in bucket) {
                            if (v.lat in minLat..maxLat && v.lon in minLon..maxLon) {
                                result.add(v)
                                villageCount++
                                if (villageCount >= maxVillages) break@outer
                            }
                        }
                    }
                }
            }
            return result
        }

        val result = ArrayList<OfflinePlace>()
        var villageCount = 0
        for (place in places) {
            if (place.tier.level <= maxTierLevel &&
                place.lat in minLat..maxLat &&
                place.lon in minLon..maxLon
            ) {
                if (place.tier == PlaceTier.VILLAGE) {
                    if (villageCount >= maxVillages) continue
                    villageCount++
                }
                result.add(place)
            }
        }
        return result
    }

    fun findNearestPlace(
        lat: Double,
        lon: Double,
        places: List<OfflinePlace>
    ): NearestPlaceMatch? {
        if (places.isEmpty()) return null

        if (places === cachedPlaces && cachedVillageGrid.isNotEmpty()) {
            var bestPlace: OfflinePlace? = null
            var bestDist = Double.MAX_VALUE

            // Prefer nearby villages within ~20km if closer than regional city/district
            val centerLatCell = floor(lat * 2.0).toInt()
            val centerLonCell = floor(lon * 2.0).toInt()
            for (dLat in -1..1) {
                for (dLon in -1..1) {
                    val bucket = cachedVillageGrid[packCell(centerLatCell + dLat, centerLonCell + dLon)] ?: continue
                    for (v in bucket) {
                        val d = haversineKm(lat, lon, v.lat, v.lon)
                        if (d < bestDist) {
                            bestDist = d
                            bestPlace = v
                        }
                    }
                }
            }
            for (core in cachedCorePlaces) {
                val d = haversineKm(lat, lon, core.lat, core.lon)
                // Slight tie-breaker preference for city/district if within 1.5km of a village point
                val weighted = if (bestPlace != null && d > bestDist + 1.2) d else d
                if (weighted < bestDist) {
                    bestDist = d
                    bestPlace = core
                }
            }
            return bestPlace?.let { NearestPlaceMatch(it, bestDist) }
        }

        var bestPlace: OfflinePlace? = null
        var bestDist = Double.MAX_VALUE
        for (place in places) {
            val d = haversineKm(lat, lon, place.lat, place.lon)
            if (d < bestDist) {
                bestDist = d
                bestPlace = place
            }
        }
        return bestPlace?.let { NearestPlaceMatch(it, bestDist) }
    }

    fun searchPlaces(
        query: String,
        places: List<OfflinePlace>,
        limit: Int = 35
    ): List<OfflinePlace> {
        val normQuery = normalizePersian(query)
        if (normQuery.isEmpty()) {
            return places.filter { it.tier == PlaceTier.PROVINCE_CAPITAL }.take(limit)
        }
        val scored = ArrayList<Pair<Int, OfflinePlace>>(minOf(limit * 4, 256))
        for (place in places) {
            val score = when {
                place.normalizedName == normQuery -> 0
                place.normalizedName.startsWith(normQuery) -> 1
                place.normalizedName.contains(normQuery) -> 2
                place.normalizedRegion.contains(normQuery) && place.tier != PlaceTier.VILLAGE -> 3 + place.tier.level
                else -> -1
            }
            if (score >= 0) {
                scored.add((score * 10 + place.tier.level) to place)
                if (scored.size >= 400 && score == 0) break
            }
        }
        scored.sortBy { it.first }
        return scored.take(limit).map { it.second }
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_KM * c
    }

    fun normalizePersian(input: String): String {
        val sb = StringBuilder(input.length)
        var lastWasSpace = true
        for (raw in input) {
            val ch = raw.lowercaseChar()
            when (ch) {
                'ي', 'ى', 'ئ' -> {
                    sb.append('ی'); lastWasSpace = false
                }
                'ك' -> {
                    sb.append('ک'); lastWasSpace = false
                }
                'ة', 'ۀ' -> {
                    sb.append('ه'); lastWasSpace = false
                }
                'أ', 'إ', 'آ' -> {
                    sb.append('ا'); lastWasSpace = false
                }
                'ؤ' -> {
                    sb.append('و'); lastWasSpace = false
                }
                '\u200C', '\u200F', '\u200E', '‌', ' ', '\t', '\n', '\r' -> {
                    if (!lastWasSpace) {
                        sb.append(' ')
                        lastWasSpace = true
                    }
                }
                '\u0640', '\u064B', '\u064C', '\u064D', '\u064E', '\u064F', '\u0650', '\u0651', '\u0652', '\u0670' -> Unit
                else -> {
                    sb.append(ch); lastWasSpace = false
                }
            }
        }
        if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
            sb.setLength(sb.length - 1)
        }
        return sb.toString()
    }

    private fun cellKey(lat: Double, lon: Double): Int =
        packCell(floor(lat * 2.0).toInt(), floor(lon * 2.0).toInt())

    private fun packCell(latCell: Int, lonCell: Int): Int =
        ((latCell + 1000) shl 14) or (lonCell + 1000)

    val fallbackCapitals: List<OfflinePlace> = listOf(
        OfflinePlace("تهران", "استان تهران", PlaceTier.PROVINCE_CAPITAL, 35.6892, 51.3890),
        OfflinePlace("مشهد", "استان خراسان رضوی", PlaceTier.PROVINCE_CAPITAL, 36.2972, 59.6067),
        OfflinePlace("اصفهان", "استان اصفهان", PlaceTier.PROVINCE_CAPITAL, 32.6539, 51.6660),
        OfflinePlace("شیراز", "استان فارس", PlaceTier.PROVINCE_CAPITAL, 29.5926, 52.5836),
        OfflinePlace("تبریز", "استان آذربایجان شرقی", PlaceTier.PROVINCE_CAPITAL, 38.0962, 46.2738),
        OfflinePlace("اهواز", "استان خوزستان", PlaceTier.PROVINCE_CAPITAL, 31.3183, 48.6706),
        OfflinePlace("کرج", "استان البرز", PlaceTier.PROVINCE_CAPITAL, 35.8400, 50.9391),
        OfflinePlace("قم", "استان قم", PlaceTier.PROVINCE_CAPITAL, 34.6416, 50.8746),
        OfflinePlace("رشت", "استان گیلان", PlaceTier.PROVINCE_CAPITAL, 37.2808, 49.5832),
        OfflinePlace("ساری", "استان مازندران", PlaceTier.PROVINCE_CAPITAL, 36.5633, 53.0601),
        OfflinePlace("کرمان", "استان کرمان", PlaceTier.PROVINCE_CAPITAL, 30.2839, 57.0834),
        OfflinePlace("یزد", "استان یزد", PlaceTier.PROVINCE_CAPITAL, 31.8974, 54.3569),
        OfflinePlace("بندرعباس", "استان هرمزگان", PlaceTier.PROVINCE_CAPITAL, 27.1832, 56.2666),
        OfflinePlace("زاهدان", "استان سیستان و بلوچستان", PlaceTier.PROVINCE_CAPITAL, 29.4963, 60.8629),
        OfflinePlace("ارومیه", "استان آذربایجان غربی", PlaceTier.PROVINCE_CAPITAL, 37.5527, 45.0761),
        OfflinePlace("کرمانشاه", "استان کرمانشاه", PlaceTier.PROVINCE_CAPITAL, 34.3142, 47.0650)
    )
}
