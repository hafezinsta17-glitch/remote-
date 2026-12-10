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
                    contentDescription = "نمای سه‌رخ جلو پژو ۴۰۵: ${carState.reactionBadgeText}"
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

            // Layer 1: Closed Front 3/4 Peugeot 405
            Image(
                painter = painterResource(id = R.drawable.img_car_closed),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = vibY
                    }
            )

            // Layer 2: Doors Wide Open Front 3/4 Peugeot 405
            if (doorOpenProgress > 0.01f) {
                Image(
                    painter = painterResource(id = R.drawable.img_car_doors_open),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = doorOpenProgress
                            translationY = vibY
                        }
                )
            }

            // Layer 3: Rear Trunk Open Front 3/4 Peugeot 405
            if (trunkOpenProgress > 0.01f) {
                Image(
                    painter = painterResource(id = R.drawable.img_car_trunk_open),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = trunkOpenProgress
                            translationY = vibY
                        }
                        .let { mod ->
                            // If doors are also open, clip trunk layer to upper-right rear trunk lid so open doors stay visible
                            if (doorOpenProgress > 0.05f) {
                                mod.graphicsLayer {
                                    clip = true
                                    shape = GenericShape { size, _ ->
                                        moveTo(size.width * 0.62f, size.height * 0.20f)
                                        lineTo(size.width * 0.92f, size.height * 0.20f)
                                        lineTo(size.width * 0.92f, size.height * 0.37f)
                                        lineTo(size.width * 0.62f, size.height * 0.37f)
                                        close()
                                    }
                                }
                            } else {
                                mod
                            }
                        }
                )
            }

            // Layer 4: Calibrated Front 3/4 Volumetric Lighting, Engine Aura & Amber Flashers
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Seamless dark showroom vignette
                drawStudioEdgeVignette(w, h)

                // Ambient showroom floor under-car status glow
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            auraColor.copy(alpha = 0.20f),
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

                // Front 3/4 Headlight Beams projecting toward viewer-left
                val beamAlpha = (engineGlowProgress * 0.48f) +
                    (if (!carState.doorsLocked) 0.18f else 0f) +
                    (flasherIntensity * 0.26f)
                if (beamAlpha > 0.02f) {
                    drawThreeQuarterHeadlightBeams(w, h, beamAlpha.coerceAtMost(0.72f))
                }

                // Engine Bay Live Start Pulse over Front Hood
                if (engineGlowProgress > 0.02f) {
                    drawEngineHoodTelemetry(w, h, engineGlowProgress, enginePulse)
                }

                // 405 Corner Blinkers & Fender Side Repeater Flashers (فلاشر سه‌رخ جلو)
                if (flasherIntensity > 0.02f) {
                    drawThreeQuarterAmberFlashers(w, h, flasherIntensity)
                }
            }
        }
    }
}

private fun DrawScope.drawStudioEdgeVignette(w: Float, h: Float) {
    drawRect(
        brush = Brush.verticalGradient(
            0.0f to CockpitObsidian,
            0.14f to Color.Transparent,
            0.84f to Color.Transparent,
            1.0f to CockpitObsidian
        ),
        size = Size(w, h)
    )
    drawRect(
        brush = Brush.horizontalGradient(
            0.0f to CockpitObsidian,
            0.10f to Color.Transparent,
            0.90f to Color.Transparent,
            1.0f to CockpitObsidian
        ),
        size = Size(w, h)
    )
}

private fun DrawScope.drawThreeQuarterHeadlightBeams(w: Float, h: Float, alpha: Float) {
    val leftLamp = Offset(w * 0.125f, h * 0.545f)
    val rightLamp = Offset(w * 0.345f, h * 0.562f)

    // Perspective volumetric light cones shining forward-left onto the showroom floor
    val leftCone = Path().apply {
        moveTo(leftLamp.x - w * 0.02f, leftLamp.y)
        lineTo(0f, h * 0.68f)
        lineTo(w * 0.08f, h * 0.88f)
        lineTo(leftLamp.x + w * 0.02f, leftLamp.y + h * 0.02f)
        close()
    }
    drawPath(
        path = leftCone,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFFEF9C3).copy(alpha = alpha * 0.78f),
                Color(0xFFFDE68A).copy(alpha = alpha * 0.22f),
                Color.Transparent
            ),
            start = leftLamp,
            end = Offset(0f, h * 0.82f)
        ),
        blendMode = BlendMode.Screen
    )

    val rightCone = Path().apply {
        moveTo(rightLamp.x - w * 0.03f, rightLamp.y)
        lineTo(w * 0.06f, h * 0.82f)
        lineTo(w * 0.28f, h * 0.94f)
        lineTo(rightLamp.x + w * 0.03f, rightLamp.y + h * 0.02f)
        close()
    }
    drawPath(
        path = rightCone,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFFEF9C3).copy(alpha = alpha * 0.85f),
                Color(0xFFFDE68A).copy(alpha = alpha * 0.25f),
                Color.Transparent
            ),
            start = rightLamp,
            end = Offset(w * 0.14f, h * 0.90f)
        ),
        blendMode = BlendMode.Screen
    )

    // Bright headlamp cores
    listOf(leftLamp to w * 0.07f, rightLamp to w * 0.09f).forEach { (origin, rad) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = alpha),
                    Color(0xFFFEF08A).copy(alpha = alpha * 0.5f),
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
    w: Float,
    h: Float,
    glow: Float,
    pulse: Float
) {
    val hoodCenter = Offset(w * 0.28f, h * 0.485f)
    val radius = w * 0.14f * pulse
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                EmeraldEngine.copy(alpha = 0.40f * glow),
                ElectricCyan.copy(alpha = 0.18f * glow),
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
        color = EmeraldEngine.copy(alpha = 0.48f * glow),
        radius = w * 0.048f,
        center = hoodCenter,
        style = Stroke(width = 2.2f)
    )
}

private fun DrawScope.drawThreeQuarterAmberFlashers(w: Float, h: Float, intensity: Float) {
    // Front-Left Corner Blinker, Front-Right Corner Blinker, Fender Repeater, Rear Tail Corner
    val flares = listOf(
        Offset(w * 0.102f, h * 0.542f) to w * 0.085f, // Front-left corner amber
        Offset(w * 0.402f, h * 0.562f) to w * 0.105f, // Front-right corner amber
        Offset(w * 0.587f, h * 0.556f) to w * 0.048f, // Left fender orange side repeater
        Offset(w * 0.905f, h * 0.545f) to w * 0.060f  // Rear bumper/taillight corner spill
    )

    flares.forEach { (pos, radius) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFF8E1).copy(alpha = 0.95f * intensity),
                    AmberFlasherBright.copy(alpha = 0.72f * intensity),
                    AmberFlasher.copy(alpha = 0.28f * intensity),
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
