package com.example.ui.components

import android.graphics.Paint
import android.graphics.RectF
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OfflineIranGazetteer
import com.example.data.OfflineIranRoads
import com.example.data.OfflinePlace
import com.example.data.PlaceTier
import com.example.model.GpsTrackPoint
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitObsidian
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldEngine
import com.example.ui.theme.IceWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

@Composable
fun OfflineMapCanvas(
    points: List<GpsTrackPoint>,
    selectedPoint: GpsTrackPoint?,
    onSelectPoint: (GpsTrackPoint) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val places by produceState(initialValue = OfflineIranGazetteer.fallbackCapitals, context) {
        value = withContext(Dispatchers.IO) { OfflineIranGazetteer.load(context) }
    }
    val downloadedRoads by produceState(initialValue = emptyList(), context) {
        value = withContext(Dispatchers.IO) { OfflineIranRoads.load(context) }
    }

    val targetLat = selectedPoint?.latitude ?: 35.6892
    val targetLon = selectedPoint?.longitude ?: 51.3890

    var centerLat by remember { mutableDoubleStateOf(targetLat) }
    var centerLon by remember { mutableDoubleStateOf(targetLon) }
    var zoomLevel by remember { mutableFloatStateOf(if (selectedPoint != null) 18.2f else 5.3f) }
    var showSearchDialog by remember { mutableStateOf(false) }

    LaunchedEffect(selectedPoint?.id) {
        if (selectedPoint != null) {
            centerLat = selectedPoint.latitude
            centerLon = selectedPoint.longitude
            if (zoomLevel < 16.5f) zoomLevel = 18.2f
        }
    }

    val nearestAnchor = remember(selectedPoint?.id, centerLat, centerLon, zoomLevel, places) {
        val queryLat = selectedPoint?.latitude ?: centerLat
        val queryLon = selectedPoint?.longitude ?: centerLon
        if (selectedPoint != null || zoomLevel >= 6.4f) {
            OfflineIranGazetteer.findNearestPlace(queryLat, queryLon, places)
        } else {
            null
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

    val provincePaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#F1F5F9")
            textSize = 27f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }
    val countyPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#CBD5E1")
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
    }
    val districtPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#FDE68A")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
    }
    val villagePaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#6EE7B7")
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
    }
    val gridPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#64748B")
            textSize = 21f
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
                    "نقشه آفلاین ایران با پوشش شهرها، روستاها و نقشه هندسی خانه‌ها"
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
                            .coerceIn(4.2f, 20.5f)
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

            // 1. Deep-space cartographic backdrop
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
                zoomLevel < 8.8f -> 0.5
                zoomLevel < 10.8f -> 0.1
                zoomLevel < 13.0f -> 0.02
                zoomLevel < 15.2f -> 0.005
                zoomLevel < 17.5f -> 0.001
                else -> 0.00025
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
                    drawLine(Color(0xFF1A2842), Offset(px, 0f), Offset(px, h), strokeWidth = 1f)
                    if (px in 32f..(w - 75f)) {
                        val fmt = when {
                            gridStepDeg >= 1.0 -> "%.0f°E"
                            gridStepDeg >= 0.05 -> "%.2f°"
                            gridStepDeg >= 0.001 -> "%.3f°"
                            else -> "%.4f°"
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            String.format(Locale.US, fmt, lonLine),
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
                    drawLine(Color(0xFF1A2842), Offset(0f, py), Offset(w, py), strokeWidth = 1f)
                    if (py in 32f..(h - 42f)) {
                        val fmt = when {
                            gridStepDeg >= 1.0 -> "%.0f°N"
                            gridStepDeg >= 0.05 -> "%.2f°"
                            gridStepDeg >= 0.001 -> "%.3f°"
                            else -> "%.4f°"
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            String.format(Locale.US, fmt, latLine),
                            10f,
                            py - 6f,
                            gridPaint
                        )
                    }
                }
                latLine += gridStepDeg
                guard++
            }

            // 3. Offline Seas & Lakes
            drawGeoPolygon(IranCartographyVectors.CaspianCoastline, ::project, Color(0xFF0A223D), Color(0xFF1A4670))
            drawGeoPolygon(IranCartographyVectors.PersianGulfCoast, ::project, Color(0xFF0A223D), Color(0xFF1A4670))

            // 4. National Border & Landmass
            drawGeoPolygon(
                coords = IranCartographyVectors.IranBorderOutline,
                project = ::project,
                fillColor = Color(0xFF121D30).copy(alpha = 0.72f),
                strokeColor = ElectricCyan.copy(alpha = 0.40f),
                strokeWidth = 2.2f
            )
            drawGeoPolygon(IranCartographyVectors.LakeUrmiaPolygon, ::project, Color(0xFF0B2746), Color(0xFF215A8E), 1.3f)
            drawGeoPolygon(IranCartographyVectors.QeshmIslandPolygon, ::project, Color(0xFF16243B), ElectricCyan.copy(alpha = 0.3f), 1.2f)

            // 5. National Highways, Downloaded Iran Roads & Rural Corridors (always visible)
            val viewMinLat = centerLat - halfLatSpan * 1.25
            val viewMaxLat = centerLat + halfLatSpan * 1.25
            val viewMinLon = centerLon - halfLonSpan * 1.25
            val viewMaxLon = centerLon + halfLonSpan * 1.25

            val primaryRoadWidth = (2.6f + (zoomLevel - 5.0f) * 0.30f).coerceIn(2.6f, 7.0f)
            val regionalRoadWidth = (1.6f + (zoomLevel - 5.0f) * 0.22f).coerceIn(1.6f, 5.0f)

            val maxRoadTier = when {
                zoomLevel < 6.0f -> 1
                zoomLevel < 7.2f -> 2
                else -> 3
            }
            val visibleRoads = OfflineIranRoads.visibleRoads(
                roads = downloadedRoads,
                minLat = viewMinLat,
                maxLat = viewMaxLat,
                minLon = viewMinLon,
                maxLon = viewMaxLon,
                maxTier = maxRoadTier
            )
            visibleRoads.forEach { seg ->
                when (seg.tier) {
                    1 -> {
                        drawRoadPolyline(seg.points, ::project, AmberFlasher.copy(alpha = 0.16f), primaryRoadWidth + 2.2f)
                        drawRoadPolyline(seg.points, ::project, AmberFlasher.copy(alpha = 0.45f), primaryRoadWidth)
                    }
                    2 -> {
                        drawRoadPolyline(seg.points, ::project, ElectricCyan.copy(alpha = 0.32f), regionalRoadWidth)
                    }
                    else -> {
                        drawRoadPolyline(seg.points, ::project, Color(0xFF64748B).copy(alpha = 0.34f), regionalRoadWidth * 0.8f)
                    }
                }
            }

            IranCartographyVectors.RegionalRoads.forEach { route ->
                drawRoadPolyline(route, ::project, ElectricCyan.copy(alpha = 0.24f), regionalRoadWidth)
            }
            IranCartographyVectors.PrimaryHighways.forEach { route ->
                drawRoadPolyline(route, ::project, AmberFlasher.copy(alpha = 0.38f), primaryRoadWidth)
            }

            // 6. Multi-Tier Offline Gazetteer (Cities, Districts & Downloaded Villages / روستاها)
            val maxTierLevel = when {
                zoomLevel < 6.0f -> 1
                zoomLevel < 7.8f -> 2
                zoomLevel < 9.6f -> 3
                else -> 4
            }

            val visibleCandidates = OfflineIranGazetteer.visiblePlaces(
                places = places,
                minLat = viewMinLat,
                maxLat = viewMaxLat,
                minLon = viewMinLon,
                maxLon = viewMaxLon,
                maxTierLevel = maxTierLevel
            ).sortedBy { it.tier.level }

            OfflineStreetHudRenderer.drawLocalRoadNetwork(
                drawScope = this,
                centerLat = centerLat,
                centerLon = centerLon,
                zoomLevel = zoomLevel,
                worldPx = worldPx,
                places = visibleCandidates,
                project = ::project
            )

            // 5b. Geometric Village Maps (نقشه هندسی روستاها) & HUD Streets, Alleys & Houses
            OfflineStreetHudRenderer.drawVillageHudMaps(
                drawScope = this,
                zoomLevel = zoomLevel,
                worldPx = worldPx,
                visiblePlaces = visibleCandidates,
                project = ::project
            )

            OfflineStreetHudRenderer.drawHudStreetsAlleysAndHouses(
                drawScope = this,
                centerLat = centerLat,
                centerLon = centerLon,
                zoomLevel = zoomLevel,
                worldPx = worldPx,
                hasActivePoint = selectedPoint != null,
                activeLat = selectedPoint?.latitude ?: centerLat,
                activeLon = selectedPoint?.longitude ?: centerLon
            )

            val placedLabelRects = ArrayList<RectF>(48)
            visibleCandidates.forEach { place ->
                val pt = project(place.lat, place.lon)
                if (pt.x !in -20f..(w + 20f) || pt.y !in -20f..(h + 20f)) return@forEach

                val (dotColor, dotRadius, paint) = when (place.tier) {
                    PlaceTier.PROVINCE_CAPITAL -> Triple(ElectricCyan, 5.2f, provincePaint)
                    PlaceTier.COUNTY_CENTER -> Triple(Color(0xFFCBD5E1), 3.6f, countyPaint)
                    PlaceTier.DISTRICT_CENTER -> Triple(AmberFlasher.copy(alpha = 0.90f), 2.8f, districtPaint)
                    PlaceTier.VILLAGE -> Triple(EmeraldEngine.copy(alpha = 0.92f), 2.6f, villagePaint)
                }

                drawCircle(color = dotColor, radius = dotRadius, center = pt)
                if (place.tier == PlaceTier.PROVINCE_CAPITAL) {
                    drawCircle(color = CockpitObsidian, radius = 2.0f, center = pt)
                }

                val textWidth = paint.measureText(place.nameFa)
                val halfW = textWidth / 2f + 8f
                val topY = pt.y - 10f - paint.textSize
                val bottomY = pt.y - 4f
                val candidateRect = RectF(pt.x - halfW, topY, pt.x + halfW, bottomY)

                val avoidsTopHud = candidateRect.top > 54f || (candidateRect.right < w * 0.72f && candidateRect.top > 48f)
                val avoidsRightControls = candidateRect.right < w - 68f || candidateRect.top > 180f
                if (avoidsTopHud && avoidsRightControls) {
                    val collides = placedLabelRects.any { RectF.intersects(it, candidateRect) }
                    if (!collides) {
                        placedLabelRects.add(candidateRect)
                        drawContext.canvas.nativeCanvas.drawText(place.nameFa, pt.x, pt.y - 10f, paint)
                    }
                }
            }

            // 7. Tracked Route Polyline & Waypoints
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
                if (selectedPoint?.id != p.id) {
                    drawCircle(color = ElectricCyan.copy(alpha = 0.75f), radius = 7f, center = pt)
                    drawCircle(color = CockpitObsidian, radius = 3f, center = pt)
                }
            }

            // 8. Active Vehicle Pulsing Pin & HUD Radar Overlay
            if (selectedPoint != null) {
                val pin = project(selectedPoint.latitude, selectedPoint.longitude)
                OfflineStreetHudRenderer.drawHudVehicleRadarOverlay(
                    drawScope = this,
                    pin = pin,
                    zoomLevel = zoomLevel,
                    worldPx = worldPx,
                    lat = selectedPoint.latitude
                )
                val pulseRadius = 18f * pinPulse
                val pulseAlpha = (1.6f - pinPulse).coerceIn(0f, 0.7f)

                drawCircle(color = EmeraldEngine.copy(alpha = pulseAlpha * 0.45f), radius = pulseRadius * 1.4f, center = pin)
                drawCircle(color = EmeraldEngine.copy(alpha = pulseAlpha), radius = pulseRadius, center = pin, style = Stroke(width = 2.5f))
                drawCircle(color = EmeraldEngine, radius = 11f, center = pin)
                drawCircle(color = IceWhite, radius = 4.5f, center = pin)
            }

            // 9. Adaptive Metric Scale Bar
            val metersPerPx = (156543.03392 * cos(Math.toRadians(centerLat))) / 2.0.pow(zoomLevel.toDouble())
            val niceMeters = niceScaleMeters(metersPerPx * (w * 0.22))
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
                countyPaint.apply { textSize = 21f }
            )
            countyPaint.textSize = 23f
        }

        // Top-Start HUD: Offline Status + Nearest District / County Reverse-Geocoded Label
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            color = CockpitCard.copy(alpha = 0.90f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CockpitOutline)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val hudStatusLabel = when {
                    zoomLevel >= 14.6f -> "حالت HUD • روستا، کوچه و خانه‌ها"
                    zoomLevel >= 12.6f -> "حالت HUD • شبکه جاده و روستا"
                    zoomLevel >= 9.6f -> "نقشه آفلاین • شهرها و روستاها"
                    else -> "نقشه آفلاین ایران"
                }
                val hudStatusColor = when {
                    zoomLevel >= 14.6f -> ElectricCyan
                    zoomLevel >= 9.6f -> AmberFlasher
                    else -> EmeraldEngine
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = hudStatusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = hudStatusColor
                    )
                    Text(
                        text = String.format(Locale.US, "%.1fx", zoomLevel),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = EmeraldEngine
                    )
                    if (selectedPoint != null) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.4f, %.4f",
                                selectedPoint.latitude,
                                selectedPoint.longitude
                            ),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = IceWhite
                        )
                    }
                }
                if (nearestAnchor != null) {
                    Text(
                        text = nearestAnchor.formatPersianLocation(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Bottom-Start Quick HUD Max Zoom Pill (only for jumping straight into HUD house/village mode)
        if (zoomLevel < 16.5f) {
            Surface(
                onClick = {
                    if (selectedPoint != null) {
                        centerLat = selectedPoint.latitude
                        centerLon = selectedPoint.longitude
                    }
                    zoomLevel = 19.2f
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = 26.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("map_zoom_hud_pill"),
                shape = RoundedCornerShape(50),
                color = CockpitCard.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.CenterFocusStrong,
                        contentDescription = "حداکثر زوم HUD کوچه و خانه",
                        tint = ElectricCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "حداکثر زوم HUD",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }
            }
        }

        // Search, Max HUD Zoom, Zoom & Re-center Controls
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MapControlButton(
                icon = Icons.Filled.Search,
                contentDescription = "جستجوی آفلاین شهر و روستا",
                onClick = { showSearchDialog = true },
                testTag = "map_search_button",
                tint = AmberFlasher
            )
            MapControlButton(
                icon = Icons.Filled.CenterFocusStrong,
                contentDescription = "حداکثر زوم و نمای HUD خانه و کوچه",
                onClick = {
                    if (selectedPoint != null) {
                        centerLat = selectedPoint.latitude
                        centerLon = selectedPoint.longitude
                    }
                    zoomLevel = 19.5f
                },
                testTag = "map_max_zoom",
                tint = EmeraldEngine
            )
            MapControlButton(
                icon = Icons.Filled.Add,
                contentDescription = "بزرگ‌نمایی نقشه",
                onClick = { zoomLevel = (zoomLevel + 1.4f).coerceAtMost(20.5f) },
                testTag = "map_zoom_in"
            )
            MapControlButton(
                icon = Icons.Filled.Remove,
                contentDescription = "کوچک‌نمایی نقشه",
                onClick = { zoomLevel = (zoomLevel - 1.4f).coerceAtLeast(4.2f) },
                testTag = "map_zoom_out"
            )
            MapControlButton(
                icon = Icons.Filled.MyLocation,
                contentDescription = "مرکز نقشه روی خودرو",
                onClick = {
                    if (selectedPoint != null) {
                        centerLat = selectedPoint.latitude
                        centerLon = selectedPoint.longitude
                        if (zoomLevel < 16.5f) zoomLevel = 18.2f
                    } else {
                        centerLat = 32.5
                        centerLon = 53.5
                        zoomLevel = 5.3f
                    }
                },
                testTag = "map_recenter"
            )
        }
    }

    if (showSearchDialog) {
        OfflinePlaceSearchDialog(
            places = places,
            onDismiss = { showSearchDialog = false },
            onPlaceSelected = { place ->
                centerLat = place.lat
                centerLon = place.lon
                zoomLevel = when (place.tier) {
                    PlaceTier.PROVINCE_CAPITAL -> 10.5f
                    PlaceTier.COUNTY_CENTER -> 12.8f
                    PlaceTier.DISTRICT_CENTER -> 15.6f
                    PlaceTier.VILLAGE -> 16.4f
                }
                showSearchDialog = false
            }
        )
    }
}

@Composable
private fun OfflinePlaceSearchDialog(
    places: List<OfflinePlace>,
    onDismiss: () -> Unit,
    onPlaceSelected: (OfflinePlace) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val results = remember(query, places) {
        OfflineIranGazetteer.searchPlaces(query, places, limit = 30)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CockpitSurface,
        titleContentColor = MaterialTheme.colorScheme.onBackground,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text("جستجوی آفلاین شهرها و روستاها")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("map_search_input"),
                    singleLine = true,
                    placeholder = {
                        Text("نام شهر، بخش یا روستا (مثلاً ماسوله، ابیانه، کندوان)")
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = CockpitOutline,
                        focusedContainerColor = CockpitObsidian,
                        unfocusedContainerColor = CockpitObsidian
                    )
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (results.isEmpty()) {
                        item {
                            Text(
                                text = "شهر یا روستایی با این نام در پایگاه آفلاین یافت نشد.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    } else {
                        items(results) { place ->
                            val badgeColor = when (place.tier) {
                                PlaceTier.PROVINCE_CAPITAL -> ElectricCyan
                                PlaceTier.COUNTY_CENTER -> EmeraldEngine
                                PlaceTier.DISTRICT_CENTER -> AmberFlasher
                                PlaceTier.VILLAGE -> Color(0xFF6EE7B7)
                            }
                            Surface(
                                onClick = { onPlaceSelected(place) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize(),
                                shape = RoundedCornerShape(12.dp),
                                color = CockpitCard,
                                border = BorderStroke(1.dp, CockpitOutline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = place.nameFa,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = place.regionFa,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        color = badgeColor.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            text = place.tier.labelFa,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("بستن", color = ElectricCyan)
            }
        }
    )
}

@Composable
private fun MapControlButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = ElectricCyan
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
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun DrawScope.drawRoadPolyline(
    coords: List<Pair<Double, Double>>,
    project: (Double, Double) -> Offset,
    color: Color,
    strokeWidth: Float
) {
    if (coords.size < 2) return
    val path = Path()
    coords.forEachIndexed { idx, (lat, lon) ->
        val pt = project(lat, lon)
        if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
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
        5.0, 10.0, 20.0, 50.0, 100.0, 200.0, 500.0,
        1000.0, 2000.0, 5000.0, 10000.0, 20000.0, 50000.0,
        100000.0, 200000.0, 500000.0, 1000000.0
    )
    return candidates.minByOrNull { abs(it - targetMeters) } ?: 1000.0
}
