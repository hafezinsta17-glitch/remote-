package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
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

@Composable
fun OnboardingSetupScreen(
    initialSettings: KeylessSettings,
    onComplete: (KeylessSettings) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricAvailability = remember(context) { BiometricAuthHelper.checkAvailability(context) }

    var carPhone by remember { mutableStateOf(initialSettings.carPhoneNumber) }
    var securityPin by remember { mutableStateOf(initialSettings.securityPin) }
    var autoPrefixPin by remember { mutableStateOf(initialSettings.autoPrefixPin) }
    var biometricLockEnabled by remember { mutableStateOf(initialSettings.biometricLockEnabled) }
    var biometricFeedback by remember { mutableStateOf<String?>(null) }

    var unlockCmd by remember { mutableStateOf(initialSettings.unlockCommand) }
    var lockCmd by remember { mutableStateOf(initialSettings.lockCommand) }
    var startCmd by remember { mutableStateOf(initialSettings.engineStartCommand) }
    var stopCmd by remember { mutableStateOf(initialSettings.engineStopCommand) }
    var trunkCmd by remember { mutableStateOf(initialSettings.trunkCommand) }
    var gpsCmd by remember { mutableStateOf(initialSettings.gpsCommand) }
    var antiTheftOnCmd by remember { mutableStateOf(initialSettings.antiTheftEnableCommand) }
    var antiTheftOffCmd by remember { mutableStateOf(initialSettings.antiTheftDisableCommand) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CockpitObsidian,
        contentWindowInsets = WindowInsets.navigationBars,
        bottomBar = {
            Surface(
                color = CockpitSurface,
                border = BorderStroke(1.dp, CockpitOutline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .weight(0.8f)
                            .height(52.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("onboarding_skip_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, CockpitOutline)
                    ) {
                        Text(
                            text = "رد کردن",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = {
                            onComplete(
                                initialSettings.copy(
                                    carPhoneNumber = carPhone,
                                    securityPin = securityPin,
                                    autoPrefixPin = autoPrefixPin,
                                    biometricLockEnabled = biometricLockEnabled,
                                    onboardingCompleted = true,
                                    unlockCommand = unlockCmd,
                                    lockCommand = lockCmd,
                                    engineStartCommand = startCmd,
                                    engineStopCommand = stopCmd,
                                    trunkCommand = trunkCmd,
                                    gpsCommand = gpsCmd,
                                    antiTheftEnableCommand = antiTheftOnCmd,
                                    antiTheftDisableCommand = antiTheftOffCmd
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .height(52.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("onboarding_save_button"),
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
                        Text(
                            text = "ذخیره و ورود به برنامه",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 620.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Welcome Banner
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = CockpitCard,
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        ElectricCyan.copy(alpha = 0.12f),
                                        CockpitCard
                                    )
                                )
                            )
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(ElectricCyan.copy(alpha = 0.16f))
                                .border(1.dp, ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DirectionsCar,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "راه‌اندازی اولیه ریموت پژو ۴۰۵",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "پیش از ورود به صفحه اصلی، دستورات پیامکی ماژول خودرو و قفل اثر انگشت خود را تنظیم کنید.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Step 1: Vehicle SIM & PIN
                SettingsSectionCard(title = "۱. شماره سیم‌کارت ماژول و رمز") {
                    SettingsTextField(
                        value = carPhone,
                        onValueChange = { carPhone = it },
                        label = "شماره سیم‌کارت خودرو",
                        placeholder = "09123456789",
                        icon = Icons.Filled.PhoneAndroid,
                        keyboardType = KeyboardType.Phone,
                        isLtr = true,
                        testTag = "onboarding_car_phone"
                    )
                    SettingsTextField(
                        value = securityPin,
                        onValueChange = { securityPin = it },
                        label = "رمز ماژول کی‌لس (اختیاری)",
                        placeholder = "مثلاً 1234",
                        icon = Icons.Filled.Pin,
                        keyboardType = KeyboardType.Number,
                        isLtr = true,
                        testTag = "onboarding_pin"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "افزودن خودکار رمز به ابتدای دستورات",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = autoPrefixPin,
                            onCheckedChange = { autoPrefixPin = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = ElectricCyan)
                        )
                    }
                }

                // Step 2: Fingerprint Login Setup
                SettingsSectionCard(title = "۲. تنظیم ورود با اثر انگشت") {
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
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "فعال‌سازی قفل اثر انگشت در ورود",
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
                                    biometricFeedback = "قفل ورود با اثر انگشت غیرفعال باقی می‌ماند"
                                } else if (!biometricAvailability.canEnable) {
                                    biometricFeedback = "ابتدا در تنظیمات گوشی اثر انگشت ثبت کنید"
                                } else if (activity != null) {
                                    BiometricAuthHelper.authenticate(
                                        activity = activity,
                                        title = "تایید اثر انگشت",
                                        subtitle = "برای فعال‌سازی قفل امنیتی برنامه اثر انگشت را اسکن کنید",
                                        onSuccess = {
                                            biometricLockEnabled = true
                                            biometricFeedback = "اثر انگشت با موفقیت تایید و فعال شد"
                                        },
                                        onError = { msg ->
                                            biometricFeedback = msg
                                        }
                                    )
                                } else {
                                    biometricLockEnabled = true
                                }
                            },
                            modifier = Modifier.testTag("onboarding_biometric_switch"),
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldEngine)
                        )
                    }

                    biometricFeedback?.let { feedback ->
                        Text(
                            text = feedback,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (feedback.contains("تایید")) EmeraldEngine else CrimsonLock
                        )
                    }
                }

                // Step 3: SMS Commands Configuration
                SettingsSectionCard(title = "۳. تنظیم دستورات پیامکی") {
                    Text(
                        text = "الگوی دستورات ماژول خودرو را انتخاب کنید یا هر دستور را دلخواه ویرایش کنید:",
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

                    SettingsTextField(
                        value = unlockCmd,
                        onValueChange = { unlockCmd = it },
                        label = "دستور باز کردن درها",
                        placeholder = "UNLOCK",
                        icon = Icons.Filled.LockOpen,
                        isLtr = true,
                        testTag = "onboarding_cmd_unlock"
                    )
                    SettingsTextField(
                        value = lockCmd,
                        onValueChange = { lockCmd = it },
                        label = "دستور قفل کردن درها",
                        placeholder = "LOCK",
                        icon = Icons.Filled.Lock,
                        isLtr = true,
                        testTag = "onboarding_cmd_lock"
                    )
                    SettingsTextField(
                        value = startCmd,
                        onValueChange = { startCmd = it },
                        label = "دستور استارت خودرو",
                        placeholder = "START",
                        icon = Icons.Filled.PowerSettingsNew,
                        isLtr = true,
                        testTag = "onboarding_cmd_start"
                    )
                    SettingsTextField(
                        value = stopCmd,
                        onValueChange = { stopCmd = it },
                        label = "دستور خاموش کردن خودرو",
                        placeholder = "STOP",
                        icon = Icons.Filled.PowerSettingsNew,
                        isLtr = true,
                        testTag = "onboarding_cmd_stop"
                    )
                    SettingsTextField(
                        value = trunkCmd,
                        onValueChange = { trunkCmd = it },
                        label = "دستور باز کردن صندوق",
                        placeholder = "TRUNK",
                        icon = Icons.Filled.Sms,
                        isLtr = true,
                        testTag = "onboarding_cmd_trunk"
                    )
                    SettingsTextField(
                        value = gpsCmd,
                        onValueChange = { gpsCmd = it },
                        label = "دستور استعلام موقعیت GPS",
                        placeholder = "GPS",
                        icon = Icons.Filled.GpsFixed,
                        isLtr = true,
                        testTag = "onboarding_cmd_gps"
                    )
                    SettingsTextField(
                        value = antiTheftOnCmd,
                        onValueChange = { antiTheftOnCmd = it },
                        label = "دستور فعال‌سازی ضد سرقت",
                        placeholder = "ARM",
                        icon = Icons.Filled.Shield,
                        isLtr = true,
                        testTag = "onboarding_cmd_arm"
                    )
                    SettingsTextField(
                        value = antiTheftOffCmd,
                        onValueChange = { antiTheftOffCmd = it },
                        label = "دستور غیرفعال‌سازی ضد سرقت",
                        placeholder = "DISARM",
                        icon = Icons.Filled.LockOpen,
                        isLtr = true,
                        testTag = "onboarding_cmd_disarm"
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
