package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NoSim
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CarActionType
import com.example.model.CarVisualState
import com.example.model.KeylessSettings
import com.example.model.SmsDispatchStatus
import com.example.model.SmsLogEntry
import com.example.model.SsatParameterReading
import com.example.ui.components.HomeSpeedRpmGauges
import com.example.ui.components.ModernInteractiveCar
import com.example.ui.components.RealisticKeyFob
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitObsidian
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldEngine
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteScreen(
    carState: CarVisualState,
    settings: KeylessSettings,
    smsLogs: List<SmsLogEntry>,
    hasTrackPoint: Boolean,
    isSending: Boolean,
    speedReading: SsatParameterReading? = null,
    rpmReading: SsatParameterReading? = null,
    isDiagConnected: Boolean = false,
    isDiagPolling: Boolean = false,
    onActionClick: (CarActionType) -> Unit,
    onCallClick: () -> Unit,
    onOpenDiag: () -> Unit,
    onOpenPortal: () -> Unit,
    onOpenTracker: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showLogsSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CockpitObsidian)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 640.dp

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        TopCockpitHeader(
                            settings = settings,
                            onOpenSettings = onOpenSettings
                        )
                        QuickModulesBar(
                            settings = settings,
                            hasTrackPoint = hasTrackPoint,
                            onOpenDiag = onOpenDiag,
                            onOpenTracker = onOpenTracker,
                            onOpenPortal = onOpenPortal
                        )
                        StatusChipBar(carState = carState, antiTheftEnabled = settings.antiTheftEnabled)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            ModernInteractiveCar(
                                carState = carState,
                                onZoneTap = onActionClick,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        ReactionBanner(carState = carState)
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.85f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center
                    ) {
                        AnimatedVisibility(visible = isSending) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = ElectricCyan
                            )
                        }
                        HomeSpeedRpmGauges(
                            speedReading = speedReading,
                            rpmReading = rpmReading,
                            isConnected = isDiagConnected,
                            isPolling = isDiagPolling,
                            onOpenDiag = onOpenDiag
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        RealisticKeyFob(
                            carState = carState,
                            isSending = isSending,
                            onActionClick = onActionClick,
                            onCallClick = onCallClick
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LatestSmsLogCard(
                            latest = smsLogs.firstOrNull(),
                            onOpenHistory = { showLogsSheet = true }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TopCockpitHeader(
                        settings = settings,
                        onOpenSettings = onOpenSettings
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    QuickModulesBar(
                        settings = settings,
                        hasTrackPoint = hasTrackPoint,
                        onOpenDiag = onOpenDiag,
                        onOpenTracker = onOpenTracker,
                        onOpenPortal = onOpenPortal
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    StatusChipBar(carState = carState, antiTheftEnabled = settings.antiTheftEnabled)

                    AnimatedVisibility(visible = isSending) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = ElectricCyan
                        )
                    }

                    // Interactive Peugeot 405 SLX Stage
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ModernInteractiveCar(
                            carState = carState,
                            onZoneTap = onActionClick,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    ReactionBanner(carState = carState)

                    Spacer(modifier = Modifier.height(6.dp))

                    HomeSpeedRpmGauges(
                        speedReading = speedReading,
                        rpmReading = rpmReading,
                        isConnected = isDiagConnected,
                        isPolling = isDiagPolling,
                        onOpenDiag = onOpenDiag,
                        modifier = Modifier.widthIn(max = 460.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    RealisticKeyFob(
                        carState = carState,
                        isSending = isSending,
                        onActionClick = onActionClick,
                        onCallClick = onCallClick,
                        modifier = Modifier.widthIn(max = 460.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    LatestSmsLogCard(
                        latest = smsLogs.firstOrNull(),
                        onOpenHistory = { showLogsSheet = true },
                        modifier = Modifier.widthIn(max = 520.dp)
                    )
                }
            }
        }
    }

    if (showLogsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLogsSheet = false },
            containerColor = CockpitSurface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "گزارش دستورات پیامکی ارسال‌شده",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (smsLogs.isEmpty()) {
                    Text(
                        text = "هنوز دستوری ارسال نشده است. با فشردن دکمه‌های ریموت، گزارش پیامک اینجا نمایش داده می‌شود.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(smsLogs, key = { it.id }) { item ->
                            SmsLogRow(entry = item)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopCockpitHeader(
    settings: KeylessSettings,
    onOpenSettings: () -> Unit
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
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ElectricCyan.copy(alpha = 0.14f))
                    .border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.DirectionsCar,
                    contentDescription = "آیکون خودرو",
                    tint = ElectricCyan,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = settings.carName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val phoneMissing = settings.carPhoneNumber.isBlank()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenSettings() }
                        .padding(vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = if (phoneMissing) Icons.Filled.Warning else Icons.Filled.Sms,
                        contentDescription = null,
                        tint = if (phoneMissing) AmberFlasher else EmeraldEngine,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    if (phoneMissing) {
                        Text(
                            text = "تنظیم شماره سیم‌کارت خودرو",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberFlasher
                        )
                    } else {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = settings.carPhoneNumber,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .background(CockpitCard)
                .border(1.dp, CockpitOutline, RoundedCornerShape(14.dp))
                .testTag("settings_nav_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "تنظیمات دستورات پیامکی",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun QuickModulesBar(
    settings: KeylessSettings,
    hasTrackPoint: Boolean,
    onOpenDiag: () -> Unit,
    onOpenTracker: () -> Unit,
    onOpenPortal: () -> Unit
) {
    val portalConfigured = settings.normalizedPortalUrl().isNotEmpty()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickModulePill(
            label = "دیاگ SSAT",
            icon = Icons.Filled.Speed,
            accentColor = ElectricCyan,
            onClick = onOpenDiag,
            modifier = Modifier
                .weight(1f)
                .testTag("diag_nav_button")
        )
        QuickModulePill(
            label = "ردیاب آفلاین",
            icon = Icons.Filled.MyLocation,
            accentColor = if (hasTrackPoint) EmeraldEngine else ElectricCyan,
            onClick = onOpenTracker,
            modifier = Modifier
                .weight(1f)
                .testTag("tracker_nav_button")
        )
        QuickModulePill(
            label = "پورتال",
            icon = Icons.Filled.Language,
            accentColor = if (portalConfigured) ElectricCyan else AmberFlasher,
            onClick = onOpenPortal,
            modifier = Modifier
                .weight(1f)
                .testTag("portal_nav_button")
        )
    }
}

@Composable
private fun QuickModulePill(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(14.dp),
        color = CockpitCard,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatusChipBar(
    carState: CarVisualState,
    antiTheftEnabled: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        StatusPill(
            label = if (carState.doorsLocked) "درها قفل" else if (carState.doorsOpen) "درها باز" else "قفل باز",
            activeColor = if (carState.doorsLocked) CrimsonLock else ElectricCyan,
            icon = if (carState.doorsLocked) Icons.Filled.Lock else Icons.Filled.LockOpen
        )
        StatusPill(
            label = if (carState.engineRunning) "موتور روشن" else "موتور خاموش",
            activeColor = if (carState.engineRunning) EmeraldEngine else MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Filled.PowerSettingsNew
        )
        StatusPill(
            label = if (antiTheftEnabled) "ضد سرقت فعال" else if (carState.trunkOpen) "صندوق باز" else "آماده",
            activeColor = when {
                antiTheftEnabled -> AmberFlasher
                carState.trunkOpen -> ElectricCyan
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            icon = Icons.Filled.Shield
        )
    }
}

@Composable
private fun StatusPill(
    label: String,
    activeColor: Color,
    icon: ImageVector
) {
    Surface(
        color = activeColor.copy(alpha = 0.13f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, activeColor.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = activeColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = activeColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ReactionBanner(carState: CarVisualState) {
    val bannerColor by animateColorAsState(
        targetValue = when {
            carState.flasherLightOn -> AmberFlasher
            carState.engineRunning -> EmeraldEngine
            !carState.doorsLocked -> ElectricCyan
            else -> CockpitOutline
        },
        animationSpec = tween(250),
        label = "banner_border"
    )
    Surface(
        color = CockpitCard.copy(alpha = 0.88f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.55f))
    ) {
        Text(
            text = carState.reactionBadgeText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun LatestSmsLogCard(
    latest: SmsLogEntry?,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onOpenHistory,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("history_button"),
        shape = RoundedCornerShape(14.dp),
        color = CockpitCard.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, CockpitOutline.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (latest == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Sms,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "آماده ارسال دستورات از طریق پیامک",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = "تاریخچه پیامک‌ها",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                val statusColor = when (latest.status) {
                    SmsDispatchStatus.SENT, SmsDispatchStatus.COMPOSER_OPENED -> EmeraldEngine
                    SmsDispatchStatus.SIMULATED_PREVIEW -> AmberFlasher
                    SmsDispatchStatus.NO_PHONE, SmsDispatchStatus.FAILED -> CrimsonLock
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (latest.status == SmsDispatchStatus.NO_PHONE) Icons.Filled.NoSim else Icons.Filled.Sms,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = latest.statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = latest.timestamp,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SmsLogRow(entry: SmsLogEntry) {
    val badgeColor = when (entry.status) {
        SmsDispatchStatus.SENT, SmsDispatchStatus.COMPOSER_OPENED -> EmeraldEngine
        SmsDispatchStatus.SIMULATED_PREVIEW -> AmberFlasher
        SmsDispatchStatus.NO_PHONE, SmsDispatchStatus.FAILED -> CrimsonLock
    }
    Surface(
        color = CockpitCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CockpitOutline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.action.labelFa,
                    style = MaterialTheme.typography.titleSmall,
                    color = badgeColor
                )
                Text(
                    text = entry.timestamp,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = entry.statusMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = "TO: ${entry.phoneNumber}  |  SMS: ${entry.commandText}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = ElectricCyan
                )
            }
        }
    }
}
