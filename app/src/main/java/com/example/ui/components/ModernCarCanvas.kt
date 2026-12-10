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

    val infiniteTransition = rememberInfiniteTransition(label = "peugeot405_idle")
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
                    contentDescription = "نمای سه‌رخ جلو پژو ۴۰۵ SLX ایرانیزه: ${carState.reactionBadgeText}"
                }
                .pointerInput(carState.doorsLocked, carState.engineRunning) {
                    detectTapGestures { offset ->
                        val relX = offset.x / size.width
                        val relY = offset.y / size.height
                        when {
                            // Front hood & headlights area -> Engine Start/Stop
                            relX < 0.46f && relY > 0.35f -> onZoneTap(
                                if (carState.engineRunning) CarActionType.ENGINE_STOP
                                else CarActionType.ENGINE_START
                            )
                            // Rear trunk area (upper-right back) -> Trunk Open/Close
                            relX > 0.72f && relY < 0.55f -> onZoneTap(CarActionType.TRUNK_OPEN)
                            // Doors & cabin -> Unlock/Lock
                            else -> onZoneTap(
                                if (carState.doorsLocked) CarActionType.UNLOCK
                                else CarActionType.LOCK
                            )
                        }
                    }
                }
        ) {
            val vibY = if (carState.engineRunning) engineVibration else 0f

            // Pixel-locked car stage: all 3 state photos + calibrated lights move together on engine vibration
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = vibY }
            ) {
                // Layer 1: Closed Front 3/4 Iranianized 405 SLX with Kharchangi Rims
                Image(
                    painter = painterResource(id = R.drawable.img_car_closed),
                    contentDescription = "پژو ۴۰۵ SLX ایرانیزه با رینگ خرچنگی",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                // Layer 2: Doors Wide Open Front 3/4 Iranianized 405 SLX
                if (doorOpenProgress > 0.01f) {
                    Image(
                        painter = painterResource(id = R.drawable.img_car_doors_open),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = doorOpenProgress }
                    )
                }

                // Layer 3: Rear Trunk Open Front 3/4 Iranianized 405 SLX
                if (trunkOpenProgress > 0.01f) {
                    Image(
                        painter = painterResource(id = R.drawable.img_car_trunk_open),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = trunkOpenProgress }
                            .let { mod ->
                                // Clip trunk cleanly above open front door frame when both doors & trunk are open
                                if (doorOpenProgress > 0.05f) {
                                    mod.graphicsLayer {
                                        clip = true
                                        shape = GenericShape { size, _ ->
                                            moveTo(size.width * 0.64f, size.height * 0.25f)
                                            lineTo(size.width * 0.645f, size.height * 0.13f)
                                            lineTo(size.width * 0.915f, size.height * 0.13f)
                                            lineTo(size.width * 0.915f, size.height * 0.192f)
                                            lineTo(size.width * 0.695f, size.height * 0.222f)
                                            close()
                                        }
                                    }
                                } else {
                                    mod
                                }
                            }
                    )
                }

                // Layer 4: Calibrated SLX Crystal Headlights, Round Fog Lamps, Engine Telemetry & Mirror/Corner Flashers
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Ambient showroom floor under-car status glow
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                auraColor.copy(alpha = 0.22f),
                                auraColor.copy(alpha = 0.06f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.48f, h * 0.72f),
                            radius = w * 0.42f * (if (carState.engineRunning) enginePulse else 1f)
                        ),
                        topLeft = Offset(w * 0.06f, h * 0.56f),
                        size = Size(w * 0.84f, h * 0.32f),
                        blendMode = BlendMode.Screen
                    )

                    // Front 3/4 Crystal Headlight Beams + SLX Round Bumper Fog Lights
                    val beamAlpha = (engineGlowProgress * 0.50f) +
                        (if (!carState.doorsLocked) 0.18f else 0f) +
                        (flasherIntensity * 0.25f)
                    if (beamAlpha > 0.02f) {
                        drawSlxHeadlightsAndFogLamps(
                            w = w,
                            h = h,
                            alpha = beamAlpha.coerceAtMost(0.75f),
                            fogIntensity = engineGlowProgress
                        )
                    }

                    // Engine Bay Live Start Pulse over Front Hood
                    if (engineGlowProgress > 0.02f) {
                        drawEngineHoodTelemetry(w, h, engineGlowProgress, enginePulse)
                    }

                    // Iranianized 405 SLX Crystal Corner Blinkers & LED Side Mirror Turn Signals
                    if (flasherIntensity > 0.02f) {
                        drawSlxAmberFlashers(w, h, flasherIntensity, doorOpenProgress)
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

private fun DrawScope.drawSlxHeadlightsAndFogLamps(
    w: Float,
    h: Float,
    alpha: Float,
    fogIntensity: Float
) {
    val leftLamp = Offset(w * 0.115f, h * 0.478f)
    val rightLamp = Offset(w * 0.365f, h * 0.500f)

    // Perspective volumetric light cones shining forward-left onto the showroom floor
    val leftCone = Path().apply {
        moveTo(leftLamp.x - w * 0.02f, leftLamp.y)
        lineTo(0f, h * 0.64f)
        lineTo(w * 0.08f, h * 0.88f)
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
            end = Offset(0f, h * 0.80f)
        ),
        blendMode = BlendMode.Screen
    )

    val rightCone = Path().apply {
        moveTo(rightLamp.x - w * 0.03f, rightLamp.y)
        lineTo(w * 0.05f, h * 0.82f)
        lineTo(w * 0.28f, h * 0.94f)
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
            end = Offset(w * 0.14f, h * 0.90f)
        ),
        blendMode = BlendMode.Screen
    )

    // Bright crystal headlamp cores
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

    // Round SLX bumper fog lights (پروژکتور مه‌شکن دایره‌ای سپر SLX)
    if (fogIntensity > 0.02f) {
        val fogPods = listOf(
            Offset(w * 0.118f, h * 0.602f) to w * 0.042f,
            Offset(w * 0.375f, h * 0.630f) to w * 0.055f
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

private fun DrawScope.drawEngineHoodTelemetry(
    w: Float,
    h: Float,
    glow: Float,
    pulse: Float
) {
    val hoodCenter = Offset(w * 0.275f, h * 0.425f)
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

private fun DrawScope.drawSlxAmberFlashers(
    w: Float,
    h: Float,
    intensity: Float,
    doorOpenProgress: Float
) {
    val leftMirrorX = 0.305f + (0.262f - 0.305f) * doorOpenProgress
    val leftMirrorY = 0.392f + (0.415f - 0.392f) * doorOpenProgress
    val rightMirrorX = 0.703f + (0.692f - 0.703f) * doorOpenProgress
    val rightMirrorY = 0.398f + (0.402f - 0.398f) * doorOpenProgress

    // Crystal headlamp corner blinkers, aerodynamic LED side mirror blinkers, and rear tail corner
    val flares = listOf(
        Offset(w * 0.095f, h * 0.472f) to w * 0.078f,
        Offset(w * 0.435f, h * 0.502f) to w * 0.098f,
        Offset(w * rightMirrorX, h * rightMirrorY) to w * 0.044f,
        Offset(w * leftMirrorX, h * leftMirrorY) to w * 0.036f,
        Offset(w * 0.922f, h * 0.475f) to w * 0.056f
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
