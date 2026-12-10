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
import com.example.model.CarBodyStyle
import com.example.model.CarVisualRig
import com.example.model.CarVisualRigRegistry
import com.example.model.CarVisualState
import com.example.model.IranianCarCatalog
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.AmberFlasherBright
import com.example.ui.theme.CockpitObsidian
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldEngine

@Composable
fun ModernInteractiveCar(
    selectedCarId: String = "ikco_peugeot_405",
    selectedColorId: String = "silver",
    carState: CarVisualState,
    onZoneTap: (CarActionType) -> Unit,
    modifier: Modifier = Modifier
) {
    val model = IranianCarCatalog.findById(selectedCarId)
    val rig = CarVisualRigRegistry.forModel(model.id)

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

    val infiniteTransition = rememberInfiniteTransition(label = "vehicle_idle_${model.id}")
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
                    contentDescription = if (model.usesPhotoreal405Asset) {
                        "نمای سه‌رخ جلو پژو ۴۰۵ SLX ایرانیزه: ${carState.reactionBadgeText}"
                    } else {
                        "نمای سه‌رخ جلو ${model.nameFa}: ${carState.reactionBadgeText}"
                    }
                }
                .pointerInput(carState.doorsLocked, carState.engineRunning) {
                    detectTapGestures { offset ->
                        val relX = offset.x / size.width
                        val relY = offset.y / size.height
                        when {
                            relX < 0.46f && relY > 0.35f -> onZoneTap(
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

            if (model.usesPhotoreal405Asset) {
                // Pixel-locked Iranianized Peugeot 405 SLX with Kharchangi rims (3 photoreal states + calibrated lighting)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationY = vibY }
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_car_closed),
                        contentDescription = "پژو ۴۰۵ SLX ایرانیزه با رینگ خرچنگی",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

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

                    if (trunkOpenProgress > 0.01f) {
                        Image(
                            painter = painterResource(id = R.drawable.img_car_trunk_open),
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
                                center = Offset(w * 0.48f, h * 0.72f),
                                radius = w * 0.42f * (if (carState.engineRunning) enginePulse else 1f)
                            ),
                            topLeft = Offset(w * 0.06f, h * 0.56f),
                            size = Size(w * 0.84f, h * 0.32f),
                            blendMode = BlendMode.Screen
                        )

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

                        if (engineGlowProgress > 0.02f) {
                            drawEngineHoodTelemetry(w, h, Offset(w * 0.275f, h * 0.425f), engineGlowProgress, enginePulse)
                        }

                        if (flasherIntensity > 0.02f) {
                            drawSlxAmberFlashers(w, h, flasherIntensity, doorOpenProgress)
                        }
                    }
                }
            } else {
                // Catalog Iranian vehicles: uniformly parked studio render + CarVisualRig lights & articulated doors/trunk
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = rig.parkingScale
                            scaleY = rig.parkingScale
                            translationX = rig.parkingOffsetX * size.width
                            translationY = (rig.parkingOffsetY * size.height) + vibY
                        }
                ) {
                    Image(
                        painter = painterResource(id = model.drawableRes),
                        contentDescription = model.nameFa,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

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
                                center = Offset(w * 0.48f, h * 0.72f),
                                radius = w * 0.42f * (if (carState.engineRunning) enginePulse else 1f)
                            ),
                            topLeft = Offset(w * 0.06f, h * 0.56f),
                            size = Size(w * 0.84f, h * 0.32f),
                            blendMode = BlendMode.Screen
                        )

                        if (doorOpenProgress > 0.01f) {
                            drawArticulatedDoors(
                                w = w,
                                h = h,
                                rig = rig,
                                openProgress = doorOpenProgress
                            )
                        }

                        if (trunkOpenProgress > 0.01f) {
                            drawArticulatedTrunk(
                                w = w,
                                h = h,
                                rig = rig,
                                isHatchOrSuv = model.bodyStyle == CarBodyStyle.HATCHBACK ||
                                    model.bodyStyle == CarBodyStyle.CROSSOVER_SUV,
                                openProgress = trunkOpenProgress
                            )
                        }

                        val beamAlpha = (engineGlowProgress * 0.50f) +
                            (if (!carState.doorsLocked) 0.18f else 0f) +
                            (flasherIntensity * 0.25f)
                        if (beamAlpha > 0.02f) {
                            drawRigHeadlights(
                                w = w,
                                h = h,
                                leftLamp = Offset(w * rig.leftHeadlight.x, h * rig.leftHeadlight.y),
                                rightLamp = Offset(w * rig.rightHeadlight.x, h * rig.rightHeadlight.y),
                                alpha = beamAlpha.coerceAtMost(0.75f),
                                hasLowerDrls = rig.hasLowerFenderDrls
                            )
                        }

                        if (engineGlowProgress > 0.02f) {
                            drawEngineHoodTelemetry(
                                w = w,
                                h = h,
                                hoodCenter = Offset(w * rig.hoodCenter.x, h * rig.hoodCenter.y),
                                glow = engineGlowProgress,
                                pulse = enginePulse
                            )
                        }

                        if (flasherIntensity > 0.02f) {
                            drawRigFlashers(w, h, rig, flasherIntensity)
                        }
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

    drawHeadlightConesAndCores(w, h, leftLamp, rightLamp, alpha)

    // Round SLX bumper fog lights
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

private fun DrawScope.drawRigHeadlights(
    w: Float,
    h: Float,
    leftLamp: Offset,
    rightLamp: Offset,
    alpha: Float,
    hasLowerDrls: Boolean
) {
    drawHeadlightConesAndCores(w, h, leftLamp, rightLamp, alpha)

    if (hasLowerDrls) {
        val drlLeft = Offset(leftLamp.x, leftLamp.y + h * 0.075f)
        val drlRight = Offset(rightLamp.x + w * 0.02f, rightLamp.y + h * 0.075f)
        listOf(drlLeft to w * 0.040f, drlRight to w * 0.050f).forEach { (pos, rad) ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = alpha * 0.85f),
                        Color(0xFFE0F2FE).copy(alpha = alpha * 0.35f),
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
    w: Float,
    h: Float,
    hoodCenter: Offset,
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

    val flares = listOf(
        Offset(w * 0.095f, h * 0.472f) to w * 0.078f,
        Offset(w * 0.435f, h * 0.502f) to w * 0.098f,
        Offset(w * rightMirrorX, h * rightMirrorY) to w * 0.044f,
        Offset(w * leftMirrorX, h * leftMirrorY) to w * 0.036f,
        Offset(w * 0.922f, h * 0.475f) to w * 0.056f
    )

    drawAmberFlares(flares, intensity)
}

private fun DrawScope.drawRigFlashers(
    w: Float,
    h: Float,
    rig: CarVisualRig,
    intensity: Float
) {
    val flares = listOf(
        Offset(w * rig.leftFlasher.x, h * rig.leftFlasher.y) to w * 0.072f,
        Offset(w * rig.rightFlasher.x, h * rig.rightFlasher.y) to w * 0.092f,
        Offset(w * rig.sideFlasher.x, h * rig.sideFlasher.y) to w * 0.042f,
        Offset(w * rig.rearFlasher.x, h * rig.rearFlasher.y) to w * 0.056f
    )
    drawAmberFlares(flares, intensity)
}

private fun DrawScope.drawAmberFlares(
    flares: List<Pair<Offset, Float>>,
    intensity: Float
) {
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

private fun DrawScope.drawArticulatedDoors(
    w: Float,
    h: Float,
    rig: CarVisualRig,
    openProgress: Float
) {
    val aX = w * rig.aPillarX
    val bX = w * rig.bPillarX
    val cX = w * rig.cPillarX
    val roofY = h * rig.roofY
    val beltY = h * rig.beltY
    val sillY = h * rig.sillY
    val farX = w * rig.farDoorX

    // Cabin interior shadow opening
    val cabinPath = Path().apply {
        moveTo(aX, roofY + h * 0.01f)
        lineTo(cX, roofY + h * 0.015f)
        lineTo(cX, sillY)
        lineTo(aX, sillY)
        close()
    }
    drawPath(
        path = cabinPath,
        color = Color(0xFF0A0F18).copy(alpha = 0.72f * openProgress)
    )

    // Warm interior cabin illumination
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFDE68A).copy(alpha = 0.35f * openProgress),
                Color.Transparent
            ),
            center = Offset((aX + bX) * 0.5f, (roofY + beltY) * 0.55f),
            radius = w * 0.12f
        ),
        radius = w * 0.12f,
        center = Offset((aX + bX) * 0.5f, (roofY + beltY) * 0.55f),
        blendMode = BlendMode.Screen
    )

    // Near-side front door swinging outward
    val frontSwingX = bX + (w * 0.145f) * openProgress
    val frontSwingY = h * 0.045f * openProgress
    val frontDoorPath = Path().apply {
        moveTo(aX, roofY + h * 0.01f)
        lineTo(frontSwingX, roofY + frontSwingY)
        lineTo(frontSwingX + w * 0.012f, sillY + frontSwingY)
        lineTo(aX, sillY)
        close()
    }
    drawPath(
        path = frontDoorPath,
        brush = Brush.linearGradient(
            colors = listOf(
                rig.paintShadow.copy(alpha = 0.92f * openProgress),
                rig.paintPrimary.copy(alpha = 0.92f * openProgress),
                rig.paintHighlight.copy(alpha = 0.85f * openProgress)
            ),
            start = Offset(aX, beltY),
            end = Offset(frontSwingX, beltY)
        )
    )
    drawPath(
        path = frontDoorPath,
        color = ElectricCyan.copy(alpha = 0.45f * openProgress),
        style = Stroke(width = 2.0f)
    )

    // Near-side rear door swinging outward
    val rearSwingX = cX + (w * 0.095f) * openProgress
    val rearSwingY = h * 0.032f * openProgress
    val rearDoorPath = Path().apply {
        moveTo(bX, roofY + h * 0.01f)
        lineTo(rearSwingX, roofY + rearSwingY)
        lineTo(rearSwingX + w * 0.01f, sillY + rearSwingY)
        lineTo(bX, sillY)
        close()
    }
    drawPath(
        path = rearDoorPath,
        brush = Brush.linearGradient(
            colors = listOf(
                rig.paintShadow.copy(alpha = 0.85f * openProgress),
                rig.paintPrimary.copy(alpha = 0.85f * openProgress)
            ),
            start = Offset(bX, beltY),
            end = Offset(rearSwingX, beltY)
        )
    )
    drawPath(
        path = rearDoorPath,
        color = ElectricCyan.copy(alpha = 0.35f * openProgress),
        style = Stroke(width = 1.6f)
    )

    // Far-side door peek
    val farSwingX = farX - w * 0.065f * openProgress
    val farDoorPath = Path().apply {
        moveTo(farX, beltY)
        lineTo(farSwingX, beltY - h * 0.025f * openProgress)
        lineTo(farSwingX, sillY - h * 0.03f * openProgress)
        lineTo(farX, sillY - h * 0.02f)
        close()
    }
    drawPath(
        path = farDoorPath,
        color = rig.paintShadow.copy(alpha = 0.85f * openProgress)
    )
    drawPath(
        path = farDoorPath,
        color = ElectricCyan.copy(alpha = 0.30f * openProgress),
        style = Stroke(width = 1.5f)
    )
}

private fun DrawScope.drawArticulatedTrunk(
    w: Float,
    h: Float,
    rig: CarVisualRig,
    isHatchOrSuv: Boolean,
    openProgress: Float
) {
    val hingeX = w * rig.trunkHingeX
    val hingeY = h * rig.trunkHingeY
    val tipX = w * rig.trunkTipX
    val tipY = h * rig.trunkTipY

    // Trunk interior shadow bay
    val bayPath = Path().apply {
        moveTo(hingeX, hingeY)
        lineTo(tipX, tipY)
        lineTo(tipX, tipY + h * 0.07f)
        lineTo(hingeX, hingeY + h * 0.07f)
        close()
    }
    drawPath(
        path = bayPath,
        color = Color(0xFF0A0F18).copy(alpha = 0.78f * openProgress)
    )

    // Raised trunk lid / tailgate
    val liftHeight = (if (isHatchOrSuv) h * 0.16f else h * 0.135f) * openProgress
    val raisedTipX = tipX - w * 0.015f * openProgress
    val raisedTipY = (hingeY - liftHeight).coerceAtLeast(h * 0.08f)

    val lidPath = Path().apply {
        moveTo(hingeX, hingeY)
        lineTo(raisedTipX, raisedTipY)
        lineTo(raisedTipX + w * 0.022f, raisedTipY + h * 0.022f)
        lineTo(hingeX + w * 0.02f, hingeY + h * 0.025f)
        close()
    }
    drawPath(
        path = lidPath,
        brush = Brush.linearGradient(
            colors = listOf(
                rig.paintHighlight.copy(alpha = 0.94f * openProgress),
                rig.paintPrimary.copy(alpha = 0.94f * openProgress),
                rig.paintShadow.copy(alpha = 0.92f * openProgress)
            ),
            start = Offset(hingeX, raisedTipY),
            end = Offset(raisedTipX, hingeY)
        )
    )
    drawPath(
        path = lidPath,
        color = ElectricCyan.copy(alpha = 0.55f * openProgress),
        style = Stroke(width = 2.0f)
    )
}
