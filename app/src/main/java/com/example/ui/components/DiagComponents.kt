package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DiagnosticLogEntry
import com.example.model.DtcCode
import com.example.model.DtcSeverity
import com.example.model.ElmConnectionState
import com.example.model.ElmConnectionType
import com.example.model.ElmHeaderProfile
import com.example.model.ElmProtocol
import com.example.model.Kwp2101Snapshot
import com.example.model.KwpConfidence
import com.example.model.KwpDecodedParam
import com.example.model.ParamHealth
import com.example.model.SsatParamId
import com.example.model.SsatParameterReading
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitObsidian
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldEngine
import com.example.ui.theme.IceWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateSilver
import com.example.viewmodel.DiagUiState
import kotlin.math.min

fun healthColor(health: ParamHealth): Color = when (health) {
    ParamHealth.NORMAL -> EmeraldEngine
    ParamHealth.WARNING -> AmberFlasher
    ParamHealth.CRITICAL -> CrimsonLock
    ParamHealth.UNKNOWN -> SlateMuted
}

@Composable
fun SsatArcGauge(
    title: String,
    reading: SsatParameterReading?,
    minValue: Float,
    maxValue: Float,
    unit: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val fraction = if (reading != null && maxValue > minValue) {
        ((reading.value - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = 320),
        label = "gauge_sweep"
    )
    val gaugeColor by animateColorAsState(
        targetValue = when (reading?.health) {
            ParamHealth.CRITICAL -> CrimsonLock
            ParamHealth.WARNING -> AmberFlasher
            ParamHealth.NORMAL -> accentColor
            else -> SlateMuted
        },
        animationSpec = tween(250),
        label = "gauge_color"
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = CockpitCard,
        border = BorderStroke(1.dp, if (reading != null) gaugeColor.copy(alpha = 0.45f) else CockpitOutline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .aspectRatio(1.22f),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = min(size.width, size.height) * 0.13f
                    val diameter = min(size.width, size.height) - strokeWidth
                    val topLeft = Offset(
                        x = (size.width - diameter) / 2f,
                        y = (size.height - diameter) / 2f + strokeWidth * 0.35f
                    )
                    val arcSize = Size(diameter, diameter)
                    val startAngle = 145f
                    val sweepTotal = 250f

                    drawArc(
                        color = CockpitOutline.copy(alpha = 0.65f),
                        startAngle = startAngle,
                        sweepAngle = sweepTotal,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    if (animatedFraction > 0.005f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(gaugeColor.copy(alpha = 0.65f), gaugeColor)
                            ),
                            startAngle = startAngle,
                            sweepAngle = sweepTotal * animatedFraction,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = reading?.formattedValue ?: "--",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = if (reading != null) IceWhite else SlateMuted,
                            maxLines = 1
                        )
                        Text(
                            text = unit,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = gaugeColor
                        )
                    }
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = SlateSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun SsatParamCard(
    param: SsatParamId,
    reading: SsatParameterReading?,
    modifier: Modifier = Modifier
) {
    val statusColor = healthColor(reading?.health ?: ParamHealth.UNKNOWN)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CockpitCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (reading != null && reading.health != ParamHealth.NORMAL) {
                statusColor.copy(alpha = 0.65f)
            } else {
                CockpitOutline
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = param.labelFa,
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = param.command,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = SlateMuted
                    )
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = reading?.formattedValue ?: "--",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            color = if (reading != null) IceWhite else SlateMuted
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = param.unit,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = if (reading != null) statusColor else SlateMuted,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    Text(
                        text = "${trimNum(param.minNormal)}–${trimNum(param.maxNormal)}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = SlateMuted,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
        }
    }
}

private fun trimNum(value: Float): String {
    return if (value == value.toInt().toFloat()) value.toInt().toString() else String.format(java.util.Locale.US, "%.1f", value)
}

@Composable
fun ElmConnectionCard(
    state: DiagUiState,
    onSelectConnectionType: (ElmConnectionType) -> Unit,
    onSelectProtocol: (ElmProtocol) -> Unit,
    onSelectHeaderProfile: (ElmHeaderProfile) -> Unit,
    onAutoProbeEcu: () -> Unit,
    onSelectDevice: (String) -> Unit,
    onRefreshBluetooth: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onWifiHostChange: (String) -> Unit,
    onWifiPortChange: (String) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val connState = state.connectionState
    val isConnected = connState is ElmConnectionState.Connected
    val isBusy = connState is ElmConnectionState.Connecting || connState is ElmConnectionState.Initializing

    val borderColor = when (connState) {
        is ElmConnectionState.Connected -> {
            if (connState.ecuResponding) EmeraldEngine.copy(alpha = 0.65f) else AmberFlasher.copy(alpha = 0.7f)
        }
        is ElmConnectionState.Error -> CrimsonLock.copy(alpha = 0.65f)
        is ElmConnectionState.Connecting, is ElmConnectionState.Initializing -> AmberFlasher.copy(alpha = 0.65f)
        ElmConnectionState.Disconnected -> CockpitOutline
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = CockpitSurface,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Transport switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ElmConnectionType.entries.forEach { type ->
                    val selected = state.connectionType == type
                    FilterChip(
                        selected = selected,
                        onClick = { if (!isConnected && !isBusy) onSelectConnectionType(type) },
                        enabled = !isConnected && !isBusy,
                        label = {
                            Text(
                                text = type.labelFa,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (type == ElmConnectionType.BLUETOOTH_SPP) {
                                    Icons.Filled.Bluetooth
                                } else {
                                    Icons.Filled.Wifi
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyanContainer,
                            selectedLabelColor = ElectricCyan,
                            selectedLeadingIconColor = ElectricCyan,
                            containerColor = CockpitCard,
                            labelColor = SlateSilver,
                            iconColor = SlateSilver
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = !isConnected && !isBusy,
                            selected = selected,
                            borderColor = CockpitOutline,
                            selectedBorderColor = ElectricCyan.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("diag_transport_${type.name.lowercase()}")
                    )
                }
            }

            // Protocol selector strip
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "پروتکل ارتباطی ECU (پیشنهادی برای SSAT: KWP سریع)",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateSilver
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ElmProtocol.entries.forEach { protocol ->
                        val selected = state.selectedProtocol == protocol
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectProtocol(protocol) },
                            label = {
                                Text(
                                    text = protocol.shortFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberContainer,
                                selectedLabelColor = AmberFlasher,
                                containerColor = CockpitCard,
                                labelColor = SlateSilver
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = CockpitOutline,
                                selectedBorderColor = AmberFlasher.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("diag_protocol_${protocol.command.lowercase()}")
                        )
                    }
                }
            }

            // ECU Header profile selector strip (for SSAT KWP2000 physical addressing)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "آدرس / هدر ECU (برای SSAT: خودکار یا 81 10 F1 / 81 11 F1)",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateSilver
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ElmHeaderProfile.entries.forEach { profile ->
                        val selected = state.selectedHeaderProfile == profile
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectHeaderProfile(profile) },
                            label = {
                                Text(
                                    text = profile.shortFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyanContainer,
                                selectedLabelColor = ElectricCyan,
                                containerColor = CockpitCard,
                                labelColor = SlateSilver
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = CockpitOutline,
                                selectedBorderColor = ElectricCyan.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("diag_header_${profile.name.lowercase()}")
                        )
                    }
                }
            }

            // Transport configuration (only when not connected)
            if (!isConnected) {
                if (state.connectionType == ElmConnectionType.BLUETOOTH_SPP) {
                    if (!state.hasBluetoothPermission) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = AmberContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, AmberFlasher.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "برای لیست آداپتورهای ELM327 مجوز بلوتوث (دستگاه‌های نزدیک) لازم است. اگر پنجره مجوز باز نشد، آن را از تنظیمات برنامه فعال کنید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IceWhite
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onRequestPermission,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AmberFlasher,
                                            contentColor = CockpitObsidian
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("diag_bt_permission_button")
                                    ) {
                                        Text("دادن مجوز", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = onOpenAppSettings,
                                        border = BorderStroke(1.dp, AmberFlasher.copy(alpha = 0.8f)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("diag_bt_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Settings,
                                            contentDescription = "تنظیمات مجوز برنامه",
                                            tint = AmberFlasher,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("تنظیمات", color = AmberFlasher, maxLines = 1)
                                    }
                                }
                            }
                        }
                    } else if (!state.isBluetoothEnabled) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CockpitCard,
                            border = BorderStroke(1.dp, CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "بلوتوث گوشی خاموش است. لطفاً آن را روشن کنید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberFlasher,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onRefreshBluetooth,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("diag_bt_refresh_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "بررسی مجدد بلوتوث",
                                        tint = ElectricCyan
                                    )
                                }
                            }
                        }
                    } else if (state.pairedDevices.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CockpitCard,
                            border = BorderStroke(1.dp, CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "آداپتور جفت‌شده‌ای یافت نشد. ابتدا OBDII/ELM327 را Pair کنید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateSilver,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onRefreshBluetooth,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("diag_bt_refresh_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "به‌روزرسانی لیست دستگاه‌ها",
                                        tint = ElectricCyan
                                    )
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "آداپتورهای بلوتوث جفت‌شده:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateSilver
                                )
                                IconButton(
                                    onClick = onRefreshBluetooth,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("diag_bt_refresh_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "به‌روزرسانی لیست آداپتورها",
                                        tint = ElectricCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            state.pairedDevices.take(5).forEach { device ->
                                val isSelected = device.address == state.selectedDeviceAddress
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectDevice(device.address) }
                                        .testTag("diag_device_${device.address}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) ElectricCyanContainer else CockpitCard,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) ElectricCyan else CockpitOutline
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Bluetooth,
                                                contentDescription = null,
                                                tint = if (isSelected) ElectricCyan else SlateSilver,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = device.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = IceWhite,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                    Text(
                                                        text = device.address,
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontSize = 11.sp,
                                                        color = SlateMuted
                                                    )
                                                }
                                            }
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "انتخاب شده",
                                                tint = ElectricCyan,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = state.wifiHost,
                                onValueChange = onWifiHostChange,
                                label = { Text("IP آداپتور") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricCyan,
                                    unfocusedBorderColor = CockpitOutline,
                                    focusedTextColor = IceWhite,
                                    unfocusedTextColor = IceWhite,
                                    focusedLabelColor = ElectricCyan,
                                    unfocusedLabelColor = SlateSilver
                                ),
                                modifier = Modifier
                                    .weight(0.68f)
                                    .testTag("diag_wifi_host_input")
                            )
                            OutlinedTextField(
                                value = state.wifiPort,
                                onValueChange = onWifiPortChange,
                                label = { Text("پورت") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricCyan,
                                    unfocusedBorderColor = CockpitOutline,
                                    focusedTextColor = IceWhite,
                                    unfocusedTextColor = IceWhite,
                                    focusedLabelColor = ElectricCyan,
                                    unfocusedLabelColor = SlateSilver
                                ),
                                modifier = Modifier
                                    .weight(0.32f)
                                    .testTag("diag_wifi_port_input")
                            )
                        }
                    }
                }
            }

            // Status summary line when connected / busy / error
            when (connState) {
                is ElmConnectionState.Connected -> {
                    val ecuOk = connState.ecuResponding
                    val accent = if (ecuOk) EmeraldEngine else AmberFlasher
                    val container = if (ecuOk) EmeraldContainer.copy(alpha = 0.7f) else AmberContainer.copy(alpha = 0.55f)
                    val subtitle = buildString {
                        append(connState.adapterInfo)
                        append(" • ")
                        append(connState.protocolLabel)
                        if (connState.headerLabel.isNotBlank()) {
                            append(" • ")
                            append(connState.headerLabel)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = container,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (ecuOk) "متصل به ECU خودرو" else "آداپتور متصل است، ECU پاسخ نداد",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = accent
                                    )
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = subtitle,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            color = SlateSilver,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!connState.ecuId.isNullOrBlank()) {
                                            Text(
                                                text = "ECU ID: ${connState.ecuId}",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = ElectricCyan,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (ecuOk && (connState.kwp2101Active || connState.supportedPidCount > 0)) {
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = CockpitCardElevated,
                                                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f))
                                            ) {
                                                Text(
                                                    text = if (connState.kwp2101Active) "KWP 2101" else "${connState.supportedPidCount} PID",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp,
                                                    color = ElectricCyan,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                    connState.batteryVoltage?.let { v ->
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = CockpitCardElevated,
                                                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                                            ) {
                                                Text(
                                                    text = String.format(java.util.Locale.US, "%.1fV", v),
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = accent,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (!ecuOk && !state.ecuDiagnosticHint.isNullOrBlank()) {
                                Text(
                                    text = state.ecuDiagnosticHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IceWhite
                                )
                            }

                            OutlinedButton(
                                onClick = onAutoProbeEcu,
                                enabled = !state.isProbingEcu && !state.isScanningDtc,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("diag_auto_probe_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (ecuOk) ElectricCyan.copy(alpha = 0.65f) else AmberFlasher)
                            ) {
                                if (state.isProbingEcu) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = if (ecuOk) ElectricCyan else AmberFlasher
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = null,
                                        tint = if (ecuOk) ElectricCyan else AmberFlasher,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        state.isProbingEcu -> "در حال اسکن پروتکل و هدر SSAT..."
                                        ecuOk -> "تشخیص خودکار مجدد ECU"
                                        else -> "تشخیص خودکار ECU"
                                    },
                                    color = if (ecuOk) ElectricCyan else AmberFlasher,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                is ElmConnectionState.Connecting -> {
                    StatusLine(text = connState.statusFa, color = AmberFlasher, showSpinner = true)
                }
                is ElmConnectionState.Initializing -> {
                    StatusLine(text = connState.stepFa, color = ElectricCyan, showSpinner = true)
                }
                is ElmConnectionState.Error -> {
                    StatusLine(text = connState.messageFa, color = CrimsonLock, showSpinner = false)
                }
                ElmConnectionState.Disconnected -> Unit
            }

            // Connect / Disconnect CTA
            if (isConnected) {
                OutlinedButton(
                    onClick = onDisconnect,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("diag_disconnect_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CrimsonLock.copy(alpha = 0.75f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.LinkOff,
                        contentDescription = null,
                        tint = CrimsonLock,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("قطع اتصال از دیاگ", color = CrimsonLock)
                }
            } else {
                Button(
                    onClick = onConnect,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("diag_connect_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = CockpitObsidian,
                        disabledContainerColor = CockpitCardElevated,
                        disabledContentColor = SlateSilver
                    )
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = ElectricCyan
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBusy) "در حال برقراری ارتباط..." else "اتصال به ELM327",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusLine(
    text: String,
    color: Color,
    showSpinner: Boolean
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showSpinner) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = color
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = IceWhite
            )
        }
    }
}

@Composable
fun DtcCodeCard(
    dtc: DtcCode,
    modifier: Modifier = Modifier
) {
    val severityColor = when (dtc.severity) {
        DtcSeverity.CRITICAL -> CrimsonLock
        DtcSeverity.WARNING -> AmberFlasher
        DtcSeverity.INFO -> ElectricCyan
    }
    val containerColor = when (dtc.severity) {
        DtcSeverity.CRITICAL -> CrimsonContainer.copy(alpha = 0.45f)
        DtcSeverity.WARNING -> AmberContainer.copy(alpha = 0.4f)
        DtcSeverity.INFO -> ElectricCyanContainer.copy(alpha = 0.45f)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CockpitCard,
        border = BorderStroke(1.dp, severityColor.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = severityColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = containerColor,
                            border = BorderStroke(1.dp, severityColor.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = dtc.code,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = severityColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (dtc.isPending) AmberContainer else CrimsonContainer
                ) {
                    Text(
                        text = if (dtc.isPending) "خطای معلق" else "خطای فعال",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (dtc.isPending) AmberFlasher else CrimsonLock,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = dtc.titleFa,
                style = MaterialTheme.typography.titleSmall,
                color = IceWhite
            )
            Text(
                text = dtc.descriptionFa,
                style = MaterialTheme.typography.bodySmall,
                color = SlateSilver
            )
        }
    }
}

@Composable
fun TerminalLogRow(entry: DiagnosticLogEntry) {
    val accent = if (entry.isError) CrimsonLock else EmeraldEngine
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = CockpitCard,
        border = BorderStroke(1.dp, if (entry.isError) CrimsonLock.copy(alpha = 0.45f) else CockpitOutline)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "> ${entry.command}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = ElectricCyan
                    )
                    Text(
                        text = entry.timestamp,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = SlateMuted
                    )
                }
                Text(
                    text = entry.response,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = accent
                )
            }
        }
    }
}

@Composable
fun Kwp2101LivePanel(
    snapshot: Kwp2101Snapshot,
    onlyChanged: Boolean,
    onToggleOnlyChanged: (Boolean) -> Unit,
    historyFrameCount: Int = 1,
    sessionChangedCount: Int = 0,
    onCopyChangingBytes: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val changedIndices = snapshot.bytes.indices.filter { idx ->
        idx < snapshot.previousBytes.size && snapshot.bytes[idx] != snapshot.previousBytes[idx]
    }.toSet()

    val displayedIndices = if (onlyChanged && snapshot.previousBytes.isNotEmpty()) {
        snapshot.bytes.indices.filter { it in changedIndices }
    } else {
        snapshot.bytes.indices.toList()
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CockpitSurface,
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "فریم زنده SSAT KWP2000 (سرویس 2101)",
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricCyan
                    )
                    Text(
                        text = "${snapshot.bytes.size} بایت • ${changedIndices.size} تغییر اخیر • $sessionChangedCount متغیر در $historyFrameCount فریم",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateSilver
                    )
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ElectricCyanContainer,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "#${snapshot.pollCount}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (onCopyChangingBytes != null) {
                OutlinedButton(
                    onClick = onCopyChangingBytes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("diag_kwp_panel_copy_changing_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AmberFlasher.copy(alpha = 0.8f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "کپی لاگ بایت‌های متغیر 2101",
                        tint = AmberFlasher,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "کپی لاگ بایت‌های متغیر ($sessionChangedCount بایت / $historyFrameCount فریم)",
                        color = AmberFlasher,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !onlyChanged,
                    onClick = { onToggleOnlyChanged(false) },
                    label = { Text("همه بایت‌ها (${snapshot.bytes.size})", maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyanContainer,
                        selectedLabelColor = ElectricCyan,
                        containerColor = CockpitCard,
                        labelColor = SlateSilver
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("diag_kwp_show_all")
                )
                FilterChip(
                    selected = onlyChanged,
                    onClick = { onToggleOnlyChanged(true) },
                    label = { Text("فقط متغیرها (${changedIndices.size})", maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberContainer,
                        selectedLabelColor = AmberFlasher,
                        containerColor = CockpitCard,
                        labelColor = SlateSilver
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("diag_kwp_show_changed")
                )
            }

            if (displayedIndices.isEmpty()) {
                Text(
                    text = "هنوز تغییری بین دو فریم آخر ثبت نشده است. «خوانش زنده» را اجرا کنید یا گزینه «همه بایت‌ها» را بزنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
            } else {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        displayedIndices.chunked(3).forEach { rowIndices ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowIndices.forEach { idx ->
                                    val value = snapshot.bytes[idx]
                                    val changed = idx in changedIndices
                                    val prev = snapshot.previousBytes.getOrNull(idx)
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (changed) AmberContainer.copy(alpha = 0.55f) else CockpitCard,
                                        border = BorderStroke(
                                            1.dp,
                                            if (changed) AmberFlasher.copy(alpha = 0.7f) else CockpitOutline
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(1.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "d[$idx]",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontSize = 10.sp,
                                                    color = if (changed) AmberFlasher else SlateMuted
                                                )
                                                Text(
                                                    text = String.format(java.util.Locale.US, "0x%02X", value),
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = if (changed) AmberFlasher else IceWhite
                                                )
                                            }
                                            Text(
                                                text = if (changed && prev != null) "$prev → $value" else "$value",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 10.sp,
                                                color = if (changed) IceWhite else SlateSilver,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                repeat(3 - rowIndices.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Kwp2101DecodedSection(
    decodedParams: List<KwpDecodedParam>,
    pollCount: Int,
    byteCount: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = CockpitSurface,
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "پارامترهای زنده استخراج‌شده از 2101",
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "#$pollCount • ${byteCount}B",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = SlateSilver
                        )
                    }
                }
                Text(
                    text = "ولتاژ باتری (d[0]) با ATRV و دریچه گاز (d[7]: 0..90° / 0..100%) با لاگ کامل پدال تأیید شده‌اند. خودرو فقط سنسور MAP دارد (بدون MAF)؛ وضعیت روشن/خاموش (d[1])، فشار منیفولد (d[10])، دمای آب (d[5]) و پاشش ۴ انژکتور (d[33..40]) بر اساس لاگ‌ها کالیبره شده‌اند (تخمینی).",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateSilver
                )
            }
        }

        decodedParams.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Kwp2101DecodedCard(
                    param = pair[0],
                    modifier = Modifier.weight(1f)
                )
                if (pair.size > 1) {
                    Kwp2101DecodedCard(
                        param = pair[1],
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Kwp2101DecodedCard(
    param: KwpDecodedParam,
    modifier: Modifier = Modifier
) {
    val isVerified = param.confidence == KwpConfidence.VERIFIED
    val badgeColor = if (isVerified) EmeraldEngine else AmberFlasher
    val badgeBg = if (isVerified) EmeraldContainer.copy(alpha = 0.65f) else AmberContainer.copy(alpha = 0.55f)
    val valueAccent = when (param.health) {
        ParamHealth.CRITICAL -> CrimsonLock
        ParamHealth.WARNING -> AmberFlasher
        ParamHealth.NORMAL -> EmeraldEngine
        ParamHealth.UNKNOWN -> ElectricCyan
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("diag_kwp_param_${param.key}"),
        shape = RoundedCornerShape(16.dp),
        color = CockpitCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (param.health == ParamHealth.CRITICAL) {
                CrimsonLock.copy(alpha = 0.7f)
            } else if (isVerified) {
                EmeraldEngine.copy(alpha = 0.45f)
            } else {
                CockpitOutline
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = param.labelFa,
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = param.confidence.labelFa,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        maxLines = 1
                    )
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = param.formattedValue,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            color = IceWhite
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = param.unit,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = valueAccent,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    Text(
                        text = param.byteOffset,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = SlateMuted,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
        }
    }
}

