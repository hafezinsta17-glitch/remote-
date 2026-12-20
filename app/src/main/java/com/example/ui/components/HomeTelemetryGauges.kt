package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ParamHealth
import com.example.model.SsatParameterReading
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldEngine
import com.example.ui.theme.IceWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateSilver
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun HomeSpeedRpmGauges(
    speedReading: SsatParameterReading?,
    rpmReading: SsatParameterReading?,
    isConnected: Boolean,
    isPolling: Boolean,
    onOpenDiag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeColor = when {
        isConnected && isPolling -> EmeraldEngine
        isConnected -> ElectricCyan
        else -> SlateMuted
    }
    val badgeText = when {
        isConnected && isPolling -> "LIVE"
        isConnected -> "ELM327"
        else -> "اتصال دیاگ"
    }

    val desc = buildString {
        append("گیج سرعت و دور موتور. ")
        append("سرعت: ")
        append(speedReading?.let { "${it.formattedValue} کیلومتر بر ساعت" } ?: "بدون داده")
        append("، دور موتور: ")
        append(rpmReading?.let { "${it.formattedValue} دور بر دقیقه" } ?: "بدون داده")
        append(". برای اتصال به دیاگ ضربه بزنید.")
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenDiag)
            .semantics { contentDescription = desc }
            .testTag("home_telemetry_gauges"),
        shape = RoundedCornerShape(18.dp),
        color = CockpitSurface.copy(alpha = 0.94f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isConnected) badgeColor.copy(alpha = 0.55f) else CockpitOutline
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Vehicle Speed Dial (0 - 220 km/h)
                CockpitMiniDial(
                    labelFa = "سرعت خودرو",
                    unit = "km/h",
                    reading = speedReading,
                    minValue = 0f,
                    maxValue = 220f,
                    redlineStartFraction = 160f / 220f,
                    majorTicks = 11,
                    baseAccent = ElectricCyan,
                    modifier = Modifier
                        .weight(1f)
                        .height(92.dp)
                        .testTag("home_speed_gauge")
                )

                // Center Telemetry Status Bridge
                Column(
                    modifier = Modifier
                        .width(56.dp)
                        .padding(horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(badgeColor)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = if (isConnected) badgeText else "OBD2",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            color = badgeColor,
                            maxLines = 1
                        )
                    }
                    if (!isConnected) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "دیاگ",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = SlateSilver,
                            maxLines = 1
                        )
                    }
                }

                // Engine RPM Dial (0 - 7000 rpm)
                CockpitMiniDial(
                    labelFa = "دور موتور",
                    unit = "RPM",
                    reading = rpmReading,
                    minValue = 0f,
                    maxValue = 7000f,
                    redlineStartFraction = 5800f / 7000f,
                    majorTicks = 7,
                    baseAccent = EmeraldEngine,
                    modifier = Modifier
                        .weight(1f)
                        .height(92.dp)
                        .testTag("home_rpm_gauge")
                )
            }
        }
    }
}

@Composable
private fun CockpitMiniDial(
    labelFa: String,
    unit: String,
    reading: SsatParameterReading?,
    minValue: Float,
    maxValue: Float,
    redlineStartFraction: Float,
    majorTicks: Int,
    baseAccent: Color,
    modifier: Modifier = Modifier
) {
    val rawFraction = if (reading != null && maxValue > minValue) {
        ((reading.value - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)
    } else {
        0f
    }
    val fraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = tween(durationMillis = 280),
        label = "dial_fraction"
    )
    val activeColor by animateColorAsState(
        targetValue = when {
            reading == null -> SlateMuted
            reading.health == ParamHealth.CRITICAL || rawFraction >= redlineStartFraction -> CrimsonLock
            reading.health == ParamHealth.WARNING || rawFraction >= redlineStartFraction * 0.8f -> AmberFlasher
            else -> baseAccent
        },
        animationSpec = tween(220),
        label = "dial_color"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CockpitCard.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            val startAngle = 145f
            val totalSweep = 250f
            val strokeW = min(size.width, size.height) * 0.11f
            val diameter = min(size.width, size.height) - strokeW
            val center = Offset(size.width / 2f, size.height / 2f + strokeW * 0.65f)
            val radius = diameter / 2f
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(diameter, diameter)

            // Base dark track
            drawArc(
                color = CockpitOutline.copy(alpha = 0.72f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Subtle redline zone band
            val redlineStart = startAngle + totalSweep * redlineStartFraction
            val redlineSweep = totalSweep * (1f - redlineStartFraction)
            drawArc(
                color = CrimsonLock.copy(alpha = 0.35f),
                startAngle = redlineStart,
                sweepAngle = redlineSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW * 0.65f, cap = StrokeCap.Round)
            )

            // Radial tick marks
            val innerTickR = radius - strokeW * 0.95f
            val outerTickR = radius - strokeW * 0.52f
            for (i in 0..majorTicks) {
                val t = i.toFloat() / majorTicks.toFloat()
                val angleRad = (startAngle + totalSweep * t) * (PI / 180.0)
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()
                val isRed = t >= redlineStartFraction
                val isLit = reading != null && t <= fraction + 0.01f
                val tickColor = when {
                    isRed -> CrimsonLock.copy(alpha = if (isLit) 0.95f else 0.45f)
                    isLit -> activeColor.copy(alpha = 0.9f)
                    else -> SlateMuted.copy(alpha = 0.42f)
                }
                drawLine(
                    color = tickColor,
                    start = Offset(center.x + innerTickR * cosA, center.y + innerTickR * sinA),
                    end = Offset(center.x + outerTickR * cosA, center.y + outerTickR * sinA),
                    strokeWidth = if (i % 2 == 0) 2.2f else 1.4f,
                    cap = StrokeCap.Round
                )
            }

            // Active sweep arc + glowing tip dot
            if (reading != null && fraction > 0.005f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(baseAccent.copy(alpha = 0.6f), activeColor)
                    ),
                    startAngle = startAngle,
                    sweepAngle = totalSweep * fraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                val tipRad = (startAngle + totalSweep * fraction) * (PI / 180.0)
                val tipPos = Offset(
                    center.x + radius * cos(tipRad).toFloat(),
                    center.y + radius * sin(tipRad).toFloat()
                )
                drawCircle(
                    color = activeColor.copy(alpha = 0.38f),
                    radius = strokeW * 1.05f,
                    center = tipPos
                )
                drawCircle(
                    color = IceWhite,
                    radius = strokeW * 0.42f,
                    center = tipPos
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 10.dp)
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = reading?.formattedValue ?: "--",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = if (reading != null) IceWhite else SlateMuted,
                    lineHeight = 19.sp,
                    maxLines = 1
                )
                Text(
                    text = unit,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 9.sp,
                    color = if (reading != null) activeColor else SlateMuted,
                    lineHeight = 10.sp
                )
            }
            Text(
                text = labelFa,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = SlateSilver,
                maxLines = 1
            )
        }
    }
}
