package com.example.data

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

enum class MapTileLayer(
    val id: String,
    val labelFa: String,
    val usesRemoteTiles: Boolean
) {
    OSM_DETAIL("osm", "گوگل‌مپ / خیابان و روستا", true),
    CARTO_CLASSIC("voyager", "نقشه روشن", true),
    SATELLITE("sat", "ماهواره‌ای", true),
    OFFLINE_HUD("hud", "برداری آفلاین", false);

    fun next(): MapTileLayer {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

data class TileCoord(val z: Int, val x: Int, val y: Int)

data class OfflineRegionDownloadState(
    val isDownloading: Boolean = false,
    val completedTiles: Int = 0,
    val totalTiles: Int = 0,
    val newlySavedTiles: Int = 0
)

object OfflineMapTileStore {

    private const val TILE_ROOT_DIR = "offline_map_tiles"
    private const val USER_AGENT = "KeylessCarTracker/1.0 (Android)"
    private const val MAX_REGION_TILES = 128

    // ~140 decoded 256x256 ARGB_8888 bitmaps ≈ ~36 MB ceiling
    private val memoryCache = LruCache<String, ImageBitmap>(140)

    fun cacheKey(layer: MapTileLayer, z: Int, x: Int, y: Int): String =
        "${layer.id}/$z/$x/$y"

    fun getMemoryTile(layer: MapTileLayer, z: Int, x: Int, y: Int): ImageBitmap? =
        memoryCache.get(cacheKey(layer, z, x, y))

    fun getDiskCachedTile(
        context: Context,
        layer: MapTileLayer,
        z: Int,
        x: Int,
        y: Int
    ): ImageBitmap? {
        if (!layer.usesRemoteTiles || !isValidTileCoord(z, x, y)) return null
        val mem = getMemoryTile(layer, z, x, y)
        if (mem != null) return mem

        val file = tileFile(context, layer, z, x, y)
        if (!file.exists() || file.length() <= 128L) return null
        val bmp = try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        } ?: return null
        val image = bmp.asImageBitmap()
        memoryCache.put(cacheKey(layer, z, x, y), image)
        return image
    }

    suspend fun loadOrFetchTile(
        context: Context,
        layer: MapTileLayer,
        z: Int,
        x: Int,
        y: Int
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        if (!layer.usesRemoteTiles || !isValidTileCoord(z, x, y)) return@withContext null

        getDiskCachedTile(context, layer, z, x, y)?.let { return@withContext it }

        val bytes = fetchTileBytes(layer, z, x, y) ?: return@withContext null
        val bmp = try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        } ?: return@withContext null

        saveTileBytes(context, layer, z, x, y, bytes)
        val image = bmp.asImageBitmap()
        memoryCache.put(cacheKey(layer, z, x, y), image)
        image
    }

    suspend fun downloadRegionForOffline(
        context: Context,
        layer: MapTileLayer,
        centerLat: Double,
        centerLon: Double,
        currentZoom: Float,
        onProgress: (OfflineRegionDownloadState) -> Unit
    ): OfflineRegionDownloadState = withContext(Dispatchers.IO) {
        val activeLayer = if (layer.usesRemoteTiles) layer else MapTileLayer.OSM_DETAIL
        val baseZ = currentZoom.toInt().coerceIn(8, 16)
        val zoomLevels = listOf(
            baseZ,
            (baseZ + 1).coerceAtMost(18),
            (baseZ + 2).coerceAtMost(18),
            (baseZ + 3).coerceAtMost(18)
        ).distinct()

        val targets = ArrayList<TileCoord>(MAX_REGION_TILES)
        for ((idx, z) in zoomLevels.withIndex()) {
            val maxIndex = (1 shl z) - 1
            val cx = lonToTileX(centerLon, z)
            val cy = latToTileY(centerLat, z)
            val radius = when (idx) {
                0 -> 2
                1 -> 2
                2 -> 2
                else -> 1
            }
            for (dx in -radius..radius) {
                for (dy in -radius..radius) {
                    val tx = (cx + dx).coerceIn(0, maxIndex)
                    val ty = (cy + dy).coerceIn(0, maxIndex)
                    val coord = TileCoord(z, tx, ty)
                    if (!targets.contains(coord)) {
                        targets.add(coord)
                        if (targets.size >= MAX_REGION_TILES) break
                    }
                }
                if (targets.size >= MAX_REGION_TILES) break
            }
            if (targets.size >= MAX_REGION_TILES) break
        }

        val total = targets.size
        var completed = 0
        var savedCount = 0
        onProgress(OfflineRegionDownloadState(isDownloading = true, completedTiles = 0, totalTiles = total, newlySavedTiles = 0))

        val semaphore = Semaphore(4)
        val lock = Any()
        coroutineScope {
            targets.map { coord ->
                async {
                    semaphore.withPermit {
                        val file = tileFile(context, activeLayer, coord.z, coord.x, coord.y)
                        var savedNow = false
                        if (!file.exists() || file.length() <= 128L) {
                            val bytes = fetchTileBytes(activeLayer, coord.z, coord.x, coord.y)
                            if (bytes != null && bytes.size > 128) {
                                saveTileBytes(context, activeLayer, coord.z, coord.x, coord.y, bytes)
                                try {
                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()?.let { img ->
                                        memoryCache.put(cacheKey(activeLayer, coord.z, coord.x, coord.y), img)
                                    }
                                } catch (_: Exception) {
                                }
                                savedNow = true
                            }
                        } else {
                            savedNow = true
                        }
                        synchronized(lock) {
                            completed++
                            if (savedNow) savedCount++
                            if (completed % 4 == 0 || completed == total) {
                                onProgress(
                                    OfflineRegionDownloadState(
                                        isDownloading = completed < total,
                                        completedTiles = completed,
                                        totalTiles = total,
                                        newlySavedTiles = savedCount
                                    )
                                )
                            }
                        }
                    }
                }
            }.awaitAll()
        }

        val finalState = OfflineRegionDownloadState(
            isDownloading = false,
            completedTiles = completed,
            totalTiles = total,
            newlySavedTiles = savedCount
        )
        onProgress(finalState)
        finalState
    }

    fun countCachedTiles(context: Context): Int {
        val root = File(context.filesDir, TILE_ROOT_DIR)
        if (!root.exists()) return 0
        return root.walkTopDown().count { it.isFile && it.name.endsWith(".tile") }
    }

    fun buildTileUrl(layer: MapTileLayer, z: Int, x: Int, y: Int): String = when (layer) {
        MapTileLayer.OSM_DETAIL -> "https://tile.openstreetmap.org/$z/$x/$y.png"
        MapTileLayer.CARTO_CLASSIC -> "https://basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png"
        MapTileLayer.SATELLITE -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
        MapTileLayer.OFFLINE_HUD -> ""
    }

    fun lonToTileX(lon: Double, z: Int): Int {
        val n = 1 shl z
        val x = floor((lon + 180.0) / 360.0 * n).toInt()
        return x.coerceIn(0, n - 1)
    }

    fun latToTileY(lat: Double, z: Int): Int {
        val n = 1 shl z
        val rad = Math.toRadians(lat.coerceIn(-85.05112878, 85.05112878))
        val y = floor((1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * n).toInt()
        return y.coerceIn(0, n - 1)
    }

    private fun isValidTileCoord(z: Int, x: Int, y: Int): Boolean {
        if (z !in 0..19) return false
        val limit = 1 shl z
        return x in 0 until limit && y in 0 until limit
    }

    private fun tileFile(context: Context, layer: MapTileLayer, z: Int, x: Int, y: Int): File {
        val dir = File(context.filesDir, "$TILE_ROOT_DIR/${layer.id}/$z/$x")
        return File(dir, "$y.tile")
    }

    private fun saveTileBytes(
        context: Context,
        layer: MapTileLayer,
        z: Int,
        x: Int,
        y: Int,
        bytes: ByteArray
    ) {
        try {
            val target = tileFile(context, layer, z, x, y)
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "${y}.tile.tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(target)) {
                target.writeBytes(bytes)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun fetchTileBytes(layer: MapTileLayer, z: Int, x: Int, y: Int): ByteArray? {
        val urlStr = buildTileUrl(layer, z, x, y)
        if (urlStr.isEmpty()) return null
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "image/png,image/jpeg,image/*")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { it.readBytes() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
