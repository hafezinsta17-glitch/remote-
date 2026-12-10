package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.model.CarActionType
import com.example.ui.screens.CarCatalogScreen
import com.example.ui.screens.RemoteScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceWhite
import com.example.ui.theme.KeylessCarTheme
import com.example.viewmodel.KeylessUiEvent
import com.example.viewmodel.KeylessViewModel

const val ROUTE_REMOTE = "remote"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_CAR_CATALOG = "car_catalog"

class MainActivity : ComponentActivity() {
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
    viewModel: KeylessViewModel = viewModel()
) {
    val navController = rememberNavController()
    val carState by viewModel.carState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val smsLogs by viewModel.smsLogs.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var lastSnackbarError by remember { mutableStateOf(false) }
    var pendingSmsAction by remember { mutableStateOf<CarActionType?>(null) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingSmsAction
        pendingSmsAction = null
        viewModel.onPermissionResult(granted = granted, pendingAction = action)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is KeylessUiEvent.ShowMessage -> {
                    lastSnackbarError = event.isError
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = event.text,
                        duration = SnackbarDuration.Short
                    )
                }
                is KeylessUiEvent.RequestSmsPermission -> {
                    pendingSmsAction = event.pendingAction
                    smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                }
            }
        }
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
                        isSending = isSending,
                        onActionClick = { action -> viewModel.triggerAction(action) },
                        onOpenCarCatalog = {
                            navController.navigate(ROUTE_CAR_CATALOG) {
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
                        onOpenCarCatalog = {
                            navController.navigate(ROUTE_CAR_CATALOG) {
                                launchSingleTop = true
                            }
                        },
                        onSave = { updated -> viewModel.saveSettings(updated) },
                        onResetDefaults = { viewModel.resetCommandDefaults() },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(ROUTE_CAR_CATALOG) {
                    CarCatalogScreen(
                        selectedCarId = settings.selectedCarId,
                        onSelectCar = { model ->
                            viewModel.selectVehicle(model.id, model.nameFa)
                            navController.popBackStack()
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
