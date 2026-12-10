package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CarActionType
import com.example.model.IranianCarCatalog
import com.example.model.KeylessSettings
import com.example.ui.theme.AmberFlasher
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitObsidian
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldEngine
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentSettings: KeylessSettings,
    hasSmsPermission: Boolean,
    onOpenCarCatalog: () -> Unit,
    onSave: (KeylessSettings) -> Unit,
    onResetDefaults: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var carName by remember { mutableStateOf(currentSettings.carName) }
    var carPhone by remember { mutableStateOf(currentSettings.carPhoneNumber) }
    var securityPin by remember { mutableStateOf(currentSettings.securityPin) }
    var autoPrefixPin by remember { mutableStateOf(currentSettings.autoPrefixPin) }
    var directSmsMode by remember { mutableStateOf(currentSettings.directSmsMode) }

    var unlockCmd by remember { mutableStateOf(currentSettings.unlockCommand) }
    var lockCmd by remember { mutableStateOf(currentSettings.lockCommand) }
    var startCmd by remember { mutableStateOf(currentSettings.engineStartCommand) }
    var stopCmd by remember { mutableStateOf(currentSettings.engineStopCommand) }
    var flasherCmd by remember { mutableStateOf(currentSettings.flasherCommand) }
    var trunkCmd by remember { mutableStateOf(currentSettings.trunkCommand) }

    LaunchedEffect(currentSettings.selectedCarId) {
        carName = currentSettings.carName
    }

    LaunchedEffect(
        currentSettings.carPhoneNumber,
        currentSettings.securityPin,
        currentSettings.autoPrefixPin,
        currentSettings.directSmsMode,
        currentSettings.unlockCommand,
        currentSettings.lockCommand,
        currentSettings.engineStartCommand,
        currentSettings.engineStopCommand,
        currentSettings.flasherCommand,
        currentSettings.trunkCommand
    ) {
        carPhone = currentSettings.carPhoneNumber
        securityPin = currentSettings.securityPin
        autoPrefixPin = currentSettings.autoPrefixPin
        directSmsMode = currentSettings.directSmsMode
        unlockCmd = currentSettings.unlockCommand
        lockCmd = currentSettings.lockCommand
        startCmd = currentSettings.engineStartCommand
        stopCmd = currentSettings.engineStopCommand
        flasherCmd = currentSettings.flasherCommand
        trunkCmd = currentSettings.trunkCommand
    }

    val selectedModel = IranianCarCatalog.findById(currentSettings.selectedCarId)

    val draftSettings = KeylessSettings(
        selectedCarId = currentSettings.selectedCarId,
        selectedColorId = currentSettings.selectedColorId,
        carName = carName,
        carPhoneNumber = carPhone,
        securityPin = securityPin,
        autoPrefixPin = autoPrefixPin,
        directSmsMode = directSmsMode,
        unlockCommand = unlockCmd,
        lockCommand = lockCmd,
        engineStartCommand = startCmd,
        engineStopCommand = stopCmd,
        flasherCommand = flasherCmd,
        trunkCommand = trunkCmd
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
                // Iranian Vehicle Selector (Company & Model Browser)
                SettingsSectionCard(title = "انتخاب خودرو (کمپانی و مدل)") {
                    Surface(
                        onClick = onOpenCarCatalog,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("browse_cars_button"),
                        shape = RoundedCornerShape(16.dp),
                        color = CockpitObsidian,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = selectedModel.drawableRes),
                                contentDescription = selectedModel.nameFa,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(96.dp)
                                    .height(68.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CockpitSurface)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Factory,
                                        contentDescription = null,
                                        tint = ElectricCyan,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = selectedModel.manufacturer.titleFa,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ElectricCyan
                                    )
                                }
                                Text(
                                    text = selectedModel.nameFa,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "${selectedModel.bodyStyle.titleFa} • ${selectedModel.rimLabelFa}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = "مرور خودروها",
                                tint = ElectricCyan
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenCarCatalog,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_catalog_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DirectionsCar,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "مرور کمپانی‌ها و مدل‌های ایرانی",
                            color = ElectricCyan
                        )
                    }
                }

                // Vehicle & SIM Card Settings
                SettingsSectionCard(title = "اطلاعات خودرو و سیم‌کارت ماژول") {
                    SettingsTextField(
                        value = carName,
                        onValueChange = { carName = it },
                        label = "نام نمایشی خودرو",
                        placeholder = "مثلاً پژو ۴۰۵ GLX",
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
                            flasherCmd = "FLASH"
                            trunkCmd = "TRUNK"
                        }
                        PresetChip(label = "کددار (*PIN#...#)") {
                            unlockCmd = "*{PIN}#UNLOCK#"
                            lockCmd = "*{PIN}#LOCK#"
                            startCmd = "*{PIN}#START#"
                            stopCmd = "*{PIN}#STOP#"
                            flasherCmd = "*{PIN}#FLASH#"
                            trunkCmd = "*{PIN}#TRUNK#"
                        }
                        PresetChip(label = "دستور عددی (1..6)") {
                            unlockCmd = "2"
                            lockCmd = "1"
                            startCmd = "3"
                            stopCmd = "4"
                            flasherCmd = "5"
                            trunkCmd = "6"
                        }
                    }
                }

                // Custom SMS Commands Section
                SettingsSectionCard(title = "متن دستورات پیامکی ریموت") {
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
                        value = flasherCmd,
                        onValueChange = { flasherCmd = it },
                        label = "دستور فلاشر و ردیابی",
                        placeholder = "FLASH",
                        icon = Icons.Filled.FlashlightOn,
                        isLtr = true,
                        testTag = "cmd_flasher"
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

                    // Live payload preview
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
private fun SettingsSectionCard(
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
private fun PresetChip(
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
private fun SettingsTextField(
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
