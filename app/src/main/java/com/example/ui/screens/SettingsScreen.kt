package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.model.CarActionType
import com.example.model.KeylessSettings
import com.example.security.BiometricAuthHelper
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
fun SettingsScreen(
    currentSettings: KeylessSettings,
    hasSmsPermission: Boolean,
    onSave: (KeylessSettings) -> Unit,
    onResetDefaults: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricAvailability = remember(context) { BiometricAuthHelper.checkAvailability(context) }

    var carName by remember(currentSettings) { mutableStateOf(currentSettings.carName) }
    var carPhone by remember(currentSettings) { mutableStateOf(currentSettings.carPhoneNumber) }
    var securityPin by remember(currentSettings) { mutableStateOf(currentSettings.securityPin) }
    var autoPrefixPin by remember(currentSettings) { mutableStateOf(currentSettings.autoPrefixPin) }
    var directSmsMode by remember(currentSettings) { mutableStateOf(currentSettings.directSmsMode) }
    var biometricLockEnabled by remember(currentSettings) { mutableStateOf(currentSettings.biometricLockEnabled) }
    var portalUrl by remember(currentSettings) { mutableStateOf(currentSettings.portalUrl) }
    var biometricFeedback by remember { mutableStateOf<String?>(null) }

    var unlockCmd by remember(currentSettings) { mutableStateOf(currentSettings.unlockCommand) }
    var lockCmd by remember(currentSettings) { mutableStateOf(currentSettings.lockCommand) }
    var startCmd by remember(currentSettings) { mutableStateOf(currentSettings.engineStartCommand) }
    var stopCmd by remember(currentSettings) { mutableStateOf(currentSettings.engineStopCommand) }
    var trunkCmd by remember(currentSettings) { mutableStateOf(currentSettings.trunkCommand) }
    var gpsCmd by remember(currentSettings) { mutableStateOf(currentSettings.gpsCommand) }
    var antiTheftOnCmd by remember(currentSettings) { mutableStateOf(currentSettings.antiTheftEnableCommand) }
    var antiTheftOffCmd by remember(currentSettings) { mutableStateOf(currentSettings.antiTheftDisableCommand) }

    LaunchedEffect(currentSettings) {
        carName = currentSettings.carName
        carPhone = currentSettings.carPhoneNumber
        securityPin = currentSettings.securityPin
        autoPrefixPin = currentSettings.autoPrefixPin
        directSmsMode = currentSettings.directSmsMode
        biometricLockEnabled = currentSettings.biometricLockEnabled
        portalUrl = currentSettings.portalUrl
        unlockCmd = currentSettings.unlockCommand
        lockCmd = currentSettings.lockCommand
        startCmd = currentSettings.engineStartCommand
        stopCmd = currentSettings.engineStopCommand
        trunkCmd = currentSettings.trunkCommand
        gpsCmd = currentSettings.gpsCommand
        antiTheftOnCmd = currentSettings.antiTheftEnableCommand
        antiTheftOffCmd = currentSettings.antiTheftDisableCommand
    }

    val draftSettings = currentSettings.copy(
        carName = carName,
        carPhoneNumber = carPhone,
        securityPin = securityPin,
        autoPrefixPin = autoPrefixPin,
        directSmsMode = directSmsMode,
        biometricLockEnabled = biometricLockEnabled,
        onboardingCompleted = true,
        portalUrl = portalUrl,
        unlockCommand = unlockCmd,
        lockCommand = lockCmd,
        engineStartCommand = startCmd,
        engineStopCommand = stopCmd,
        trunkCommand = trunkCmd,
        gpsCommand = gpsCmd,
        antiTheftEnableCommand = antiTheftOnCmd,
        antiTheftDisableCommand = antiTheftOffCmd
    )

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
                    Text(
                        text = "تنظیمات دستورات پیامکی",
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "بازگشت"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 620.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SettingsSectionCard(title = "اطلاعات خودرو و سیم‌کارت ماژول") {
                    SettingsTextField(
                        value = carName,
                        onValueChange = { carName = it },
                        label = "نام خودرو",
                        placeholder = "مثلاً پژو ۴۰۵ SLX ایرانیزه",
                        icon = Icons.Filled.DirectionsCar,
                        isLtr = false,
                        testTag = "input_car_name"
                    )

                    SettingsTextField(
                        value = carPhone,
                        onValueChange = { carPhone = it },
                        label = "شماره سیم‌کارت خودرو",
                        placeholder = "09123456789",
                        icon = Icons.Filled.PhoneAndroid,
                        keyboardType = KeyboardType.Phone,
                        isLtr = true,
                        testTag = "input_car_phone"
                    )

                    SettingsTextField(
                        value = securityPin,
                        onValueChange = { securityPin = it },
                        label = "رمز ماژول کی‌لس (اختیاری)",
                        placeholder = "مثلاً 1234",
                        icon = Icons.Filled.Pin,
                        keyboardType = KeyboardType.Number,
                        isLtr = true,
                        testTag = "input_pin"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "افزودن خودکار رمز به ابتدای دستور",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "یا از {PIN} در هر جای متن دستور استفاده کنید",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoPrefixPin,
                            onCheckedChange = { autoPrefixPin = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = ElectricCyan)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ارسال مستقیم پیامک",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (directSmsMode) {
                                    if (hasSmsPermission) "پیامک مستقیماً بدون باز شدن برنامه ارسال می‌شود"
                                    else "هنگام ارسال، مجوز پیامک درخواست می‌شود"
                                } else {
                                    "صفحه پیامک گوشی با متن آماده باز می‌شود"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (directSmsMode && hasSmsPermission) EmeraldEngine else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = directSmsMode,
                            onCheckedChange = { directSmsMode = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = ElectricCyan)
                        )
                    }
                }

                // Vehicle Web Portal URL Configuration
                SettingsSectionCard(title = "پورتال تحت وب خودرو") {
                    SettingsTextField(
                        value = portalUrl,
                        onValueChange = { portalUrl = it },
                        label = "آدرس پورتال خودرو",
                        placeholder = "https://panel.example.com یا 192.168.1.50",
                        icon = Icons.Filled.Language,
                        keyboardType = KeyboardType.Uri,
                        isLtr = true,
                        testTag = "input_portal_url"
                    )
                    val resolvedPortal = draftSettings.normalizedPortalUrl()
                    Text(
                        text = if (resolvedPortal.isNotEmpty()) {
                            "آدرس فعال پورتال: $resolvedPortal"
                        } else {
                            "آدرس پنل تحت وب ردیاب یا سرویس آنلاین خودرو را وارد کنید تا از بخش پورتال باز شود."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (resolvedPortal.isNotEmpty()) EmeraldEngine else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Biometric / Fingerprint Security Settings
                SettingsSectionCard(title = "امنیت و ورود با اثر انگشت") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = null,
                                tint = if (biometricLockEnabled) EmeraldEngine else ElectricCyan,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "فعال‌سازی ورود با اثر انگشت",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = biometricAvailability.statusTextFa,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (biometricAvailability.canEnable) EmeraldEngine else AmberFlasher
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = biometricLockEnabled,
                            onCheckedChange = { wantEnable ->
                                if (!wantEnable) {
                                    biometricLockEnabled = false
                                    biometricFeedback = "قفل ورود با اثر انگشت غیرفعال شد (برای اعمال ذخیره کنید)"
                                } else if (!biometricAvailability.canEnable) {
                                    biometricFeedback = "ابتدا در تنظیمات سیستم گوشی یک اثر انگشت ثبت کنید"
                                } else if (activity != null) {
                                    BiometricAuthHelper.authenticate(
                                        activity = activity,
                                        title = "تایید فعال‌سازی اثر انگشت",
                                        subtitle = "برای فعال‌کردن قفل برنامه اثر انگشت خود را اسکن کنید",
                                        onSuccess = {
                                            biometricLockEnabled = true
                                            biometricFeedback = "اثر انگشت تایید شد • برای اعمال نهایی «ذخیره تنظیمات» را بزنید"
                                        },
                                        onError = { msg ->
                                            biometricFeedback = msg
                                        }
                                    )
                                } else {
                                    biometricLockEnabled = true
                                }
                            },
                            modifier = Modifier.testTag("switch_biometric_lock"),
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldEngine)
                        )
                    }

                    if (biometricAvailability.canEnable && activity != null) {
                        OutlinedButton(
                            onClick = {
                                BiometricAuthHelper.authenticate(
                                    activity = activity,
                                    title = "آزمایش حسگر اثر انگشت",
                                    subtitle = "اثر انگشت خود را روی حسگر قرار دهید",
                                    onSuccess = {
                                        biometricFeedback = "حسگر اثر انگشت با موفقیت تایید شد"
                                    },
                                    onError = { msg ->
                                        biometricFeedback = msg
                                    }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("test_biometric_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("آزمایش تایید اثر انگشت", color = ElectricCyan)
                        }
                    }

                    biometricFeedback?.let { feedback ->
                        Text(
                            text = feedback,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (feedback.contains("تایید شد")) EmeraldEngine else CrimsonLock
                        )
                    }
                }

                // Quick Presets
                SettingsSectionCard(title = "الگوهای آماده دستورات") {
                    Text(
                        text = "می‌توانید یکی از فرمت‌های رایج ماژول‌های GSM را انتخاب و سپس ویرایش کنید:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PresetChip(label = "استاندارد (انگلیسی)") {
                            unlockCmd = "UNLOCK"
                            lockCmd = "LOCK"
                            startCmd = "START"
                            stopCmd = "STOP"
                            trunkCmd = "TRUNK"
                            gpsCmd = "GPS"
                            antiTheftOnCmd = "ARM"
                            antiTheftOffCmd = "DISARM"
                        }
                        PresetChip(label = "کددار (*PIN#...#)") {
                            unlockCmd = "*{PIN}#UNLOCK#"
                            lockCmd = "*{PIN}#LOCK#"
                            startCmd = "*{PIN}#START#"
                            stopCmd = "*{PIN}#STOP#"
                            trunkCmd = "*{PIN}#TRUNK#"
                            gpsCmd = "*{PIN}#GPS#"
                            antiTheftOnCmd = "*{PIN}#ARM#"
                            antiTheftOffCmd = "*{PIN}#DISARM#"
                        }
                        PresetChip(label = "دستور عددی (1..8)") {
                            unlockCmd = "2"
                            lockCmd = "1"
                            startCmd = "3"
                            stopCmd = "4"
                            trunkCmd = "5"
                            gpsCmd = "6"
                            antiTheftOnCmd = "7"
                            antiTheftOffCmd = "8"
                        }
                    }
                }

                // Custom SMS Commands Section
                SettingsSectionCard(title = "متن دستورات پیامکی ریموت و ضد سرقت") {
                    SettingsTextField(
                        value = unlockCmd,
                        onValueChange = { unlockCmd = it },
                        label = "دستور باز کردن درها",
                        placeholder = "UNLOCK",
                        icon = Icons.Filled.LockOpen,
                        isLtr = true,
                        testTag = "cmd_unlock"
                    )
                    SettingsTextField(
                        value = lockCmd,
                        onValueChange = { lockCmd = it },
                        label = "دستور قفل کردن درها",
                        placeholder = "LOCK",
                        icon = Icons.Filled.Lock,
                        isLtr = true,
                        testTag = "cmd_lock"
                    )
                    SettingsTextField(
                        value = startCmd,
                        onValueChange = { startCmd = it },
                        label = "دستور روشن کردن خودرو (استارت)",
                        placeholder = "START",
                        icon = Icons.Filled.PowerSettingsNew,
                        isLtr = true,
                        testTag = "cmd_start"
                    )
                    SettingsTextField(
                        value = stopCmd,
                        onValueChange = { stopCmd = it },
                        label = "دستور خاموش کردن خودرو",
                        placeholder = "STOP",
                        icon = Icons.Filled.PowerSettingsNew,
                        isLtr = true,
                        testTag = "cmd_stop"
                    )
                    SettingsTextField(
                        value = trunkCmd,
                        onValueChange = { trunkCmd = it },
                        label = "دستور باز کردن صندوق",
                        placeholder = "TRUNK",
                        icon = Icons.Filled.Sms,
                        isLtr = true,
                        testTag = "cmd_trunk"
                    )
                    SettingsTextField(
                        value = gpsCmd,
                        onValueChange = { gpsCmd = it },
                        label = "دستور استعلام موقعیت GPS ردیاب",
                        placeholder = "GPS",
                        icon = Icons.Filled.GpsFixed,
                        isLtr = true,
                        testTag = "cmd_gps"
                    )
                    SettingsTextField(
                        value = antiTheftOnCmd,
                        onValueChange = { antiTheftOnCmd = it },
                        label = "دستور فعال‌سازی ضد سرقت",
                        placeholder = "ARM",
                        icon = Icons.Filled.Shield,
                        isLtr = true,
                        testTag = "cmd_anti_theft_on"
                    )
                    SettingsTextField(
                        value = antiTheftOffCmd,
                        onValueChange = { antiTheftOffCmd = it },
                        label = "دستور غیرفعال‌سازی ضد سرقت",
                        placeholder = "DISARM",
                        icon = Icons.Filled.LockOpen,
                        isLtr = true,
                        testTag = "cmd_anti_theft_off"
                    )

                    Surface(
                        color = CockpitObsidian,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CockpitOutline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "پیش‌نمایش پیامک ارسالی استارت خودرو:",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberFlasher
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = draftSettings.resolveSmsPayload(CarActionType.ENGINE_START),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 13.sp,
                                    color = ElectricCyan
                                )
                            }
                        }
                    }
                }

                // Save & Reset Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onResetDefaults,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(54.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("reset_settings_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, CockpitOutline)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("پیش‌فرض")
                    }

                    Button(
                        onClick = {
                            onSave(draftSettings)
                            onBack()
                        },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(54.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("save_settings_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = CockpitObsidian
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ذخیره تنظیمات")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
internal fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CockpitCard),
        border = BorderStroke(1.dp, CockpitOutline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = ElectricCyan
            )
            content()
        }
    }
}

@Composable
internal fun PresetChip(
    label: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = false,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = CockpitObsidian,
            labelColor = MaterialTheme.colorScheme.onBackground
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = false,
            borderColor = CockpitOutline
        )
    )
}

@Composable
internal fun SettingsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    icon: ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    isLtr: Boolean,
    testTag: String
) {
    val textStyle = if (isLtr) {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onBackground
        )
    } else {
        MaterialTheme.typography.bodyLarge
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        label = { Text(label) },
        placeholder = { Text(placeholder, color = Color(0xFF64748B)) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ElectricCyan
            )
        },
        singleLine = true,
        textStyle = textStyle,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ElectricCyan,
            unfocusedBorderColor = CockpitOutline,
            focusedLabelColor = ElectricCyan,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedContainerColor = CockpitObsidian.copy(alpha = 0.55f),
            unfocusedContainerColor = CockpitObsidian.copy(alpha = 0.35f)
        )
    )
}
