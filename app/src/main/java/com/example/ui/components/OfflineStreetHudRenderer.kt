package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.OfflinePlace
import com.example.data.PlaceTier
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.CockpitObsidian
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldEngine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

internal object OfflineStreetHudRenderer {

    // ~180m block in conformal Mercator normalized space (0..1)
    private const val BLOCK_NORM = 5.5e-6

    private val laneDashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
    private val alleyDashEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f), 0f)
    private val radarDashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
    private val villageBorderDash = PathEffect.dashPathEffect(floatArrayOf(9f, 6f), 0f)

    fun drawLocalRoadNetwork(
        drawScope: DrawScope,
        centerLat: Double,
        centerLon: Double,
        zoomLevel: Float,
        worldPx: Double,
        places: List<OfflinePlace>,
        project: (Double, Double) -> Offset
    ) {
        if (zoomLevel < 8.4f || places.isEmpty()) return

        val w = drawScope.size.width
        val h = drawScope.size.height
        val halfLonSpan = ((w / 2.0) / worldPx) * 360.0 * 1.4
        val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.2)
        val halfLatSpan = ((h / 2.0) / worldPx) * 360.0 * cosLat * 1.4

        val localNodes = places.filter {
            it.lat in (centerLat - halfLatSpan)..(centerLat + halfLatSpan) &&
                it.lon in (centerLon - halfLonSpan)..(centerLon + halfLonSpan)
        }.take(65)

        if (localNodes.size < 2) return

        // Connect each city/district/village node to its 2 nearest neighbors as offline rural & arterial roads
        val drawnPairs = HashSet<Long>()
        val roadStroke = ((zoomLevel - 7.5f) * 0.42f).coerceIn(1.1f, 3.6f)

        for (i in localNodes.indices) {
            val a = localNodes[i]
            val ptA = project(a.lat, a.lon)
            val nearestNeighbors = localNodes.indices
                .asSequence()
                .filter { it != i }
                .map { j ->
                    val b = localNodes[j]
                    val dLat = a.lat - b.lat
                    val dLon = a.lon - b.lon
                    j to (dLat * dLat + dLon * dLon)
                }
                .sortedBy { it.second }
                .take(2)
                .toList()

            for ((j, distSq) in nearestNeighbors) {
                if (distSq > 0.72) continue
                val pairKey = if (i < j) (i.toLong() shl 16) or j.toLong() else (j.toLong() shl 16) or i.toLong()
                if (!drawnPairs.add(pairKey)) continue

                val b = localNodes[j]
                val ptB = project(b.lat, b.lon)

                val midX = (ptA.x + ptB.x) * 0.5f + ((ptB.y - ptA.y) * 0.08f)
                val midY = (ptA.y + ptB.y) * 0.5f - ((ptB.x - ptA.x) * 0.08f)
                val roadPath = Path().apply {
                    moveTo(ptA.x, ptA.y)
                    quadraticTo(midX, midY, ptB.x, ptB.y)
                }
                val isRuralLink = a.tier == PlaceTier.VILLAGE || b.tier == PlaceTier.VILLAGE
                drawScope.drawPath(
                    path = roadPath,
                    color = (if (isRuralLink) EmeraldEngine else ElectricCyan).copy(alpha = 0.16f),
                    style = Stroke(width = roadStroke + 2.0f, cap = StrokeCap.Round)
                )
                drawScope.drawPath(
                    path = roadPath,
                    color = (if (isRuralLink) ElectricCyan else AmberFlasher).copy(alpha = 0.30f),
                    style = Stroke(width = roadStroke, cap = StrokeCap.Round)
                )
            }
        }
    }

    /**
     * Draws deterministic geometric HUD village maps (حدود هندسی روستا، معابر روستایی و شکل هندسی خانه‌ها)
     * anchored to real village coordinates from the downloaded Iran gazetteer.
     */
    fun drawVillageHudMaps(
        drawScope: DrawScope,
        zoomLevel: Float,
        worldPx: Double,
        visiblePlaces: List<OfflinePlace>,
        project: (Double, Double) -> Offset
    ) {
        if (zoomLevel < 11.4f || visiblePlaces.isEmpty()) return

        val w = drawScope.size.width
        val h = drawScope.size.height
        val villageAlpha = ((zoomLevel - 11.4f) / 1.8f).coerceIn(0.22f, 1f)
        val villageHouseAlpha = ((zoomLevel - 13.0f) / 1.6f).coerceIn(0f, 1f)

        val villages = visiblePlaces.filter {
            it.tier == PlaceTier.VILLAGE || it.tier == PlaceTier.DISTRICT_CENTER
        }.take(24)

        for (place in villages) {
            val centerPt = project(place.lat, place.lon)
            if (centerPt.x !in -240f..(w + 240f) || centerPt.y !in -240f..(h + 240f)) continue

            val seed = placeHash(place.lat, place.lon, place.nameFa)
            // ~180m - 260m village radius in conformal Mercator units so it scales cleanly with zoom
            val baseNormR = if (place.tier == PlaceTier.DISTRICT_CENTER) {
                BLOCK_NORM * 1.45
            } else {
                BLOCK_NORM * (0.85 + ((seed and 0x7) * 0.09))
            }
            val radiusPx = (baseNormR * worldPx).toFloat()
            if (radiusPx < 10f) continue

            // 1. Geometric polygonal village perimeter (مرز هندسی نقشه روستا)
            val sides = 7 + (abs(seed shr 3) % 3)
            val boundaryPath = Path()
            val ringVertices = ArrayList<Offset>(sides)
            for (s in 0 until sides) {
                val angle = (2.0 * PI * s / sides) + (((seed shr (s % 12)) and 0x7) - 3.5) * 0.04
                val rFactor = 0.80f + (((seed shr ((s * 3) % 16)) and 0x7) / 18f)
                val vx = centerPt.x + (cos(angle) * radiusPx * rFactor).toFloat()
                val vy = centerPt.y + (sin(angle) * radiusPx * rFactor).toFloat()
                val vPt = Offset(vx, vy)
                ringVertices.add(vPt)
                if (s == 0) boundaryPath.moveTo(vx, vy) else boundaryPath.lineTo(vx, vy)
            }
            boundaryPath.close()

            drawScope.drawPath(
                path = boundaryPath,
                color = EmeraldEngine.copy(alpha = 0.06f * villageAlpha)
            )
            drawScope.drawPath(
                path = boundaryPath,
                color = EmeraldEngine.copy(alpha = 0.50f * villageAlpha),
                style = Stroke(width = 1.6f, pathEffect = villageBorderDash)
            )

            // 2. Radial rural lanes inside village perimeter (کوچه‌های هندسی روستا)
            val laneCount = 4 + (abs(seed shr 6) % 2)
            val laneWidth = (radiusPx * 0.045f).coerceIn(1.4f, 8.5f)
            val laneAngles = DoubleArray(laneCount)
            for (l in 0 until laneCount) {
                val a = (2.0 * PI * l / laneCount) + ((seed and 0xF) * 0.05)
                laneAngles[l] = a
                val endPt = Offset(
                    centerPt.x + (cos(a) * radiusPx * 0.96f).toFloat(),
                    centerPt.y + (sin(a) * radiusPx * 0.96f).toFloat()
                )
                drawHudAlleySegment(
                    drawScope = drawScope,
                    start = centerPt,
                    end = endPt,
                    widthPx = laneWidth,
                    alpha = villageAlpha,
                    isCulDeSac = (l % 2 == 1)
                )
            }

            // Central village geometric square (میدان مرکزی روستا)
            val plazaR = (radiusPx * 0.11f).coerceIn(3.5f, 16f)
            drawScope.drawCircle(
                color = CockpitObsidian,
                radius = plazaR,
                center = centerPt
            )
            drawScope.drawCircle(
                color = ElectricCyan.copy(alpha = 0.65f * villageAlpha),
                radius = plazaR,
                center = centerPt,
                style = Stroke(width = 1.4f)
            )

            // 3. Geometric HUD village houses clustered along rural lanes (شکل هندسی خانه‌های روستا)
            if (villageHouseAlpha > 0.05f && radiusPx >= 24f) {
                val houseSizeBase = (radiusPx * 0.19f).coerceIn(7f, 44f)
                val rings = if (zoomLevel >= 15.2f) 2 else 1
                for (rIdx in 0 until rings) {
                    val radialDist = radiusPx * (if (rIdx == 0) 0.44f else 0.72f)
                    val sectors = if (rIdx == 0) 6 else 10
                    for (k in 0 until sectors) {
                        val hHash = seed xor ((rIdx * 47 + k * 23) * 0x9E3779B1.toInt())
                        if ((hHash and 0x7) == 0) continue

                        val angle = (2.0 * PI * k / sectors) + (rIdx * 0.28) + ((hHash and 0x3) * 0.06)
                        val hx = centerPt.x + (cos(angle) * radialDist).toFloat()
                        val hy = centerPt.y + (sin(angle) * radialDist).toFloat()
                        val hw = houseSizeBase * (0.85f + ((hHash shr 2) and 0x3) * 0.12f)
                        val hh = hw * (0.82f + ((hHash shr 4) and 0x3) * 0.10f)

                        drawGeometricHudHouse(
                            drawScope = drawScope,
                            left = hx - hw * 0.5f,
                            top = hy - hh * 0.5f,
                            width = hw,
                            height = hh,
                            lotHash = hHash,
                            alpha = villageHouseAlpha,
                            zoomLevel = zoomLevel,
                            preferVillageTint = true
                        )
                    }
                }
            }
        }
    }

    fun drawHudStreetsAlleysAndHouses(
        drawScope: DrawScope,
        centerLat: Double,
        centerLon: Double,
        zoomLevel: Float,
        worldPx: Double,
        hasActivePoint: Boolean,
        activeLat: Double,
        activeLon: Double
    ) {
        if (zoomLevel < 12.6f) return

        val w = drawScope.size.width
        val h = drawScope.size.height
        val cx = w / 2.0
        val cy = h / 2.0

        val centerNormX = lonToNormX(centerLon)
        val centerNormY = latToNormY(centerLat)
        val halfNormW = (w / 2.0) / worldPx
        val halfNormH = (h / 2.0) / worldPx

        val minCellX = floor((centerNormX - halfNormW) / BLOCK_NORM).toLong() - 1L
        val maxCellX = ceil((centerNormX + halfNormW) / BLOCK_NORM).toLong() + 1L
        val minCellY = floor((centerNormY - halfNormH) / BLOCK_NORM).toLong() - 1L
        val maxCellY = ceil((centerNormY + halfNormH) / BLOCK_NORM).toLong() + 1L

        val cellCountX = (maxCellX - minCellX + 1).coerceAtLeast(1)
        val cellCountY = (maxCellY - minCellY + 1).coerceAtLeast(1)
        if (cellCountX * cellCountY > 9000) return

        fun normToScreenX(nx: Double): Float = (cx + (nx - centerNormX) * worldPx).toFloat()
        fun normToScreenY(ny: Double): Float = (cy + (ny - centerNormY) * worldPx).toFloat()

        val blockPx = (BLOCK_NORM * worldPx).toFloat()
        val detailAlpha = ((zoomLevel - 12.6f) / 2.2f).coerceIn(0.20f, 1f)
        val houseAlpha = ((zoomLevel - 14.6f) / 1.6f).coerceIn(0f, 1f)
        val drawSecondaryStreets = zoomLevel >= 13.8f

        val activeNormX = if (hasActivePoint) lonToNormX(activeLon) else centerNormX
        val activeNormY = if (hasActivePoint) latToNormY(activeLat) else centerNormY

        for (gx in minCellX..maxCellX) {
            for (gy in minCellY..maxCellY) {
                val h1 = cellHash(gx, gy)
                val x0 = normToScreenX(gx * BLOCK_NORM)
                val y0 = normToScreenY(gy * BLOCK_NORM)
                val x1 = x0 + blockPx
                val y1 = y0 + blockPx

                val cellCenterNx = (gx + 0.5) * BLOCK_NORM
                val cellCenterNy = (gy + 0.5) * BLOCK_NORM
                val distSqToActive = (cellCenterNx - activeNormX).pow(2) + (cellCenterNy - activeNormY).pow(2)
                val isUrbanCore = distSqToActive < (BLOCK_NORM * 12).pow(2) || (h1 and 0x7) != 0

                val isAvenueX = (abs(gx) % 3L) == 0L
                val isAvenueY = (abs(gy) % 3L) == 0L

                // 1. Primary & Secondary HUD Streets along block boundaries
                val streetW = (if (isAvenueX) blockPx * 0.11f else blockPx * 0.065f).coerceIn(2.0f, 26f)
                if (isAvenueX || drawSecondaryStreets) {
                    drawHudRoadSegment(
                        drawScope = drawScope,
                        start = Offset(x0, y0),
                        end = Offset(x0, y1),
                        widthPx = streetW,
                        isPrimary = isAvenueX,
                        alpha = detailAlpha,
                        drawCenterline = zoomLevel >= 15.5f
                    )
                }

                val streetWY = (if (isAvenueY) blockPx * 0.11f else blockPx * 0.065f).coerceIn(2.0f, 26f)
                if (isAvenueY || drawSecondaryStreets) {
                    drawHudRoadSegment(
                        drawScope = drawScope,
                        start = Offset(x0, y0),
                        end = Offset(x1, y0),
                        widthPx = streetWY,
                        isPrimary = isAvenueY,
                        alpha = detailAlpha,
                        drawCenterline = zoomLevel >= 15.5f
                    )
                }

                // Roundabout HUD geometry at major 3x3 intersections
                if (isAvenueX && isAvenueY && zoomLevel >= 14.5f) {
                    val rbRadius = (blockPx * 0.12f).coerceIn(6f, 34f)
                    drawScope.drawCircle(
                        color = CockpitObsidian,
                        radius = rbRadius,
                        center = Offset(x0, y0)
                    )
                    drawScope.drawCircle(
                        color = ElectricCyan.copy(alpha = 0.65f * detailAlpha),
                        radius = rbRadius,
                        center = Offset(x0, y0),
                        style = Stroke(width = 1.8f)
                    )
                    drawScope.drawCircle(
                        color = EmeraldEngine.copy(alpha = 0.25f * detailAlpha),
                        radius = rbRadius * 0.45f,
                        center = Offset(x0, y0)
                    )
                }

                if (!isUrbanCore || zoomLevel < 13.8f) continue

                // 2. Geometric HUD Alleys (کوچه‌ها) inside the block
                val alleyAlpha = ((zoomLevel - 13.8f) / 1.4f).coerceIn(0f, 1f)
                val alleyStroke = (blockPx * 0.030f).coerceIn(1.3f, 9f)
                val inset = streetW * 0.65f
                val insetY = streetWY * 0.65f
                val innerLeft = x0 + inset
                val innerTop = y0 + insetY
                val innerW = (blockPx - inset * 2f).coerceAtLeast(8f)
                val innerH = (blockPx - insetY * 2f).coerceAtLeast(8f)

                val alleyVariant = (h1 shr 3) and 0x3
                val midAlleyY = innerTop + innerH * (0.46f + ((h1 shr 5) and 0x3) * 0.03f)
                val midAlleyX = innerLeft + innerW * (0.48f + ((h1 shr 7) and 0x3) * 0.03f)

                drawHudAlleySegment(
                    drawScope = drawScope,
                    start = Offset(x0, midAlleyY),
                    end = Offset(if (alleyVariant == 3) midAlleyX else x1, midAlleyY),
                    widthPx = alleyStroke,
                    alpha = alleyAlpha,
                    isCulDeSac = alleyVariant == 3
                )
                if (alleyVariant != 2) {
                    drawHudAlleySegment(
                        drawScope = drawScope,
                        start = Offset(midAlleyX, y0),
                        end = Offset(midAlleyX, if (alleyVariant == 1) midAlleyY else y1),
                        widthPx = alleyStroke,
                        alpha = alleyAlpha,
                        isCulDeSac = alleyVariant == 1
                    )
                }

                // 3. Geometric HUD Houses / Buildings (شکل خانه‌ها به صورت ترسیم هندسی)
                if (houseAlpha > 0.04f && blockPx >= 30f) {
                    drawBlockHudHouses(
                        drawScope = drawScope,
                        cellHash = h1,
                        innerLeft = innerLeft,
                        innerTop = innerTop,
                        innerW = innerW,
                        innerH = innerH,
                        midAlleyX = midAlleyX,
                        midAlleyY = midAlleyY,
                        alleyGap = alleyStroke * 1.45f,
                        alpha = houseAlpha,
                        zoomLevel = zoomLevel
                    )
                }
            }
        }
    }

    fun drawHudVehicleRadarOverlay(
        drawScope: DrawScope,
        pin: Offset,
        zoomLevel: Float,
        worldPx: Double,
        lat: Double
    ) {
        if (zoomLevel < 14.2f) return

        val metersPerPx = (156543.03392 * cos(Math.toRadians(lat))) / 2.0.pow(zoomLevel.toDouble())
        val w = drawScope.size.width

        listOf(50.0 to 0.35f, 120.0 to 0.20f).forEach { (meters, alpha) ->
            val rPx = (meters / metersPerPx).toFloat()
            if (rPx in 22f..(w * 0.48f)) {
                drawScope.drawCircle(
                    color = ElectricCyan.copy(alpha = alpha),
                    radius = rPx,
                    center = pin,
                    style = Stroke(width = 1.4f, pathEffect = radarDashEffect)
                )
            }
        }

        val tickInner = 18f
        val tickOuter = 28f
        drawScope.drawLine(ElectricCyan.copy(alpha = 0.6f), Offset(pin.x - tickOuter, pin.y), Offset(pin.x - tickInner, pin.y), 1.6f)
        drawScope.drawLine(ElectricCyan.copy(alpha = 0.6f), Offset(pin.x + tickInner, pin.y), Offset(pin.x + tickOuter, pin.y), 1.6f)
        drawScope.drawLine(ElectricCyan.copy(alpha = 0.6f), Offset(pin.x, pin.y - tickOuter), Offset(pin.x, pin.y - tickInner), 1.6f)
        drawScope.drawLine(ElectricCyan.copy(alpha = 0.6f), Offset(pin.x, pin.y + tickInner), Offset(pin.x, pin.y + tickOuter), 1.6f)
    }

    private fun drawHudRoadSegment(
        drawScope: DrawScope,
        start: Offset,
        end: Offset,
        widthPx: Float,
        isPrimary: Boolean,
        alpha: Float,
        drawCenterline: Boolean
    ) {
        val edgeColor = if (isPrimary) {
            AmberFlasher.copy(alpha = 0.42f * alpha)
        } else {
            ElectricCyan.copy(alpha = 0.28f * alpha)
        }
        drawScope.drawLine(
            color = edgeColor,
            start = start,
            end = end,
            strokeWidth = widthPx + 2.2f,
            cap = StrokeCap.Square
        )
        drawScope.drawLine(
            color = Color(0xFF0A1424).copy(alpha = 0.92f * alpha),
            start = start,
            end = end,
            strokeWidth = (widthPx - 1.2f).coerceAtLeast(1f),
            cap = StrokeCap.Square
        )
        if (drawCenterline && widthPx >= 5f) {
            drawScope.drawLine(
                color = (if (isPrimary) AmberFlasher else ElectricCyan).copy(alpha = 0.50f * alpha),
                start = start,
                end = end,
                strokeWidth = 1.2f,
                pathEffect = laneDashEffect
            )
        }
    }

    private fun drawHudAlleySegment(
        drawScope: DrawScope,
        start: Offset,
        end: Offset,
        widthPx: Float,
        alpha: Float,
        isCulDeSac: Boolean
    ) {
        drawScope.drawLine(
            color = ElectricCyan.copy(alpha = 0.24f * alpha),
            start = start,
            end = end,
            strokeWidth = widthPx + 1.4f,
            cap = StrokeCap.Round
        )
        drawScope.drawLine(
            color = Color(0xFF0B182C).copy(alpha = 0.9f * alpha),
            start = start,
            end = end,
            strokeWidth = (widthPx - 0.8f).coerceAtLeast(0.8f),
            cap = StrokeCap.Round
        )
        if (widthPx >= 2.8f) {
            drawScope.drawLine(
                color = ElectricCyan.copy(alpha = 0.35f * alpha),
                start = start,
                end = end,
                strokeWidth = 0.9f,
                pathEffect = alleyDashEffect
            )
        }
        if (isCulDeSac) {
            val turnaroundR = (widthPx * 1.15f).coerceIn(2.5f, 10f)
            drawScope.drawCircle(
                color = Color(0xFF0B182C).copy(alpha = 0.9f * alpha),
                radius = turnaroundR,
                center = end
            )
            drawScope.drawCircle(
                color = ElectricCyan.copy(alpha = 0.38f * alpha),
                radius = turnaroundR,
                center = end,
                style = Stroke(width = 1.1f)
            )
        }
    }

    private fun drawBlockHudHouses(
        drawScope: DrawScope,
        cellHash: Int,
        innerLeft: Float,
        innerTop: Float,
        innerW: Float,
        innerH: Float,
        midAlleyX: Float,
        midAlleyY: Float,
        alleyGap: Float,
        alpha: Float,
        zoomLevel: Float
    ) {
        val halfGap = alleyGap * 0.5f
        val quadrants = listOf(
            Quad(innerLeft, innerTop, (midAlleyX - halfGap - innerLeft).coerceAtLeast(4f), (midAlleyY - halfGap - innerTop).coerceAtLeast(4f)),
            Quad(midAlleyX + halfGap, innerTop, (innerLeft + innerW - (midAlleyX + halfGap)).coerceAtLeast(4f), (midAlleyY - halfGap - innerTop).coerceAtLeast(4f)),
            Quad(innerLeft, midAlleyY + halfGap, (midAlleyX - halfGap - innerLeft).coerceAtLeast(4f), (innerTop + innerH - (midAlleyY + halfGap)).coerceAtLeast(4f)),
            Quad(midAlleyX + halfGap, midAlleyY + halfGap, (innerLeft + innerW - (midAlleyX + halfGap)).coerceAtLeast(4f), (innerTop + innerH - (midAlleyY + halfGap)).coerceAtLeast(4f))
        )

        val cols = if (zoomLevel >= 17.5f) 3 else 2
        val rows = 2

        quadrants.forEachIndexed { qIdx, q ->
            if (q.w < 10f || q.h < 10f) return@forEachIndexed
            val pad = (minOf(q.w, q.h) * 0.08f).coerceIn(1.5f, 6f)
            val cellW = q.w / cols
            val cellH = q.h / rows

            for (c in 0 until cols) {
                for (r in 0 until rows) {
                    val lotHash = cellHash xor ((qIdx * 31 + c * 17 + r * 13) * 0x9E3779B1.toInt())
                    if ((lotHash and 0x7) == 0) continue

                    val lx = q.x + c * cellW + pad
                    val ly = q.y + r * cellH + pad
                    val lw = (cellW - pad * 2f).coerceAtLeast(4f)
                    val lh = (cellH - pad * 2f).coerceAtLeast(4f)

                    drawGeometricHudHouse(
                        drawScope = drawScope,
                        left = lx,
                        top = ly,
                        width = lw,
                        height = lh,
                        lotHash = lotHash,
                        alpha = alpha,
                        zoomLevel = zoomLevel,
                        preferVillageTint = false
                    )
                }
            }
        }
    }

    /**
     * Draws an unmistakable geometric HUD house shape (شکل هندسی خانه با سقف شیروانی، حیاط مرکزی یا پلان ال‌شکل).
     */
    private fun drawGeometricHudHouse(
        drawScope: DrawScope,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        lotHash: Int,
        alpha: Float,
        zoomLevel: Float,
        preferVillageTint: Boolean
    ) {
        val shapeType = abs(lotHash shr 3) % 4
        val baseAccent = if (preferVillageTint) EmeraldEngine else ElectricCyan
        val fillColor = baseAccent.copy(alpha = (if (preferVillageTint) 0.13f else 0.09f) * alpha)
        val strokeColor = when {
            preferVillageTint -> EmeraldEngine.copy(alpha = 0.68f * alpha)
            (lotHash and 0x10) != 0 -> ElectricCyan.copy(alpha = 0.60f * alpha)
            else -> Color(0xFF94A3B8).copy(alpha = 0.54f * alpha)
        }
        val strokeW = if (zoomLevel >= 17.5f) 1.55f else 1.25f

        when (shapeType) {
            0, 1 -> {
                // Classic Geometric Pitched-Roof House Silhouette (خانه پنج‌ضلعی با سقف شیروانی)
                val roofY = top + height * 0.36f
                val midX = left + width * 0.5f
                val housePath = Path().apply {
                    moveTo(midX, top)
                    lineTo(left + width, roofY)
                    lineTo(left + width, top + height)
                    lineTo(left, top + height)
                    lineTo(left, roofY)
                    close()
                }
                drawScope.drawPath(housePath, fillColor)
                drawScope.drawPath(housePath, strokeColor, style = Stroke(width = strokeW, join = StrokeJoin.Miter))

                // Eave line & subtle geometric doorway at base
                if (width >= 10f && height >= 10f) {
                    drawScope.drawLine(
                        color = strokeColor.copy(alpha = 0.42f * alpha),
                        start = Offset(left + 1.5f, roofY),
                        end = Offset(left + width - 1.5f, roofY),
                        strokeWidth = 0.9f
                    )
                    if (zoomLevel >= 15.5f && width >= 14f) {
                        val doorW = (width * 0.24f).coerceIn(2.5f, 10f)
                        val doorH = (height * 0.28f).coerceIn(3f, 12f)
                        drawScope.drawRect(
                            color = AmberFlasher.copy(alpha = 0.52f * alpha),
                            topLeft = Offset(midX - doorW * 0.5f, top + height - doorH),
                            size = Size(doorW, doorH),
                            style = Stroke(width = 1.0f)
                        )
                    }
                }
            }
            2 -> {
                // L-Shaped Geometric House with Ridge Accent
                val wingW = width * 0.54f
                val wingH = height * 0.50f
                val path = Path().apply {
                    moveTo(left, top)
                    lineTo(left + width, top)
                    lineTo(left + width, top + wingH)
                    lineTo(left + wingW, top + wingH)
                    lineTo(left + wingW, top + height)
                    lineTo(left, top + height)
                    close()
                }
                drawScope.drawPath(path, fillColor)
                drawScope.drawPath(path, strokeColor, style = Stroke(width = strokeW, join = StrokeJoin.Miter))

                if (zoomLevel >= 16.0f && width >= 14f) {
                    drawScope.drawLine(
                        color = strokeColor.copy(alpha = 0.45f * alpha),
                        start = Offset(left + wingW * 0.5f, top + wingH * 0.5f),
                        end = Offset(left + width - 2f, top + wingH * 0.5f),
                        strokeWidth = 0.9f
                    )
                }
            }
            else -> {
                // Traditional Courtyard House Compound (خانه حیاط‌دار هندسی با بام شیروانی)
                drawScope.drawRect(
                    color = fillColor,
                    topLeft = Offset(left, top),
                    size = Size(width, height)
                )
                drawScope.drawRect(
                    color = strokeColor,
                    topLeft = Offset(left, top),
                    size = Size(width, height),
                    style = Stroke(width = strokeW)
                )
                if (width > 12f && height > 12f) {
                    val courtX = left + width * 0.26f
                    val courtY = top + height * 0.34f
                    val courtW = width * 0.48f
                    val courtH = height * 0.44f
                    drawScope.drawRect(
                        color = CockpitObsidian.copy(alpha = 0.85f * alpha),
                        topLeft = Offset(courtX, courtY),
                        size = Size(courtW, courtH)
                    )
                    drawScope.drawRect(
                        color = strokeColor.copy(alpha = 0.48f * alpha),
                        topLeft = Offset(courtX, courtY),
                        size = Size(courtW, courtH),
                        style = Stroke(width = 0.95f)
                    )
                }
            }
        }

        if (zoomLevel >= 18.0f && width >= 18f) {
            val tick = 3.5f
            drawScope.drawLine(
                color = AmberFlasher.copy(alpha = 0.55f * alpha),
                start = Offset(left, top),
                end = Offset(left + tick, top + tick),
                strokeWidth = 1f
            )
        }
    }

    private data class Quad(val x: Float, val y: Float, val w: Float, val h: Float)

    private fun cellHash(gx: Long, gy: Long): Int {
        var h = (gx * 73856093L) xor (gy * 19349663L)
        h = (h xor (h ushr 16)) * 0x45d9f3bL
        h = h xor (h ushr 16)
        return h.toInt()
    }

    private fun placeHash(lat: Double, lon: Double, name: String): Int {
        val la = (lat * 10000.0).toLong()
        val lo = (lon * 10000.0).toLong()
        var h = (la * 73856093L) xor (lo * 19349663L) xor (name.hashCode().toLong() * 83492791L)
        h = (h xor (h ushr 16)) * 0x45d9f3bL
        h = h xor (h ushr 16)
        return h.toInt()
    }

    private fun lonToNormX(lon: Double): Double = (lon + 180.0) / 360.0

    private fun latToNormY(lat: Double): Double {
        val rad = Math.toRadians(lat.coerceIn(-85.05112878, 85.05112878))
        return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0
    }
}
