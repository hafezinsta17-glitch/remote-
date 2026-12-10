package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GpsTrackPoint
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitObsidian
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldEngine
import com.example.ui.theme.IceWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

private data class OfflineCity(
    val nameFa: String,
    val lat: Double,
    val lon: Double,
    val isMajor: Boolean = false
)

private val IranBorderOutline: List<Pair<Double, Double>> = listOf(
    39.78 to 44.62, 39.42 to 45.40, 38.90 to 46.50, 39.45 to 47.90,
    38.45 to 48.88, 37.45 to 49.45, 36.88 to 50.65, 36.68 to 52.35,
    36.88 to 53.98, 37.35 to 54.02, 37.98 to 55.90, 37.75 to 57.30,
    36.70 to 59.50, 36.15 to 61.15, 35.15 to 61.12, 34.05 to 60.52,
    32.60 to 60.85, 31.10 to 61.85, 29.85 to 60.85, 27.30 to 62.75,
    25.12 to 61.48, 25.30 to 59.50, 25.80 to 57.35, 26.65 to 57.05,
    27.18 to 56.28, 26.55 to 54.85, 27.25 to 52.70, 27.85 to 51.90,
    28.98 to 50.83, 30.08 to 50.10, 30.00 to 48.55, 30.95 to 47.95,
    32.45 to 47.35, 33.85 to 45.45, 34.80 to 45.75, 35.95 to 45.95,
    37.15 to 44.80, 38.55 to 44.30, 39.78 to 44.62
)

private val CaspianCoastline: List<Pair<Double, Double>> = listOf(
    38.45 to 48.88, 37.45 to 49.45, 36.88 to 50.65, 36.68 to 52.35,
    36.88 to 53.98, 37.40 to 53.90, 38.90 to 53.50, 40.00 to 52.95,
    40.50 to 50.10, 39.60 to 49.40, 38.45 to 48.88
)

private val PersianGulfCoast: List<Pair<Double, Double>> = listOf(
    30.00 to 48.55, 30.08 to 50.10, 28.98 to 50.83, 27.85 to 51.90,
    27.25 to 52.70, 26.55 to 54.85, 27.18 to 56.28, 26.65 to 57.05,
    25.80 to 57.35, 25.30 to 59.50, 25.12 to 61.48, 24.40 to 61.48,
    24.40 to 56.40, 25.25 to 55.20, 24.45 to 53.50, 25.30 to 51.40,
    26.35 to 50.15, 28.90 to 48.35, 30.00 to 48.55
)

private val MajorHighways: List<List<Pair<Double, Double>>> = listOf(
    // Tehran -> Tabriz
    listOf(35.69 to 51.39, 35.84 to 50.99, 36.27 to 50.00, 36.67 to 48.48, 38.08 to 46.29),
    // Tehran -> Mashhad
    listOf(35.69 to 51.39, 35.57 to 53.39, 36.42 to 54.98, 36.21 to 57.68, 36.29 to 59.60),
    // Tehran -> Isfahan -> Shiraz
    listOf(35.69 to 51.39, 34.64 to 50.88, 33.98 to 51.44, 32.65 to 51.67, 29.59 to 52.58),
    // Tehran -> Rasht
    listOf(35.69 to 51.39, 36.27 to 50.00, 37.28 to 49.58),
    // Tehran -> Sari
    listOf(35.69 to 51.39, 36.46 to 52.35, 36.56 to 53.06),
    // Qom -> Arak -> Ahvaz
    listOf(34.64 to 50.88, 34.09 to 49.69, 33.49 to 48.35, 31.32 to 48.67),
    // Isfahan -> Yazd -> Kerman -> Bandar Abbas
    listOf(32.65 to 51.67, 31.90 to 54.37, 30.28 to 57.08, 27.18 to 56.28),
    // Qazvin -> Hamedan -> Kermanshah
    listOf(36.27 to 50.00, 34.80 to 48.51, 34.31 to 47.06)
)

private val OfflineIranCities: List<OfflineCity> = listOf(
    OfflineCity("تهران", 35.6892, 51.3890, isMajor = true),
    OfflineCity("کرج", 35.8400, 50.9391),
    OfflineCity("اصفهان", 32.6539, 51.6660, isMajor = true),
    OfflineCity("شیراز", 29.5926, 52.5836, isMajor = true),
    OfflineCity("مشهد", 36.2972, 59.6067, isMajor = true),
    OfflineCity("تبریز", 38.0962, 46.2738, isMajor = true),
    OfflineCity("اهواز", 31.3183, 48.6706, isMajor = true),
    OfflineCity("قم", 34.6416, 50.8746),
    OfflineCity("رشت", 37.2808, 49.5832),
    OfflineCity("ساری", 36.5633, 53.0601),
    OfflineCity("کرمان", 30.2839, 57.0834),
    OfflineCity("یزد", 31.8974, 54.3569),
    OfflineCity("بندرعباس", 27.1832, 56.2666),
    OfflineCity("همدان", 34.7989, 48.5150),
    OfflineCity("ارومیه", 37.5527, 45.0761),
    OfflineCity("زنجان", 36.6736, 48.4787),
    OfflineCity("قزوین", 36.2688, 50.0041),
    OfflineCity("سمنان", 35.5769, 53.3920),
    OfflineCity("اراک", 34.0954, 49.7013),
    OfflineCity("سنندج", 35.3219, 46.9862),
    OfflineCity("کرمانشاه", 34.3142, 47.0650)
)

@Composable
fun OfflineMapCanvas(
    points: List<GpsTrackPoint>,
    selectedPoint: GpsTrackPoint?,
    onSelectPoint: (GpsTrackPoint) -> Unit,
    modifier: Modifier = Modifier
) {
    // Default center on Iran (Tehran region) when no point has arrived yet
    val targetLat = selectedPoint?.latitude ?: 35.6892
    val targetLon = selectedPoint?.longitude ?: 51.3890

    var centerLat by remember { mutableDoubleStateOf(targetLat) }
    var centerLon by remember { mutableDoubleStateOf(targetLon) }
    var zoomLevel by remember { mutableFloatStateOf(if (selectedPoint != null) 13.5f else 5.3f) }

    LaunchedEffect(selectedPoint?.id) {
        if (selectedPoint != null) {
            centerLat = selectedPoint.latitude
            centerLon = selectedPoint.longitude
            if (zoomLevel < 10f) zoomLevel = 13.5f
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "map_pin_pulse")
    val pinPulse by pulseTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pin_pulse"
    )

    val labelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#CBD5E1")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }
    val gridPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#64748B")
            textSize = 22f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.LEFT
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF070C16))
            .border(1.dp, CockpitOutline, RoundedCornerShape(22.dp))
            .semantics {
                contentDescription = if (selectedPoint != null) {
                    "نقشه آفلاین با موقعیت خودرو در عرض ${selectedPoint.latitude} و طول ${selectedPoint.longitude}"
                } else {
                    "نقشه آفلاین ایران"
                }
            }
            .testTag("offline_map_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newZoom = (zoomLevel + (ln(zoom.toDouble()) / ln(2.0)).toFloat())
                            .coerceIn(4.2f, 17.5f)
                        zoomLevel = newZoom

                        val worldPx = 256.0 * 2.0.pow(zoomLevel.toDouble())
                        val dLon = (-pan.x / worldPx) * 360.0
                        val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.2)
                        val dLat = (pan.y / worldPx) * 360.0 * cosLat

                        centerLat = (centerLat + dLat).coerceIn(-80.0, 80.0)
                        centerLon = (centerLon + dLon).coerceIn(-180.0, 180.0)
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val worldPx = 256.0 * 2.0.pow(zoomLevel.toDouble())
            val centerNormX = lonToNormX(centerLon)
            val centerNormY = latToNormY(centerLat)

            fun project(lat: Double, lon: Double): Offset {
                val dx = (lonToNormX(lon) - centerNormX) * worldPx
                val dy = (latToNormY(lat) - centerNormY) * worldPx
                return Offset((cx + dx).toFloat(), (cy + dy).toFloat())
            }

            // 1. Subtle deep-space cartographic gradient background
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF0D1729), Color(0xFF060A12)),
                    center = Offset(cx, cy),
                    radius = maxOf(w, h) * 0.75f
                )
            )

            // 2. Adaptive Lat/Lon Graticule Grid
            val gridStepDeg = when {
                zoomLevel < 5.5f -> 5.0
                zoomLevel < 7.2f -> 2.0
                zoomLevel < 9.0f -> 0.5
                zoomLevel < 11.2f -> 0.1
                zoomLevel < 13.5f -> 0.02
                zoomLevel < 15.5f -> 0.005
                else -> 0.001
            }

            val halfLonSpan = ((w / 2.0) / worldPx) * 360.0
            val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.2)
            val halfLatSpan = ((h / 2.0) / worldPx) * 360.0 * cosLat

            val minLon = floor((centerLon - halfLonSpan) / gridStepDeg) * gridStepDeg
            val maxLon = ceil((centerLon + halfLonSpan) / gridStepDeg) * gridStepDeg
            val minLat = floor((centerLat - halfLatSpan) / gridStepDeg) * gridStepDeg
            val maxLat = ceil((centerLat + halfLatSpan) / gridStepDeg) * gridStepDeg

            var lonLine = minLon
            var guard = 0
            while (lonLine <= maxLon && guard < 40) {
                val px = project(centerLat, lonLine).x
                if (px in -10f..(w + 10f)) {
                    drawLine(
                        color = Color(0xFF1A2842),
                        start = Offset(px, 0f),
                        end = Offset(px, h),
                        strokeWidth = 1f
                    )
                    if (px in 32f..(w - 70f)) {
                        val fmt = if (gridStepDeg >= 1.0) "%.0f°E" else if (gridStepDeg >= 0.05) "%.2f°" else "%.3f°"
                        drawContext.canvas.nativeCanvas.drawText(
                            String.format(java.util.Locale.US, fmt, lonLine),
                            px + 4f,
                            h - 14f,
                            gridPaint
                        )
                    }
                }
                lonLine += gridStepDeg
                guard++
            }

            var latLine = minLat
            guard = 0
            while (latLine <= maxLat && guard < 40) {
                val py = project(latLine, centerLon).y
                if (py in -10f..(h + 10f)) {
                    drawLine(
                        color = Color(0xFF1A2842),
                        start = Offset(0f, py),
                        end = Offset(w, py),
                        strokeWidth = 1f
                    )
                    if (py in 30f..(h - 40f)) {
                        val fmt = if (gridStepDeg >= 1.0) "%.0f°N" else if (gridStepDeg >= 0.05) "%.2f°" else "%.3f°"
                        drawContext.canvas.nativeCanvas.drawText(
                            String.format(java.util.Locale.US, fmt, latLine),
                            10f,
                            py - 6f,
                            gridPaint
                        )
                    }
                }
                latLine += gridStepDeg
                guard++
            }

            // 3. Offline Water Bodies (Caspian Sea & Persian Gulf)
            drawGeoPolygon(CaspianCoastline, ::project, Color(0xFF0A223D), Color(0xFF1A4670))
            drawGeoPolygon(PersianGulfCoast, ::project, Color(0xFF0A223D), Color(0xFF1A4670))

            // 4. Iran National Border & Terrain Fill
            drawGeoPolygon(
                coords = IranBorderOutline,
                project = ::project,
                fillColor = Color(0xFF121D30).copy(alpha = 0.72f),
                strokeColor = ElectricCyan.copy(alpha = 0.38f),
                strokeWidth = 2.2f
            )

            // 5. Major Highway Corridors
            MajorHighways.forEach { route ->
                val path = Path()
                route.forEachIndexed { idx, (lat, lon) ->
                    val pt = project(lat, lon)
                    if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = path,
                    color = AmberFlasher.copy(alpha = 0.28f),
                    style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // 6. Offline City Markers & Persian Labels
            OfflineIranCities.forEach { city ->
                if (city.isMajor || zoomLevel >= 5.2f) {
                    val pt = project(city.lat, city.lon)
                    if (pt.x in -40f..(w + 40f) && pt.y in -40f..(h + 40f)) {
                        drawCircle(
                            color = Color(0xFF94A3B8),
                            radius = if (city.isMajor) 4.5f else 3.2f,
                            center = pt
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            city.nameFa,
                            pt.x,
                            pt.y - 10f,
                            labelPaint
                        )
                    }
                }
            }

            // 7. Tracked Route Polyline & Waypoints (chronological)
            val orderedPoints = points.sortedBy { it.timestampMillis }
            if (orderedPoints.size >= 2) {
                val trailPath = Path()
                orderedPoints.forEachIndexed { idx, p ->
                    val pt = project(p.latitude, p.longitude)
                    if (idx == 0) trailPath.moveTo(pt.x, pt.y) else trailPath.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = trailPath,
                    color = ElectricCyan.copy(alpha = 0.85f),
                    style = Stroke(
                        width = 4.5f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    )
                )
            }

            orderedPoints.forEach { p ->
                val pt = project(p.latitude, p.longitude)
                val isSelected = selectedPoint?.id == p.id
                if (!isSelected) {
                    drawCircle(
                        color = ElectricCyan.copy(alpha = 0.75f),
                        radius = 7f,
                        center = pt
                    )
                    drawCircle(
                        color = CockpitObsidian,
                        radius = 3f,
                        center = pt
                    )
                }
            }

            // 8. Active Vehicle Pulsing Pin
            if (selectedPoint != null) {
                val pin = project(selectedPoint.latitude, selectedPoint.longitude)
                val pulseRadius = 18f * pinPulse
                val pulseAlpha = (1.6f - pinPulse).coerceIn(0f, 0.7f)

                drawCircle(
                    color = EmeraldEngine.copy(alpha = pulseAlpha * 0.45f),
                    radius = pulseRadius * 1.4f,
                    center = pin
                )
                drawCircle(
                    color = EmeraldEngine.copy(alpha = pulseAlpha),
                    radius = pulseRadius,
                    center = pin,
                    style = Stroke(width = 2.5f)
                )
                drawCircle(
                    color = EmeraldEngine,
                    radius = 11f,
                    center = pin
                )
                drawCircle(
                    color = IceWhite,
                    radius = 4.5f,
                    center = pin
                )
            }

            // 9. Scale Bar (bottom-right)
            val metersPerPx = (156543.03392 * cos(Math.toRadians(centerLat))) / 2.0.pow(zoomLevel.toDouble())
            val targetMeters = metersPerPx * (w * 0.22)
            val niceMeters = niceScaleMeters(targetMeters)
            val barWidthPx = (niceMeters / metersPerPx).toFloat().coerceIn(40f, w * 0.4f)
            val barStartX = w - 24f - barWidthPx
            val barEndX = w - 24f
            val barY = h - 38f

            drawLine(IceWhite, Offset(barStartX, barY), Offset(barEndX, barY), strokeWidth = 3f)
            drawLine(IceWhite, Offset(barStartX, barY - 7f), Offset(barStartX, barY + 3f), strokeWidth = 3f)
            drawLine(IceWhite, Offset(barEndX, barY - 7f), Offset(barEndX, barY + 3f), strokeWidth = 3f)

            val scaleLabel = if (niceMeters >= 1000.0) {
                "${(niceMeters / 1000.0).roundToInt()} km"
            } else {
                "${niceMeters.roundToInt()} m"
            }
            drawContext.canvas.nativeCanvas.drawText(
                scaleLabel,
                (barStartX + barEndX) / 2f,
                barY - 12f,
                labelPaint.apply { textSize = 22f }
            )
            labelPaint.textSize = 26f
        }

        // Top-right badge: Offline mode indicator
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            color = CockpitCard.copy(alpha = 0.88f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, CockpitOutline)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "نقشه آفلاین",
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldEngine
                )
                if (selectedPoint != null) {
                    Text(
                        text = String.format(
                            java.util.Locale.US,
                            "%.5f, %.5f",
                            selectedPoint.latitude,
                            selectedPoint.longitude
                        ),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = IceWhite
                    )
                }
            }
        }

        // Zoom & Re-center Controls
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MapControlButton(
                icon = Icons.Filled.Add,
                contentDescription = "بزرگ‌نمایی نقشه",
                onClick = { zoomLevel = (zoomLevel + 1.1f).coerceAtMost(17.5f) },
                testTag = "map_zoom_in"
            )
            MapControlButton(
                icon = Icons.Filled.Remove,
                contentDescription = "کوچک‌نمایی نقشه",
                onClick = { zoomLevel = (zoomLevel - 1.1f).coerceAtLeast(4.2f) },
                testTag = "map_zoom_out"
            )
            MapControlButton(
                icon = Icons.Filled.MyLocation,
                contentDescription = "مرکز نقشه روی خودرو",
                onClick = {
                    if (selectedPoint != null) {
                        centerLat = selectedPoint.latitude
                        centerLon = selectedPoint.longitude
                        if (zoomLevel < 11f) zoomLevel = 13.5f
                    } else {
                        centerLat = 32.5
                        centerLon = 53.5
                        zoomLevel = 5.0f
                    }
                },
                testTag = "map_recenter"
            )
        }
    }
}

@Composable
private fun MapControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CockpitCard.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, CockpitOutline)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = ElectricCyan,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun DrawScope.drawGeoPolygon(
    coords: List<Pair<Double, Double>>,
    project: (Double, Double) -> Offset,
    fillColor: Color,
    strokeColor: Color,
    strokeWidth: Float = 1.6f
) {
    if (coords.isEmpty()) return
    val path = Path()
    coords.forEachIndexed { idx, (lat, lon) ->
        val pt = project(lat, lon)
        if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
    }
    path.close()
    drawPath(path = path, color = fillColor)
    drawPath(path = path, color = strokeColor, style = Stroke(width = strokeWidth))
}

private fun lonToNormX(lon: Double): Double = (lon + 180.0) / 360.0

private fun latToNormY(lat: Double): Double {
    val rad = Math.toRadians(lat.coerceIn(-85.05112878, 85.05112878))
    return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0
}

private fun niceScaleMeters(targetMeters: Double): Double {
    val candidates = doubleArrayOf(
        50.0, 100.0, 200.0, 500.0,
        1000.0, 2000.0, 5000.0, 10000.0, 20000.0, 50000.0,
        100000.0, 200000.0, 500000.0, 1000000.0
    )
    return candidates.minByOrNull { kotlin.math.abs(it - targetMeters) } ?: 1000.0
}
