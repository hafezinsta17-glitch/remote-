package com.example.data

import android.content.Context
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

data class OfflineRoadSegment(
    val tier: Int,
    val points: List<Pair<Double, Double>>,
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double
)

object OfflineIranRoads {

    private const val ROADS_ASSET = "iran_roads.tsv.gz"

    @Volatile
    private var cachedRoads: List<OfflineRoadSegment>? = null

    fun load(context: Context): List<OfflineRoadSegment> {
        cachedRoads?.let { return it }
        return synchronized(this) {
            cachedRoads?.let { return it }
            val loaded = try {
                context.assets.open(ROADS_ASSET).use { raw ->
                    GZIPInputStream(raw).use { gz ->
                        parseFromStream(gz)
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
            cachedRoads = loaded
            loaded
        }
    }

    fun parseFromStream(inputStream: InputStream): List<OfflineRoadSegment> {
        val segments = ArrayList<OfflineRoadSegment>(1200)
        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).useLines { lines ->
            lines.forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEach
                val tabIdx = line.indexOf('\t')
                if (tabIdx <= 0) return@forEach
                val tier = line.substring(0, tabIdx).trim().toIntOrNull() ?: return@forEach
                val coordsRaw = line.substring(tabIdx + 1)
                val pts = ArrayList<Pair<Double, Double>>(16)
                var minLat = Double.MAX_VALUE
                var maxLat = -Double.MAX_VALUE
                var minLon = Double.MAX_VALUE
                var maxLon = -Double.MAX_VALUE

                coordsRaw.split(';').forEach { pair ->
                    val comma = pair.indexOf(',')
                    if (comma <= 0) return@forEach
                    val lat = pair.substring(0, comma).toDoubleOrNull() ?: return@forEach
                    val lon = pair.substring(comma + 1).toDoubleOrNull() ?: return@forEach
                    pts.add(lat to lon)
                    if (lat < minLat) minLat = lat
                    if (lat > maxLat) maxLat = lat
                    if (lon < minLon) minLon = lon
                    if (lon > maxLon) maxLon = lon
                }
                if (pts.size >= 2) {
                    segments.add(
                        OfflineRoadSegment(
                            tier = tier,
                            points = pts,
                            minLat = minLat,
                            maxLat = maxLat,
                            minLon = minLon,
                            maxLon = maxLon
                        )
                    )
                }
            }
        }
        return segments
    }

    fun visibleRoads(
        roads: List<OfflineRoadSegment>,
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double,
        maxTier: Int
    ): List<OfflineRoadSegment> {
        if (roads.isEmpty()) return emptyList()
        return roads.filter { seg ->
            seg.tier <= maxTier &&
                seg.maxLat >= minLat &&
                seg.minLat <= maxLat &&
                seg.maxLon >= minLon &&
                seg.minLon <= maxLon
        }
    }
}
