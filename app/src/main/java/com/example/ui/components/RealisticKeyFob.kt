package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CarActionType
import com.example.model.CarVisualState
import com.example.model.KeylessSettings
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldEngine
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun RealisticKeyFob(
    carState: CarVisualState,
    settings: KeylessSettings,
    isSending: Boolean,
    onActionClick: (CarActionType) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    val ledColor by animateColorAsState(
        targetValue = when {
            isSending -> ElectricCyan
            carState.flasherLightOn -> AmberFlasher
            carState.engineRunning -> EmeraldEngine
            !carState.doorsLocked -> ElectricCyan
            else -> CrimsonLock.copy(alpha = 0.75f)
        },
        animationSpec = tween(200),
        label = "fob_led"
    )

    val chromeBezelBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF94A3B8),
            Color(0xFF475569),
            Color(0xFFCBD5E1),
            Color(0xFF334155),
            Color(0xFF1E293B)
        )
    )

    val fobBodyBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF1A2232),
            Color(0xFF0E1420),
            Color(0xFF090D16)
        )
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Metallic Keyring Loop / Chrome Crown at top of real car key fob
        Box(
            modifier = Modifier
                .width(58.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(chromeBezelBrush)
                .padding(top = 4.dp, start = 14.dp, end = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                    .background(Color(0xFF061019))
            )
        }

        // Outer Brushed Titanium / Chrome Key Fob Casing
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 18.dp,
                    shape = RoundedCornerShape(30.dp),
                    ambientColor = Color.Black,
                    spotColor = ledColor.copy(alpha = 0.45f)
                )
                .clip(RoundedCornerShape(30.dp))
                .background(chromeBezelBrush)
                .padding(2.5.dp)
        ) {
            // Inner Carbon-Matte Sculpted Key Fob Face
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(fobBodyBrush)
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.16f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.5f)
                            )
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Top Fob Bezel: RF Transmission Status LED + Engraved Keyless Label
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .drawBehind {
                                        drawCircle(
                                            color = ledColor.copy(alpha = 0.55f),
                                            radius = size.minDimension * 0.95f
                                        )
                                    }
                                    .clip(CircleShape)
                                    .background(ledColor)
                            )
                            Text(
                                text = "SMART KEY RF",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF94A3B8),
                                letterSpacing = 1.2.sp
                            )
                        }

                        Text(
                            text = if (carState.doorsLocked) "LOCKED" else "UNLOCKED",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (carState.doorsLocked) CrimsonLock else ElectricCyan
                        )
                    }

                    // Main Physical Hardware Buttons Row: [Unlock] - (Start/Stop Medallion) - [Lock]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TactileFobButton(
                            title = "باز کردن",
                            smsCode = settings.resolveSmsPayload(CarActionType.UNLOCK),
                            icon = Icons.Filled.LockOpen,
                            accentColor = ElectricCyan,
                            isActive = !carState.doorsLocked,
                            testTag = "btn_unlock",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onActionClick(CarActionType.UNLOCK)
                            },
                            modifier = Modifier.weight(1f)
                        )

                        val engineAction = if (carState.engineRunning) {
                            CarActionType.ENGINE_STOP
                        } else {
                            CarActionType.ENGINE_START
                        }
                        PushToStartMedallion(
                            isRunning = carState.engineRunning,
                            smsCode = settings.resolveSmsPayload(engineAction),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onActionClick(engineAction)
                            }
                        )

                        TactileFobButton(
                            title = "قفل",
                            smsCode = settings.resolveSmsPayload(CarActionType.LOCK),
                            icon = Icons.Filled.Lock,
                            accentColor = CrimsonLock,
                            isActive = carState.doorsLocked,
                            testTag = "btn_lock",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onActionClick(CarActionType.LOCK)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Bottom Hardware Keys Row: [Flasher / Hazard] | [Trunk Release]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TactileFobPillButton(
                            title = if (carState.flashersBlinking) "توقف فلاشر" else "فلاشر / ردیابی",
                            smsCode = settings.resolveSmsPayload(CarActionType.FLASHER),
                            icon = Icons.Filled.FlashlightOn,
                            accentColor = AmberFlasher,
                            isActive = carState.flashersBlinking,
                            testTag = "btn_flasher",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onActionClick(CarActionType.FLASHER)
                            },
                            modifier = Modifier.weight(1f)
                        )

                        TactileFobPillButton(
                            title = if (carState.trunkOpen) "بستن صندوق" else "باز کردن صندوق",
                            smsCode = settings.resolveSmsPayload(CarActionType.TRUNK_OPEN),
                            icon = Icons.Filled.DirectionsCar,
                            accentColor = ElectricCyan,
                            isActive = carState.trunkOpen,
                            testTag = "btn_trunk",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onActionClick(CarActionType.TRUNK_OPEN)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PushToStartMedallion(
    isRunning: Boolean,
    smsCode: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "start_btn_scale"
    )

    val ringColor by animateColorAsState(
        targetValue = if (isRunning) EmeraldEngine else ElectricCyan,
        animationSpec = tween(250),
        label = "start_ring_color"
    )

    val metallicOuterRing = Brush.linearGradient(
        colors = listOf(
            Color(0xFFE2E8F0),
            Color(0xFF475569),
            Color(0xFF94A3B8),
            Color(0xFF1E293B)
        )
    )

    Box(
        modifier = Modifier
            .size(94.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .minimumInteractiveComponentSize()
            .shadow(
                elevation = if (isPressed) 2.dp else 10.dp,
                shape = CircleShape,
                spotColor = ringColor
            )
            .clip(CircleShape)
            .background(metallicOuterRing)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("btn_engine")
            .padding(3.5.dp),
        contentAlignment = Alignment.Center
    ) {
        // Illuminated inner ring
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1E293B),
                            Color(0xFF0A0F1A)
                        )
                    )
                )
                .border(
                    width = 2.dp,
                    color = ringColor.copy(alpha = if (isRunning) 0.95f else 0.7f),
                    shape = CircleShape
                )
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PowerSettingsNew,
                    contentDescription = if (isRunning) "خاموش کردن خودرو" else "روشن کردن خودرو",
                    tint = ringColor,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isRunning) "خاموش" else "استارت",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF1F5F9),
                    fontSize = 11.sp
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = smsCode,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 8.sp,
                        color = ringColor.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TactileFobButton(
    title: String,
    smsCode: String,
    icon: ImageVector,
    accentColor: Color,
    isActive: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "fob_btn_scale"
    )

    val keySurfaceBrush = Brush.verticalGradient(
        colors = if (isPressed) {
            listOf(Color(0xFF101725), Color(0xFF1C273D))
        } else {
            listOf(Color(0xFF28354D), Color(0xFF151E30))
        }
    )

    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            if (isActive) accentColor.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.22f),
            if (isActive) accentColor.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.55f)
        )
    )

    Box(
        modifier = modifier
            .height(82.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .minimumInteractiveComponentSize()
            .shadow(
                elevation = if (isPressed) 1.dp else 6.dp,
                shape = RoundedCornerShape(18.dp),
                spotColor = if (isActive) accentColor else Color.Black
            )
            .clip(RoundedCornerShape(18.dp))
            .background(keySurfaceBrush)
            .border(1.2.dp, borderBrush, RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(23.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFF1F5F9),
                maxLines = 1
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = smsCode,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    color = Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TactileFobPillButton(
    title: String,
    smsCode: String,
    icon: ImageVector,
    accentColor: Color,
    isActive: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "fob_pill_scale"
    )

    val surfaceBrush = Brush.verticalGradient(
        colors = if (isPressed) {
            listOf(Color(0xFF101725), Color(0xFF1D283E))
        } else {
            listOf(Color(0xFF232F46), Color(0xFF131B2C))
        }
    )

    Box(
        modifier = modifier
            .height(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .minimumInteractiveComponentSize()
            .shadow(
                elevation = if (isPressed) 1.dp else 5.dp,
                shape = RoundedCornerShape(16.dp),
                spotColor = if (isActive) accentColor else Color.Black
            )
            .clip(RoundedCornerShape(16.dp))
            .background(surfaceBrush)
            .border(
                width = 1.dp,
                color = if (isActive) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFF1F5F9),
                    maxLines = 1
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = smsCode,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.sp,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
