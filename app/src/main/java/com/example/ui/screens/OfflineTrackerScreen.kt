package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OfflineIranGazetteer
import com.example.model.GpsTrackPoint
import com.example.model.KeylessSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.ui.components.OfflineMapCanvas
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitObsidian
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineTrackerScreen(
    settings: KeylessSettings,
    trackPoints: List<GpsTrackPoint>,
    selectedPoint: GpsTrackPoint?,
    hasSmsReadPermission: Boolean,
    filterByCarPhone: Boolean,
    isSyncingSms: Boolean,
    onToggleFilterByCarPhone: (Boolean) -> Unit,
    onToggleAntiTheft: (Boolean) -> Unit,
    onSelectPoint: (GpsTrackPoint) -> Unit,
    onRequestLocationSms: () -> Unit,
    onSyncInboxSms: () -> Unit,
    onParseManualSms: (String) -> Unit,
    onClearHistory: () -> Unit,
    onCopyCoordinates: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var showManualDialog by remember { mutableStateOf(false) }
    var manualSmsInput by remember { mutableStateOf("") }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val gazetteerPlaces by produceState(initialValue = OfflineIranGazetteer.fallbackCapitals, context) {
        value = withContext(Dispatchers.IO) { OfflineIranGazetteer.load(context) }
    }
    val selectedLocationLabel = remember(selectedPoint?.id, gazetteerPlaces) {
        selectedPoint?.let { pt ->
            OfflineIranGazetteer.findNearestPlace(pt.latitude, pt.longitude, gazetteerPlaces)
                ?.formatPersianLocation()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CockpitObsidian,
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            TopAppBar(
                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CockpitSurface,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Column {
                        Text(
                            text = "ردیاب آفلاین خودرو",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (settings.carPhoneNumber.isBlank()) {
                                "${settings.carName} • شماره ماژول تنظیم نشده"
                            } else {
                                "${settings.carName} • ${settings.carPhoneNumber}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tracker_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "بازگشت"
                        )
                    }
                },
                actions = {
                    if (trackPoints.isNotEmpty()) {
                        IconButton(
                            onClick = onClearHistory,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_tracker_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "پاک کردن تاریخچه موقعیت‌ها",
                                tint = CrimsonLock
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            val isWide = maxWidth >= 680.dp

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OfflineMapCanvas(
                        points = trackPoints,
                        selectedPoint = selectedPoint,
                        onSelectPoint = onSelectPoint,
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight()
                    )

                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TrackerActionBar(
                            isSyncingSms = isSyncingSms,
                            hasSmsReadPermission = hasSmsReadPermission,
                            filterByCarPhone = filterByCarPhone,
                            hasCarPhone = settings.carPhoneNumber.isNotBlank(),
                            onToggleFilter = onToggleFilterByCarPhone,
                            onRequestLocationSms = onRequestLocationSms,
                            onSyncInboxSms = onSyncInboxSms,
                            onOpenManualDialog = { showManualDialog = true }
                        )

                        AntiTheftControlCard(
                            isEnabled = settings.antiTheftEnabled,
                            armPayload = settings.resolveAntiTheftPayload(true),
                            disarmPayload = settings.resolveAntiTheftPayload(false),
                            onEnable = { onToggleAntiTheft(true) },
                            onDisable = { onToggleAntiTheft(false) }
                        )

                        if (selectedPoint != null) {
                            SelectedLocationCard(
                                point = selectedPoint,
                                nearestLocationLabel = selectedLocationLabel,
                                onCopy = {
                                    val coordText = String.format(
                                        Locale.US,
                                        "%.6f, %.6f",
                                        selectedPoint.latitude,
                                        selectedPoint.longitude
                                    )
                                    clipboardManager.setText(AnnotatedString(coordText))
                                    onCopyCoordinates(coordText)
                                },
                                onOpenExternalMap = {
                                    openGeoIntent(context, selectedPoint.latitude, selectedPoint.longitude, settings.carName)
                                }
                            )
                        }

                        TrackPointsList(
                            points = trackPoints,
                            selectedPoint = selectedPoint,
                            onSelectPoint = onSelectPoint,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OfflineMapCanvas(
                        points = trackPoints,
                        selectedPoint = selectedPoint,
                        onSelectPoint = onSelectPoint,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                    )

                    TrackerActionBar(
                        isSyncingSms = isSyncingSms,
                        hasSmsReadPermission = hasSmsReadPermission,
                        filterByCarPhone = filterByCarPhone,
                        hasCarPhone = settings.carPhoneNumber.isNotBlank(),
                        onToggleFilter = onToggleFilterByCarPhone,
                        onRequestLocationSms = onRequestLocationSms,
                        onSyncInboxSms = onSyncInboxSms,
                        onOpenManualDialog = { showManualDialog = true }
                    )

                    AntiTheftControlCard(
                        isEnabled = settings.antiTheftEnabled,
                        armPayload = settings.resolveAntiTheftPayload(true),
                        disarmPayload = settings.resolveAntiTheftPayload(false),
                        onEnable = { onToggleAntiTheft(true) },
                        onDisable = { onToggleAntiTheft(false) }
                    )

                    if (selectedPoint != null) {
                        SelectedLocationCard(
                            point = selectedPoint,
                            nearestLocationLabel = selectedLocationLabel,
                            onCopy = {
                                val coordText = String.format(
                                    Locale.US,
                                    "%.6f, %.6f",
                                    selectedPoint.latitude,
                                    selectedPoint.longitude
                                )
                                clipboardManager.setText(AnnotatedString(coordText))
                                onCopyCoordinates(coordText)
                            },
                            onOpenExternalMap = {
                                openGeoIntent(context, selectedPoint.latitude, selectedPoint.longitude, settings.carName)
                            }
                        )
                    }

                    TrackPointsList(
                        points = trackPoints,
                        selectedPoint = selectedPoint,
                        onSelectPoint = onSelectPoint,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            containerColor = CockpitSurface,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text("تحلیل پیامک موقعیت خودرو")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "متن پیامک دریافت‌شده از ردیاب خودرو (حاوی لینک گوگل‌مپ یا مختصات Lat/Lon) را وارد کنید تا بدون اینترنت روی نقشه آفلاین نمایش داده شود:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = manualSmsInput,
                        onValueChange = { manualSmsInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_sms_input"),
                        minLines = 3,
                        maxLines = 5,
                        placeholder = {
                            Text(
                                "مثال: https://maps.google.com/?q=35.6892,51.3890 speed:45km/h",
                                fontSize = 12.sp
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = CockpitOutline,
                            focusedContainerColor = CockpitObsidian,
                            unfocusedContainerColor = CockpitObsidian
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val txt = manualSmsInput.trim()
                        if (txt.isNotEmpty()) {
                            onParseManualSms(txt)
                            manualSmsInput = ""
                            showManualDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = CockpitObsidian
                    ),
                    modifier = Modifier.testTag("confirm_manual_sms_button")
                ) {
                    Text("نمایش روی نقشه")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text("انصراف", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun AntiTheftControlCard(
    isEnabled: Boolean,
    armPayload: String,
    disarmPayload: String,
    onEnable: () -> Unit,
    onDisable: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CockpitCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (isEnabled) AmberFlasher.copy(alpha = 0.6f) else CockpitOutline
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = if (isEnabled) AmberFlasher else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "کنترل سیستم ضد سرقت",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Surface(
                    color = if (isEnabled) AmberFlasher.copy(alpha = 0.16f) else CockpitObsidian,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (isEnabled) AmberFlasher.copy(alpha = 0.55f) else CockpitOutline
                    )
                ) {
                    Text(
                        text = if (isEnabled) "فعال" else "غیرفعال",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isEnabled) AmberFlasher else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onEnable,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("btn_anti_theft_on"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isEnabled) AmberFlasher else CockpitCardElevated,
                        contentColor = if (isEnabled) CockpitObsidian else AmberFlasher
                    ),
                    border = BorderStroke(1.dp, AmberFlasher.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "فعال‌سازی ($armPayload)",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onDisable,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("btn_anti_theft_off"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (!isEnabled) ElectricCyan.copy(alpha = 0.7f) else CockpitOutline
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.LockOpen,
                        contentDescription = null,
                        tint = if (!isEnabled) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "غیرفعال ($disarmPayload)",
                        color = if (!isEnabled) ElectricCyan else MaterialTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackerActionBar(
    isSyncingSms: Boolean,
    hasSmsReadPermission: Boolean,
    filterByCarPhone: Boolean,
    hasCarPhone: Boolean,
    onToggleFilter: (Boolean) -> Unit,
    onRequestLocationSms: () -> Unit,
    onSyncInboxSms: () -> Unit,
    onOpenManualDialog: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isSyncingSms) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp)),
                color = ElectricCyan
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onSyncInboxSms,
                modifier = Modifier
                    .weight(1.1f)
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("sync_sms_inbox_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = CockpitObsidian
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.MarkEmailRead,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (hasSmsReadPermission) "خواندن پیامک‌ها" else "مجوز و خواندن پیامک",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = onRequestLocationSms,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("request_gps_sms_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, EmeraldEngine.copy(alpha = 0.65f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    tint = EmeraldEngine,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "استعلام موقعیت",
                    color = EmeraldEngine,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasCarPhone) {
                FilterChip(
                    selected = filterByCarPhone,
                    onClick = { onToggleFilter(!filterByCarPhone) },
                    label = {
                        Text(
                            text = if (filterByCarPhone) "فقط شماره خودرو" else "همه پیامک‌های GPS",
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.18f),
                        selectedLabelColor = ElectricCyan,
                        containerColor = CockpitCard
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = filterByCarPhone,
                        borderColor = CockpitOutline,
                        selectedBorderColor = ElectricCyan
                    )
                )
            }

            OutlinedButton(
                onClick = onOpenManualDialog,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("manual_sms_parse_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CockpitOutline)
            ) {
                Icon(
                    imageVector = Icons.Filled.EditLocationAlt,
                    contentDescription = null,
                    tint = AmberFlasher,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "تحلیل پیامک متنی",
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SelectedLocationCard(
    point: GpsTrackPoint,
    nearestLocationLabel: String?,
    onCopy: () -> Unit,
    onOpenExternalMap: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CockpitCardElevated,
        border = BorderStroke(1.dp, EmeraldEngine.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.GpsFixed,
                        contentDescription = null,
                        tint = EmeraldEngine,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "مختصات فعال خودرو",
                        style = MaterialTheme.typography.titleSmall,
                        color = EmeraldEngine
                    )
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = point.formattedTime,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!nearestLocationLabel.isNullOrBlank()) {
                Text(
                    text = "موقعیت تقریبی: $nearestLocationLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ElectricCyan,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = String.format(Locale.US, "Lat: %.6f   |   Lon: %.6f", point.latitude, point.longitude),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (point.speedKmh != null || point.batteryPercent != null || point.accOn != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    point.speedKmh?.let { spd ->
                        TelemetryTag(
                            icon = Icons.Filled.Speed,
                            label = "${spd.toInt()} km/h",
                            tint = ElectricCyan
                        )
                    }
                    point.batteryPercent?.let { bat ->
                        TelemetryTag(
                            icon = Icons.Filled.BatteryChargingFull,
                            label = "$bat%",
                            tint = EmeraldEngine
                        )
                    }
                    point.accOn?.let { acc ->
                        TelemetryTag(
                            icon = Icons.Filled.Key,
                            label = if (acc) "سوئیچ باز" else "سوئیچ بسته",
                            tint = if (acc) AmberFlasher else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopy,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("copy_coords_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CockpitOutline)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = ElectricCyan
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("کپی مختصات", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onOpenExternalMap,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("open_external_map_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CockpitOutline)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = AmberFlasher
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("مسیریابی خارجی", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun TelemetryTag(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color
) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = tint)
        }
    }
}

@Composable
private fun TrackPointsList(
    points: List<GpsTrackPoint>,
    selectedPoint: GpsTrackPoint?,
    onSelectPoint: (GpsTrackPoint) -> Unit,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(CockpitCard.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.GpsFixed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "هنوز مختصاتی از پیامک خودرو ثبت نشده است",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "دکمه «خواندن پیامک‌ها» را بزنید یا یک پیامک استعلام موقعیت برای خودرو ارسال کنید تا مختصات جغرافیایی روی نقشه آفلاین نمایش داده شود.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(points, key = { it.id }) { item ->
                val isSelected = selectedPoint?.id == item.id
                Surface(
                    onClick = { onSelectPoint(item) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) ElectricCyan.copy(alpha = 0.14f) else CockpitCard,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) ElectricCyan else CockpitOutline
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = String.format(Locale.US, "%.5f, %.5f", item.latitude, item.longitude),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) ElectricCyan else MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Text(
                                text = item.sourceLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldEngine
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "فرستنده: ${item.senderPhone}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = item.formattedTime,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun openGeoIntent(
    context: android.content.Context,
    lat: Double,
    lon: Double,
    label: String
) {
    val uri = Uri.parse(
        String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)", lat, lon, lat, lon, Uri.encode(label))
    )
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}
