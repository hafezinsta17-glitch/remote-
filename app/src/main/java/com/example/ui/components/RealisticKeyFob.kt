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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CarActionType
import com.example.model.CarVisualState
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldEngine
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun RealisticKeyFob(
    carState: CarVisualState,
    isSending: Boolean,
    onActionClick: (CarActionType) -> Unit,
    onCallClick: () -> Unit,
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
        // Metallic Keyring Loop / Chrome Crown (compact)
        Box(
            modifier = Modifier
                .width(46.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp))
                .background(chromeBezelBrush)
                .padding(top = 2.5.dp, start = 12.dp, end = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .background(Color(0xFF061019))
            )
        }

        // Outer Brushed Titanium / Chrome Key Fob Casing
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = Color.Black,
                    spotColor = ledColor.copy(alpha = 0.45f)
                )
                .clip(RoundedCornerShape(24.dp))
                .background(chromeBezelBrush)
                .padding(2.dp)
        ) {
            // Inner Carbon-Matte Sculpted Key Fob Face
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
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
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Top Fob Bezel: RF Transmission Status LED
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

                    // Main Physical Hardware Buttons Row (Icon-only): [Unlock] - (Start/Stop Medallion) - [Lock]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TactileIconFobButton(
                            contentDescription = "باز کردن درها",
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
                        PushToStartIconMedallion(
                            isRunning = carState.engineRunning,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onActionClick(engineAction)
                            }
                        )

                        TactileIconFobButton(
                            contentDescription = "قفل کردن درها",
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

                    // Bottom Hardware Keys Row (Icon-only): [Call Car] | [Trunk Release]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TactileIconPillButton(
                            contentDescription = "تماس با سیم‌کارت خودرو",
                            icon = Icons.Filled.Call,
                            accentColor = EmeraldEngine,
                            isActive = false,
                            testTag = "btn_call",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCallClick()
                            },
                            modifier = Modifier.weight(1f)
                        )

                        TactileIconPillButton(
                            contentDescription = if (carState.trunkOpen) "بستن صندوق عقب" else "باز کردن صندوق عقب",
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
private fun PushToStartIconMedallion(
    isRunning: Boolean,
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
            .size(60.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .minimumInteractiveComponentSize()
            .shadow(
                elevation = if (isPressed) 2.dp else 8.dp,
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
            .padding(3.dp),
        contentAlignment = Alignment.Center
    ) {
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
                    width = 1.8.dp,
                    color = ringColor.copy(alpha = if (isRunning) 0.95f else 0.7f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PowerSettingsNew,
                contentDescription = if (isRunning) "خاموش کردن خودرو" else "روشن کردن خودرو",
                tint = ringColor,
                modifier = Modifier.size(25.dp)
            )
        }
    }
}

@Composable
private fun TactileIconFobButton(
    contentDescription: String,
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
            .height(50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .minimumInteractiveComponentSize()
            .shadow(
                elevation = if (isPressed) 1.dp else 5.dp,
                shape = RoundedCornerShape(14.dp),
                spotColor = if (isActive) accentColor else Color.Black
            )
            .clip(RoundedCornerShape(14.dp))
            .background(keySurfaceBrush)
            .border(1.2.dp, borderBrush, RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = accentColor,
            modifier = Modifier.size(23.dp)
        )
    }
}

@Composable
private fun TactileIconPillButton(
    contentDescription: String,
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
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .minimumInteractiveComponentSize()
            .shadow(
                elevation = if (isPressed) 1.dp else 4.dp,
                shape = RoundedCornerShape(13.dp),
                spotColor = if (isActive) accentColor else Color.Black
            )
            .clip(RoundedCornerShape(13.dp))
            .background(surfaceBrush)
            .border(
                width = 1.dp,
                color = if (isActive) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(13.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = accentColor,
            modifier = Modifier.size(21.dp)
        )
    }
}
