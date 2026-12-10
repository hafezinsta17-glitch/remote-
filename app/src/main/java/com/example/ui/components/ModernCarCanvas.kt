package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CarActionType
import com.example.model.CarVisualState
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.AmberFlasherBright
import com.example.ui.theme.CockpitObsidian
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldEngine

@Composable
fun ModernInteractiveCar(
    carState: CarVisualState,
    onZoneTap: (CarActionType) -> Unit,
    modifier: Modifier = Modifier
) {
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
                    contentDescription = "نمای سه‌رخ جلو پژو ۴۰۵ SLX ایرانیزه با رینگ خرچنگی: ${carState.reactionBadgeText}"
                }
                .pointerInput(carState.doorsLocked, carState.engineRunning) {
                    detectTapGestures { offset ->
                        val relX = offset.x / size.width
                        val relY = offset.y / size.height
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
                }
        ) {
            val vibY = if (carState.engineRunning) engineVibration else 0f

            // Authentic Iranianized Peugeot 405 SLX with Kharchangi rims (3 pixel-locked states)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = vibY }
            ) {
                Image(
                    painter = painterResource(id = R.drawable.peugeot_405_windshield_closed_1796904493548),
                    contentDescription = "پژو ۴۰۵ SLX ایرانیزه با رینگ خرچنگی، استیکر رکاب پژو اسپرت، برچسب شیشه و پلاک ۷۳ د ۱۷۵ ایران ۹۴",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                if (doorOpenProgress > 0.01f) {
                    Image(
                        painter = painterResource(id = R.drawable.peugeot_405_windshield_doors_open_1796904517934),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = doorOpenProgress }
                    )
                }

                if (trunkOpenProgress > 0.01f) {
                    Image(
                        painter = painterResource(id = R.drawable.peugeot_405_windshield_trunk_open_1796904518829),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = trunkOpenProgress }
                            .let { mod ->
                                if (doorOpenProgress > 0.05f) {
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

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                auraColor.copy(alpha = 0.22f),
                                auraColor.copy(alpha = 0.06f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.48f, h * 0.74f),
                            radius = w * 0.43f * (if (carState.engineRunning) enginePulse else 1f)
                        ),
                        topLeft = Offset(w * 0.05f, h * 0.58f),
                        size = Size(w * 0.86f, h * 0.32f),
                        blendMode = BlendMode.Screen
                    )

                    val beamAlpha = (engineGlowProgress * 0.50f) +
                        (if (!carState.doorsLocked) 0.18f else 0f) +
                        (flasherIntensity * 0.25f)
                    if (beamAlpha > 0.02f) {
                        draw405HeadlightsAndFogLamps(
                            w = w,
                            h = h,
                            alpha = beamAlpha.coerceAtMost(0.75f),
                            fogIntensity = engineGlowProgress
                        )
                    }

                    if (engineGlowProgress > 0.02f) {
                        drawEngineHoodTelemetry(
                            hoodCenter = Offset(w * 0.255f, h * 0.445f),
                            w = w,
                            glow = engineGlowProgress,
                            pulse = enginePulse
                        )
                    }

                    if (flasherIntensity > 0.02f) {
                        draw405AmberFlashers(w, h, flasherIntensity)
                    }
                }
            }

            // Seamless fixed showroom vignette around viewport perimeter
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawStudioEdgeVignette(size.width, size.height)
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

private fun DrawScope.draw405HeadlightsAndFogLamps(
    w: Float,
    h: Float,
    alpha: Float,
    fogIntensity: Float
) {
    val leftLamp = Offset(w * 0.095f, h * 0.515f)
    val rightLamp = Offset(w * 0.335f, h * 0.530f)

    drawHeadlightConesAndCores(w, h, leftLamp, rightLamp, alpha)

    if (fogIntensity > 0.02f) {
        val fogPods = listOf(
            Offset(w * 0.095f, h * 0.675f) to w * 0.040f,
            Offset(w * 0.365f, h * 0.695f) to w * 0.052f
        )
        fogPods.forEach { (pos, rad) ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f * fogIntensity),
                        Color(0xFFE0F2FE).copy(alpha = 0.45f * fogIntensity),
                        Color.Transparent
                    ),
                    center = pos,
                    radius = rad
                ),
                radius = rad,
                center = pos,
                blendMode = BlendMode.Screen
            )
        }
    }
}

private fun DrawScope.drawHeadlightConesAndCores(
    w: Float,
    h: Float,
    leftLamp: Offset,
    rightLamp: Offset,
    alpha: Float
) {
    val leftCone = Path().apply {
        moveTo(leftLamp.x - w * 0.02f, leftLamp.y)
        lineTo(0f, h * 0.68f)
        lineTo(w * 0.07f, h * 0.91f)
        lineTo(leftLamp.x + w * 0.02f, leftLamp.y + h * 0.02f)
        close()
    }
    drawPath(
        path = leftCone,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFFEF9C3).copy(alpha = alpha * 0.76f),
                Color(0xFFFDE68A).copy(alpha = alpha * 0.22f),
                Color.Transparent
            ),
            start = leftLamp,
            end = Offset(0f, h * 0.84f)
        ),
        blendMode = BlendMode.Screen
    )

    val rightCone = Path().apply {
        moveTo(rightLamp.x - w * 0.03f, rightLamp.y)
        lineTo(w * 0.04f, h * 0.85f)
        lineTo(w * 0.26f, h * 0.95f)
        lineTo(rightLamp.x + w * 0.03f, rightLamp.y + h * 0.02f)
        close()
    }
    drawPath(
        path = rightCone,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFFEF9C3).copy(alpha = alpha * 0.84f),
                Color(0xFFFDE68A).copy(alpha = alpha * 0.24f),
                Color.Transparent
            ),
            start = rightLamp,
            end = Offset(w * 0.13f, h * 0.92f)
        ),
        blendMode = BlendMode.Screen
    )

    listOf(leftLamp to w * 0.068f, rightLamp to w * 0.092f).forEach { (origin, rad) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = alpha),
                    Color(0xFFFEF08A).copy(alpha = alpha * 0.48f),
                    Color.Transparent
                ),
                center = origin,
                radius = rad
            ),
            radius = rad,
            center = origin,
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

private fun DrawScope.draw405AmberFlashers(
    w: Float,
    h: Float,
    intensity: Float
) {
    val flares = listOf(
        Offset(w * 0.080f, h * 0.510f) to w * 0.072f,
        Offset(w * 0.390f, h * 0.525f) to w * 0.088f,
        Offset(w * 0.935f, h * 0.495f) to w * 0.052f
    )
    flares.forEach { (pos, radius) ->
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
