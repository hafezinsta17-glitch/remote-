package com.example

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.model.CarActionType
import com.example.security.BiometricAuthHelper
import com.example.ui.screens.BiometricLockScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.OfflineTrackerScreen
import com.example.ui.screens.OnboardingSetupScreen
import com.example.ui.screens.PortalScreen
import com.example.ui.screens.RemoteScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitObsidian
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceWhite
import com.example.ui.theme.KeylessCarTheme
import com.example.model.ElmConnectionState
import com.example.model.SsatParamId
import com.example.viewmodel.DiagEvent
import com.example.viewmodel.DiagViewModel
import com.example.viewmodel.KeylessUiEvent
import com.example.viewmodel.KeylessViewModel

const val ROUTE_REMOTE = "remote"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_TRACKER = "tracker"
const val ROUTE_PORTAL = "portal"
const val ROUTE_DIAG = "diagnostics"

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KeylessCarTheme(darkTheme = true) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    KeylessCarApp()
                }
            }
        }
    }
}

@Composable
fun KeylessCarApp(
    viewModel: KeylessViewModel = viewModel(),
    diagViewModel: DiagViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val navController = rememberNavController()

    val carState by viewModel.carState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isSettingsLoaded by viewModel.isSettingsLoaded.collectAsStateWithLifecycle()
    val isAppUnlocked by viewModel.isAppUnlocked.collectAsStateWithLifecycle()
    val trackPoints by viewModel.trackPoints.collectAsStateWithLifecycle()
    val selectedTrackPointId by viewModel.selectedTrackPointId.collectAsStateWithLifecycle()
    val filterTrackerByCarPhone by viewModel.filterTrackerByCarPhone.collectAsStateWithLifecycle()
    val isSyncingSms by viewModel.isSyncingSms.collectAsStateWithLifecycle()
    val smsLogs by viewModel.smsLogs.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val diagState by diagViewModel.uiState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    var lastSnackbarError by remember { mutableStateOf(false) }
    var pendingSmsAction by remember { mutableStateOf<CarActionType?>(null) }
    var biometricErrorMessage by remember { mutableStateOf<String?>(null) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingSmsAction
        pendingSmsAction = null
        viewModel.onPermissionResult(granted = granted, fallbackAction = action)
    }

    val smsReadPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val readGranted = results[Manifest.permission.READ_SMS] == true
        viewModel.onSmsReadPermissionsResult(readGranted)
    }

    var btPermissionRequestedAtMs by remember { mutableStateOf(0L) }
    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            diagViewModel.onBluetoothPermissionsResult(granted = true)
            return@rememberLauncherForActivityResult
        }
        val elapsedMs = System.currentTimeMillis() - btPermissionRequestedAtMs
        val act = activity
        val canShowRationale = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            act != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(act, Manifest.permission.BLUETOOTH_CONNECT)
        // If Android returned false almost instantaneously with rationale=false, the OS suppressed
        // the permission dialog (permanently denied). Route directly to App Details Settings.
        val suppressedBySystem = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !canShowRationale &&
            elapsedMs in 0..500L
        diagViewModel.onBluetoothPermissionsResult(
            granted = false,
            suppressedBySystem = suppressedBySystem
        )
        if (suppressedBySystem) {
            openAppPermissionSettings(context)
        }
    }

    fun isActivityReadyForPrompt(): Boolean =
        activity != null &&
            !activity.isFinishing &&
            !activity.isDestroyed &&
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is KeylessUiEvent.ShowMessage -> {
                    launch {
                        lastSnackbarError = event.isError
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(
                            message = event.text,
                            duration = SnackbarDuration.Short
                        )
                    }
                }
                is KeylessUiEvent.RequestSmsPermission -> {
                    pendingSmsAction = event.pendingAction
                    if (isActivityReadyForPrompt()) {
                        try {
                            smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                        } catch (_: Exception) {
                            pendingSmsAction = null
                            viewModel.onSmsPermissionLaunchFailed()
                        }
                    } else {
                        pendingSmsAction = null
                        viewModel.onSmsPermissionLaunchFailed()
                    }
                }
                is KeylessUiEvent.RequestSmsReadPermissions -> {
                    if (isActivityReadyForPrompt()) {
                        try {
                            smsReadPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_SMS,
                                    Manifest.permission.RECEIVE_SMS
                                )
                            )
                        } catch (_: Exception) {
                            viewModel.onSmsPermissionLaunchFailed()
                        }
                    } else {
                        viewModel.onSmsPermissionLaunchFailed()
                    }
                }
            }
        }
    }

    LaunchedEffect(diagViewModel) {
        diagViewModel.events.collect { event ->
            when (event) {
                is DiagEvent.Toast -> {
                    launch {
                        lastSnackbarError = event.isError
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(
                            message = event.message,
                            duration = SnackbarDuration.Short
                        )
                    }
                }
                DiagEvent.RequestBluetoothPermissions -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val alreadyGranted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.BLUETOOTH_CONNECT
                        ) == PackageManager.PERMISSION_GRANTED
                        if (alreadyGranted) {
                            diagViewModel.onBluetoothPermissionsResult(granted = true)
                        } else if (isActivityReadyForPrompt()) {
                            try {
                                btPermissionRequestedAtMs = System.currentTimeMillis()
                                btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            } catch (_: Exception) {
                                diagViewModel.onBluetoothPermissionLaunchFailed()
                            }
                        } else {
                            diagViewModel.onBluetoothPermissionLaunchFailed()
                        }
                    } else {
                        diagViewModel.onBluetoothPermissionsResult(granted = true)
                    }
                }
                DiagEvent.OpenAppSettings -> {
                    openAppPermissionSettings(context)
                }
            }
        }
    }

    if (!isSettingsLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CockpitObsidian)
        )
        return
    }

    if (!settings.onboardingCompleted) {
        OnboardingSetupScreen(
            initialSettings = settings,
            onComplete = { configured -> viewModel.completeOnboarding(configured) },
            onSkip = { viewModel.skipOnboarding() }
        )
        return
    }

    if (settings.biometricLockEnabled && !isAppUnlocked) {
        BiometricLockScreen(
            carName = settings.carName,
            errorMessage = biometricErrorMessage,
            onRequestBiometric = {
                if (activity != null) {
                    val availability = BiometricAuthHelper.checkAvailability(activity)
                    if (availability.canEnable) {
                        biometricErrorMessage = null
                        BiometricAuthHelper.authenticate(
                            activity = activity,
                            title = "ورود با اثر انگشت",
                            subtitle = "برای دسترسی به ${settings.carName} هویت خود را تایید کنید",
                            onSuccess = {
                                biometricErrorMessage = null
                                viewModel.onBiometricUnlocked()
                            },
                            onError = { msg ->
                                biometricErrorMessage = msg
                            }
                        )
                    } else {
                        biometricErrorMessage = availability.statusTextFa
                    }
                }
            }
        )
        return
    }

    val selectedTrackPoint = remember(trackPoints, selectedTrackPointId) {
        trackPoints.firstOrNull { it.id == selectedTrackPointId } ?: trackPoints.firstOrNull()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    modifier = Modifier.padding(12.dp),
                    shape = RoundedCornerShape(14.dp),
                    containerColor = CockpitCardElevated,
                    contentColor = IceWhite,
                    actionColor = if (lastSnackbarError) CrimsonLock else ElectricCyan
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding().coerceAtMost(0.dp))
        ) {
            NavHost(
                navController = navController,
                startDestination = ROUTE_REMOTE
            ) {
                composable(ROUTE_REMOTE) {
                    RemoteScreen(
                        carState = carState,
                        settings = settings,
                        smsLogs = smsLogs,
                        hasTrackPoint = trackPoints.isNotEmpty(),
                        isSending = isSending,
                        speedReading = diagState.liveReadings[SsatParamId.VEHICLE_SPEED],
                        rpmReading = diagState.liveReadings[SsatParamId.RPM],
                        isDiagConnected = diagState.connectionState is ElmConnectionState.Connected,
                        isDiagPolling = diagState.isPollingLive,
                        onActionClick = { action -> viewModel.triggerAction(action) },
                        onCallClick = { viewModel.callCar() },
                        onOpenDiag = {
                            navController.navigate(ROUTE_DIAG) {
                                launchSingleTop = true
                            }
                        },
                        onOpenPortal = {
                            navController.navigate(ROUTE_PORTAL) {
                                launchSingleTop = true
                            }
                        },
                        onOpenTracker = {
                            navController.navigate(ROUTE_TRACKER) {
                                launchSingleTop = true
                            }
                        },
                        onOpenSettings = {
                            navController.navigate(ROUTE_SETTINGS) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable(ROUTE_SETTINGS) {
                    SettingsScreen(
                        currentSettings = settings,
                        hasSmsPermission = viewModel.hasDirectSmsPermission(),
                        onSave = { updated -> viewModel.saveSettings(updated) },
                        onResetDefaults = { viewModel.resetCommandDefaults() },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(ROUTE_TRACKER) {
                    OfflineTrackerScreen(
                        settings = settings,
                        trackPoints = trackPoints,
                        selectedPoint = selectedTrackPoint,
                        hasSmsReadPermission = viewModel.hasSmsReadPermission(),
                        filterByCarPhone = filterTrackerByCarPhone,
                        isSyncingSms = isSyncingSms,
                        onToggleFilterByCarPhone = { viewModel.setFilterTrackerByCarPhone(it) },
                        onToggleAntiTheft = { enable -> viewModel.toggleAntiTheft(enable) },
                        onSelectPoint = { point -> viewModel.selectTrackPoint(point) },
                        onRequestLocationSms = { viewModel.requestGpsLocationSms() },
                        onSyncInboxSms = { viewModel.syncInboxCoordinates() },
                        onParseManualSms = { text -> viewModel.parseManualSmsText(text) },
                        onClearHistory = { viewModel.clearTrackHistory() },
                        onCopyCoordinates = { coords -> viewModel.notifyCoordinatesCopied(coords) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(ROUTE_PORTAL) {
                    PortalScreen(
                        settings = settings,
                        onOpenSettings = {
                            navController.navigate(ROUTE_SETTINGS) {
                                launchSingleTop = true
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(ROUTE_DIAG) {
                    DiagnosticsScreen(
                        onBack = { navController.popBackStack() },
                        diagViewModel = diagViewModel
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext?.findFragmentActivity()
    else -> null
}

private fun openAppPermissionSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

