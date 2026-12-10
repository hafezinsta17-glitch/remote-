package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CarActionType
import com.example.model.CarVisualState
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.AmberFlasherBright
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitObsidian
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

private val TurntableAnglesRes = intArrayOf(
    R.drawable.peugeot_405_angle_000_front_1796904746544,       // 0: 0° Front
    R.drawable.peugeot_405_windshield_closed_1796904493548,   // 1: 45° Front-Left 3/4
    R.drawable.peugeot_405_angle_090_left_1796904749327,        // 2: 90° Left Side
    R.drawable.peugeot_405_angle_135_rear_left_1796904888802,   // 3: 135° Rear-Left 3/4
    R.drawable.peugeot_405_angle_180_rear_1796904786725,        // 4: 180° Rear
    R.drawable.peugeot_405_angle_225_rear_right_1796904854530,  // 5: 225° Rear-Right 3/4
    R.drawable.peugeot_405_angle_270_right_1796904790225,       // 6: 270° Right Side
    R.drawable.peugeot_405_angle_315_front_right_1796904854258  // 7: 315° Front-Right 3/4
)

private fun normalizeAngle360(deg: Float): Float {
    val mod = deg % 360f
    return if (mod < 0f) mod + 360f else mod
}

private fun shortestAngularDelta(fromDeg: Float, toDeg: Float): Float {
    val diff = normalizeAngle360(toDeg) - normalizeAngle360(fromDeg)
    return when {
        diff > 180f -> diff - 360f
        diff < -180f -> diff + 360f
        else -> diff
    }
}

@Composable
fun ModernInteractiveCar(
    carState: CarVisualState,
    onZoneTap: (CarActionType) -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val touchSlop = LocalViewConfiguration.current.touchSlop

    // Continuous 360° turntable angle around the showroom X-drag axis (45° = iconic front-left 3/4)
    val angleAnimatable = remember { Animatable(45f) }
    var autoSpinEnabled by remember { mutableStateOf(false) }
    var isUserDragging by remember { mutableStateOf(false) }
    var hasUserInteracted by remember { mutableStateOf(false) }

    // Smoothly return to 45° hero angle when doors or trunk animate open
    LaunchedEffect(carState.doorsOpen, carState.trunkOpen) {
        if (carState.doorsOpen || carState.trunkOpen) {
            autoSpinEnabled = false
            val delta = shortestAngularDelta(angleAnimatable.value, 45f)
            if (abs(delta) > 1.5f) {
                angleAnimatable.animateTo(
                    targetValue = angleAnimatable.value + delta,
                    animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    // Smooth continuous auto-spin when 360° showroom spin is active
    LaunchedEffect(autoSpinEnabled, isUserDragging) {
        if (autoSpinEnabled && !isUserDragging) {
            var lastNanos = 0L
            while (autoSpinEnabled && !isUserDragging) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        coroutineScope.launch {
                            angleAnimatable.snapTo(angleAnimatable.value + dtSec * 38f)
                        }
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }

    val currentAngleDeg = angleAnimatable.value
    val normalizedAngle = normalizeAngle360(currentAngleDeg)
    val stepFloat = normalizedAngle / 45f
    val lowerIndex = floor(stepFloat).toInt() % TurntableAnglesRes.size
    val upperIndex = (lowerIndex + 1) % TurntableAnglesRes.size
    val rawFraction = stepFloat - floor(stepFloat)
    val blendT = rawFraction * rawFraction * (3f - 2f * rawFraction)

    // Doors/trunk overlays fade smoothly out if user spins away from the 45° hero pose
    val distanceFromHero45 = abs(shortestAngularDelta(normalizedAngle, 45f))
    val hero45Weight = (1f - (distanceFromHero45 / 24f)).coerceIn(0f, 1f)

    val doorOpenProgress by animateFloatAsState(
        targetValue = if (carState.doorsOpen) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "door_open_progress"
    )

    val trunkOpenProgress by animateFloatAsState(
        targetValue = if (carState.trunkOpen) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "trunk_open_progress"
    )

    val engineGlowProgress by animateFloatAsState(
        targetValue = if (carState.engineRunning) 1f else 0f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "engine_glow_progress"
    )

    val flasherIntensity by animateFloatAsState(
        targetValue = if (carState.flasherLightOn) 1f else 0f,
        animationSpec = tween(durationMillis = 90),
        label = "flasher_intensity"
    )

    val auraColor by animateColorAsState(
        targetValue = when {
            carState.flasherLightOn -> AmberFlasher
            carState.engineRunning -> EmeraldEngine
            !carState.doorsLocked -> ElectricCyan
            else -> CrimsonLock.copy(alpha = 0.5f)
        },
        animationSpec = tween(durationMillis = 260),
        label = "aura_color"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "vehicle_idle_405_slx")
    val enginePulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "engine_pulse"
    )

    val engineVibration by infiniteTransition.animateFloat(
        initialValue = -1.1f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 75, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "engine_vibration"
    )

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val fitByWidth = maxWidth / 4f * 3f <= maxHeight
        val stageModifier = if (fitByWidth) {
            Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .aspectRatio(4f / 3f)
        } else {
            Modifier
                .aspectRatio(4f / 3f, matchHeightConstraintsFirst = true)
        }

        Box(
            modifier = stageModifier
                .clipToBounds()
                .semantics {
                    contentDescription =
                        "نمای ۳۶۰ درجه پژو ۴۰۵ SLX ایرانیزه در زاویه ${normalizedAngle.roundToInt()} درجه: ${carState.reactionBadgeText}"
                }
                .pointerInput(carState.doorsLocked, carState.engineRunning) {
                    val degreesPerPx = 320f / size.width.coerceAtLeast(1)
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downPos = down.position
                        var totalDragX = 0f
                        var isHorizontalDrag = false
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)

                        coroutineScope.launch {
                            angleAnimatable.stop()
                        }

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break

                            if (!change.pressed) {
                                if (isHorizontalDrag) {
                                    isUserDragging = false
                                    val velocityX = velocityTracker.calculateVelocity().x
                                    val angularVelocity = -velocityX * degreesPerPx
                                    if (abs(angularVelocity) > 25f) {
                                        coroutineScope.launch {
                                            angleAnimatable.animateDecay(
                                                initialVelocity = angularVelocity,
                                                animationSpec = exponentialDecay(frictionMultiplier = 2.6f)
                                            )
                                        }
                                    }
                                } else {
                                    // Tap gesture triggers interactive vehicle zones
                                    val relX = downPos.x / size.width
                                    val relY = downPos.y / size.height
                                    when {
                                        relX < 0.45f && relY > 0.35f -> onZoneTap(
                                            if (carState.engineRunning) CarActionType.ENGINE_STOP
                                            else CarActionType.ENGINE_START
                                        )
                                        relX > 0.72f && relY < 0.55f -> onZoneTap(CarActionType.TRUNK_OPEN)
                                        else -> onZoneTap(
                                            if (carState.doorsLocked) CarActionType.UNLOCK
                                            else CarActionType.LOCK
                                        )
                                    }
                                }
                                break
                            }

                            val delta = change.position - change.previousPosition
                            totalDragX += delta.x
                            velocityTracker.addPosition(change.uptimeMillis, change.position)

                            if (!isHorizontalDrag && abs(totalDragX) > touchSlop) {
                                isHorizontalDrag = true
                                isUserDragging = true
                                hasUserInteracted = true
                                autoSpinEnabled = false
                            }

                            if (isHorizontalDrag && delta.x != 0f) {
                                change.consume()
                                val deltaDeg = -delta.x * degreesPerPx
                                coroutineScope.launch {
                                    angleAnimatable.snapTo(angleAnimatable.value + deltaDeg)
                                }
                            }
                        }
                    }
                }
        ) {
            val vibY = if (carState.engineRunning) engineVibration else 0f
            val subtle3dTiltLower = -blendT * 9f
            val subtle3dTiltUpper = (1f - blendT) * 9f
            val subtleScale = 1f - sin(blendT * PI.toFloat()) * 0.024f

            // 360° Turntable Peugeot 405 SLX Stage
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = vibY }
            ) {
                // Lower keyframe angle
                Image(
                    painter = painterResource(id = TurntableAnglesRes[lowerIndex]),
                    contentDescription = "پژو ۴۰۵ SLX ایرانیزه با رینگ خرچنگی، استیکر رکاب پژو اسپرت، برچسب شیشه و پلاک ۷۳ د ۱۷۵ ایران ۹۴",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = 1f - blendT
                            cameraDistance = 18f * density
                            rotationY = subtle3dTiltLower
                            scaleX = subtleScale
                            scaleY = subtleScale
                        }
                )

                // Upper keyframe angle for continuous crossfade across all 8 angles
                if (blendT > 0.005f) {
                    Image(
                        painter = painterResource(id = TurntableAnglesRes[upperIndex]),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = blendT
                                cameraDistance = 18f * density
                                rotationY = subtle3dTiltUpper
                                scaleX = subtleScale
                                scaleY = subtleScale
                            }
                    )
                }

                // Doors open overlay aligned at 45° hero angle
                val effectiveDoorAlpha = doorOpenProgress * hero45Weight
                if (effectiveDoorAlpha > 0.01f) {
                    Image(
                        painter = painterResource(id = R.drawable.peugeot_405_windshield_doors_open_1796904517934),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = effectiveDoorAlpha
                                cameraDistance = 18f * density
                                rotationY = shortestAngularDelta(45f, normalizedAngle) * 0.25f
                            }
                    )
                }

                // Trunk open overlay aligned at 45° hero angle
                val effectiveTrunkAlpha = trunkOpenProgress * hero45Weight
                if (effectiveTrunkAlpha > 0.01f) {
                    Image(
                        painter = painterResource(id = R.drawable.peugeot_405_windshield_trunk_open_1796904518829),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = effectiveTrunkAlpha
                                cameraDistance = 18f * density
                                rotationY = shortestAngularDelta(45f, normalizedAngle) * 0.25f
                            }
                            .let { mod ->
                                if (effectiveDoorAlpha > 0.05f) {
                                    mod.graphicsLayer {
                                        clip = true
                                        shape = GenericShape { size, _ ->
                                            moveTo(size.width * 0.648f, size.height * 0.310f)
                                            lineTo(size.width * 0.652f, size.height * 0.190f)
                                            lineTo(size.width * 0.908f, size.height * 0.190f)
                                            lineTo(size.width * 0.908f, size.height * 0.278f)
                                            lineTo(size.width * 0.715f, size.height * 0.310f)
                                            close()
                                        }
                                    }
                                } else {
                                    mod
                                }
                            }
                    )
                }

                // Angle-aware lighting & telemetry canvas
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Ground aura adapts cleanly around the full 360° turntable
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                auraColor.copy(alpha = 0.24f),
                                auraColor.copy(alpha = 0.07f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.50f, h * 0.75f),
                            radius = w * 0.44f * (if (carState.engineRunning) enginePulse else 1f)
                        ),
                        topLeft = Offset(w * 0.06f, h * 0.58f),
                        size = Size(w * 0.88f, h * 0.34f),
                        blendMode = BlendMode.Screen
                    )

                    val angleRad = normalizedAngle * PI.toFloat() / 180f
                    val frontFacingFactor = ((cos(angleRad) + 0.35f) / 1.35f).coerceIn(0f, 1f)
                    val rearFacingFactor = ((-cos(angleRad) + 0.35f) / 1.35f).coerceIn(0f, 1f)

                    val beamAlpha = (engineGlowProgress * 0.50f) +
                        (if (!carState.doorsLocked) 0.18f else 0f) +
                        (flasherIntensity * 0.25f)

                    if (beamAlpha > 0.02f && frontFacingFactor > 0.05f) {
                        drawDynamicFrontHeadlights(
                            w = w,
                            h = h,
                            angleRad = angleRad,
                            alpha = (beamAlpha * frontFacingFactor).coerceAtMost(0.75f),
                            fogIntensity = engineGlowProgress * frontFacingFactor
                        )
                    }

                    if (engineGlowProgress > 0.02f && hero45Weight > 0.2f) {
                        drawEngineHoodTelemetry(
                            hoodCenter = Offset(w * 0.255f, h * 0.445f),
                            w = w,
                            glow = engineGlowProgress * hero45Weight,
                            pulse = enginePulse
                        )
                    }

                    if (flasherIntensity > 0.02f) {
                        drawDynamicAmberFlashers(
                            w = w,
                            h = h,
                            angleRad = angleRad,
                            intensity = flasherIntensity,
                            frontWeight = frontFacingFactor,
                            rearWeight = rearFacingFactor
                        )
                    }

                    if ((engineGlowProgress > 0.05f || !carState.doorsLocked) && rearFacingFactor > 0.25f) {
                        drawDynamicTaillights(
                            w = w,
                            h = h,
                            angleRad = angleRad,
                            intensity = ((engineGlowProgress * 0.65f) + 0.35f) * rearFacingFactor
                        )
                    }
                }
            }

            // Seamless fixed showroom vignette around viewport perimeter
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawStudioEdgeVignette(size.width, size.height)
            }

            // Compact 360° Turntable Control Bar (top corners of stage)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        hasUserInteracted = true
                        autoSpinEnabled = !autoSpinEnabled
                    },
                    shape = RoundedCornerShape(50),
                    color = if (autoSpinEnabled) {
                        ElectricCyan.copy(alpha = 0.20f)
                    } else {
                        CockpitCard.copy(alpha = 0.78f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (autoSpinEnabled) ElectricCyan else CockpitOutline.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("car_360_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Autorenew,
                            contentDescription = "چرخش خودکار ۳۶۰ درجه خودرو",
                            tint = if (autoSpinEnabled) ElectricCyan else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (autoSpinEnabled) "چرخش فعال" else "۳۶۰°",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (autoSpinEnabled) ElectricCyan else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!hasUserInteracted && !autoSpinEnabled) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CockpitCard.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, CockpitOutline.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "برای چرخش بکشید",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (distanceFromHero45 > 6f && !autoSpinEnabled) {
                        Surface(
                            onClick = {
                                coroutineScope.launch {
                                    val delta = shortestAngularDelta(angleAnimatable.value, 45f)
                                    angleAnimatable.animateTo(
                                        targetValue = angleAnimatable.value + delta,
                                        animationSpec = tween(420, easing = FastOutSlowInEasing)
                                    )
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = CockpitCard.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, CockpitOutline.copy(alpha = 0.85f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("car_360_reset")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RotateLeft,
                                    contentDescription = "بازگشت به نمای اصلی",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = "${normalizedAngle.roundToInt()}°",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = ElectricCyan
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CockpitCard.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, CockpitOutline.copy(alpha = 0.65f))
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = "${normalizedAngle.roundToInt()}°",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = ElectricCyan,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawStudioEdgeVignette(w: Float, h: Float) {
    drawRect(
        brush = Brush.verticalGradient(
            0.0f to CockpitObsidian,
            0.10f to Color.Transparent,
            0.88f to Color.Transparent,
            1.0f to CockpitObsidian
        ),
        size = Size(w, h)
    )
    drawRect(
        brush = Brush.horizontalGradient(
            0.0f to CockpitObsidian,
            0.07f to Color.Transparent,
            0.93f to Color.Transparent,
            1.0f to CockpitObsidian
        ),
        size = Size(w, h)
    )
}

private fun DrawScope.drawDynamicFrontHeadlights(
    w: Float,
    h: Float,
    angleRad: Float,
    alpha: Float,
    fogIntensity: Float
) {
    // Project front left/right lamps horizontally based on turntable azimuth
    val noseCenterX = 0.50f - 0.34f * sin(angleRad)
    val lateralSpan = 0.145f * cos(angleRad).coerceAtLeast(0.15f)
    val leftLamp = Offset(w * (noseCenterX - lateralSpan), h * 0.525f)
    val rightLamp = Offset(w * (noseCenterX + lateralSpan), h * 0.525f)

    val beamShiftX = -0.22f * sin(angleRad)
    val leftTarget = Offset((leftLamp.x + w * beamShiftX).coerceIn(0f, w), h * 0.88f)
    val rightTarget = Offset((rightLamp.x + w * beamShiftX).coerceIn(0f, w), h * 0.90f)

    listOf(leftLamp to leftTarget, rightLamp to rightTarget).forEach { (lamp, target) ->
        val cone = Path().apply {
            moveTo(lamp.x - w * 0.018f, lamp.y)
            lineTo(target.x - w * 0.08f, target.y)
            lineTo(target.x + w * 0.08f, target.y)
            lineTo(lamp.x + w * 0.018f, lamp.y + h * 0.015f)
            close()
        }
        drawPath(
            path = cone,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFEF9C3).copy(alpha = alpha * 0.72f),
                    Color(0xFFFDE68A).copy(alpha = alpha * 0.20f),
                    Color.Transparent
                ),
                start = lamp,
                end = target
            ),
            blendMode = BlendMode.Screen
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = alpha),
                    Color(0xFFFEF08A).copy(alpha = alpha * 0.45f),
                    Color.Transparent
                ),
                center = lamp,
                radius = w * 0.072f
            ),
            radius = w * 0.072f,
            center = lamp,
            blendMode = BlendMode.Screen
        )
    }

    if (fogIntensity > 0.02f) {
        val fogLeft = Offset(w * (noseCenterX - lateralSpan * 0.95f), h * 0.675f)
        val fogRight = Offset(w * (noseCenterX + lateralSpan * 0.95f), h * 0.675f)
        listOf(fogLeft, fogRight).forEach { pos ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.88f * fogIntensity),
                        Color(0xFFE0F2FE).copy(alpha = 0.42f * fogIntensity),
                        Color.Transparent
                    ),
                    center = pos,
                    radius = w * 0.044f
                ),
                radius = w * 0.044f,
                center = pos,
                blendMode = BlendMode.Screen
            )
        }
    }
}

private fun DrawScope.drawDynamicTaillights(
    w: Float,
    h: Float,
    angleRad: Float,
    intensity: Float
) {
    val tailCenterX = 0.50f + 0.34f * sin(angleRad)
    val lateralSpan = 0.145f * (-cos(angleRad)).coerceAtLeast(0.15f)
    val leftTail = Offset(w * (tailCenterX - lateralSpan), h * 0.485f)
    val rightTail = Offset(w * (tailCenterX + lateralSpan), h * 0.485f)

    listOf(leftTail, rightTail).forEach { pos ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFF4D4D).copy(alpha = 0.82f * intensity),
                    CrimsonLock.copy(alpha = 0.35f * intensity),
                    Color.Transparent
                ),
                center = pos,
                radius = w * 0.068f
            ),
            radius = w * 0.068f,
            center = pos,
            blendMode = BlendMode.Screen
        )
    }
}

private fun DrawScope.drawEngineHoodTelemetry(
    hoodCenter: Offset,
    w: Float,
    glow: Float,
    pulse: Float
) {
    val radius = w * 0.14f * pulse
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                EmeraldEngine.copy(alpha = 0.38f * glow),
                ElectricCyan.copy(alpha = 0.16f * glow),
                Color.Transparent
            ),
            center = hoodCenter,
            radius = radius
        ),
        radius = radius,
        center = hoodCenter,
        blendMode = BlendMode.Screen
    )
    drawCircle(
        color = EmeraldEngine.copy(alpha = 0.46f * glow),
        radius = w * 0.046f,
        center = hoodCenter,
        style = Stroke(width = 2.2f)
    )
}

private fun DrawScope.drawDynamicAmberFlashers(
    w: Float,
    h: Float,
    angleRad: Float,
    intensity: Float,
    frontWeight: Float,
    rearWeight: Float
) {
    val flares = mutableListOf<Pair<Offset, Float>>()

    if (frontWeight > 0.08f) {
        val noseCenterX = 0.50f - 0.34f * sin(angleRad)
        val span = 0.165f * cos(angleRad).coerceAtLeast(0.18f)
        flares += Offset(w * (noseCenterX - span), h * 0.525f) to (w * 0.074f * frontWeight)
        flares += Offset(w * (noseCenterX + span), h * 0.525f) to (w * 0.074f * frontWeight)
    }
    if (rearWeight > 0.08f) {
        val tailCenterX = 0.50f + 0.34f * sin(angleRad)
        val span = 0.165f * (-cos(angleRad)).coerceAtLeast(0.18f)
        flares += Offset(w * (tailCenterX - span), h * 0.500f) to (w * 0.070f * rearWeight)
        flares += Offset(w * (tailCenterX + span), h * 0.500f) to (w * 0.070f * rearWeight)
    }

    flares.forEach { (pos, radius) ->
        if (radius > 1f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF8E1).copy(alpha = 0.95f * intensity),
                        AmberFlasherBright.copy(alpha = 0.74f * intensity),
                        AmberFlasher.copy(alpha = 0.30f * intensity),
                        Color.Transparent
                    ),
                    center = pos,
                    radius = radius
                ),
                radius = radius,
                center = pos,
                blendMode = BlendMode.Screen
            )
        }
    }
}
