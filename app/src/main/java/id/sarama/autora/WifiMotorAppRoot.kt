package id.sarama.autora

import androidx.compose.runtime.saveable.rememberSaveable

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import id.sarama.autora.data.AppLockMethod
import id.sarama.autora.network.ParkingLocationHelper
import id.sarama.autora.ui.components.ConnectionStatusToastOverlay
import id.sarama.autora.service.MotorDiscoveryService
import id.sarama.autora.ui.components.CockpitAdaptiveBackground
import id.sarama.autora.ui.components.FirstRunSecuritySetupDialog
import id.sarama.autora.ui.navigation.WifiMotorRoutes
import id.sarama.autora.ui.navigation.topLevelDestinations
import id.sarama.autora.ui.screens.DashboardScreen
import id.sarama.autora.ui.screens.GuideAndAboutScreen
import id.sarama.autora.ui.screens.IpNetworkScreen
import id.sarama.autora.ui.screens.OwnerVerificationRequest
import id.sarama.autora.ui.screens.PasswordScreen
import id.sarama.autora.ui.screens.PilihMotorScreen
import id.sarama.autora.ui.screens.SettingsHubScreen
import id.sarama.autora.ui.screens.rememberOwnerVerification
import id.sarama.autora.viewmodel.WifiMotorViewModel
import kotlinx.coroutines.delay

@Composable
internal fun WifiMotorAppRoot(
    viewModel: WifiMotorViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val context = LocalContext.current
    var showOtaDialog by remember { mutableStateOf(false) }
    var hasLocationPermission by remember {
        mutableStateOf(ParkingLocationHelper.hasLocationPermission(context))
    }
    var pendingParkingCapture by remember { mutableStateOf(false) }
    var passwordInitialTab by remember { mutableStateOf(AppLockMethod.PIN) }
    var suppressNextBackgroundLock by remember { mutableStateOf(false) }

    // Smart instant reconnect + auto-scan on Hotspot subnet change on launch (skip if already connected)
    LaunchedEffect(Unit) {
        if (!viewModel.uiState.value.isModuleConnected) {
            viewModel.quickReconnect(autoFallbackScan = true)
        }
    }

    // Real-time WiFi ConnectivityManager callback for instant auto-reconnect on signal return/drop
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                viewModel.onNetworkAvailabilityChanged(true)
            }

            override fun onLost(network: Network) {
                viewModel.onNetworkAvailabilityChanged(false)
            }
        }
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        runCatching { cm?.registerNetworkCallback(request, callback) }
        onDispose {
            runCatching { cm?.unregisterNetworkCallback(callback) }
        }
    }

    // Automatically check GitHub Releases once validated internet connectivity returns
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val internetCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                viewModel.refreshAppUpdateSilently(force = false)
            }
        }
        val internetRequest = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            .build()
        runCatching { cm?.registerNetworkCallback(internetRequest, internetCallback) }
        onDispose {
            runCatching { cm?.unregisterNetworkCallback(internetCallback) }
        }
    }

    // Pause auto-reconnect in background (battery-friendly) and resume immediately on foreground
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    suppressNextBackgroundLock = false
                    hasLocationPermission = ParkingLocationHelper.hasLocationPermission(context)
                    viewModel.onAppForegrounded()
                    viewModel.resumeConnectionOnForeground()
                    viewModel.refreshAppUpdateSilently()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.ensureStarterReleasedSafety()
                }
                Lifecycle.Event.ON_STOP -> {
                    viewModel.onAppBackgrounded(
                        keepWebSocketAlive = false,
                        shouldLockApp = !suppressNextBackgroundLock
                    )
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopAutoReconnectLoop()
        }
    }

    val alarmNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            ParkingLocationHelper.hasLocationPermission(context)
        hasLocationPermission = granted
        if (granted && pendingParkingCapture) {
            viewModel.captureParkingSpotNow()
        } else if (!granted && pendingParkingCapture && result[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            Toast.makeText(
                context,
                "Aktifkan izin Lokasi Tepat agar titik parkir tersimpan akurat.",
                Toast.LENGTH_LONG
            ).show()
        }
        pendingParkingCapture = false
    }

    fun requestLocationPermission(captureParkingAfter: Boolean = false) {
        pendingParkingCapture = captureParkingAfter
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    fun handleCaptureParkingSpot() {
        if (ParkingLocationHelper.hasLocationPermission(context)) {
            hasLocationPermission = true
            viewModel.captureParkingSpotNow()
        } else {
            requestLocationPermission(captureParkingAfter = true)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: WifiMotorRoutes.ROUTE_DASHBOARD
    val showTopLevelNav = topLevelDestinations.any { it.route == currentRoute }

    // Foreground-only fallback sync on Dashboard:
    // ZERO HTTP polling while WebSocket 2-way push is active (keeps UI completely stable with no refreshes).
    // Only runs gentle 2.5s recovery sync when module is connected via HTTP while WebSocket reconnects.
    LaunchedEffect(lifecycleOwner, currentRoute, uiState.isModuleConnected, uiState.isWebSocketConnected, uiState.isBleActive) {
        if (currentRoute == WifiMotorRoutes.ROUTE_DASHBOARD &&
            uiState.isModuleConnected &&
            !uiState.isWebSocketConnected &&
            !uiState.isBleActive
        ) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(2500L)
                    viewModel.pollStatusSilently()
                }
            }
        }
    }

    // Sambungan latar belakang selalu aktif: kendaraan menganggap ponsel yang hilang sebagai perampasan
    LaunchedEffect(
        lifecycleOwner,
        uiState.hasLoadedSettings,
        uiState.settings.hasValidSerial
    ) {
        if (!uiState.hasLoadedSettings) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (uiState.settings.hasValidSerial) {
                if (!MotorDiscoveryService.isRunning) {
                    MotorDiscoveryService.start(context)
                }
            } else if (MotorDiscoveryService.isRunning) {
                MotorDiscoveryService.stop(context)
            }
        }
    }

    // Alarm, Pengingat Kendaraan, dan sambungan latar belakang selalu aktif, jadi izin notifikasi diminta sekali di awal
    var notifPermissionAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.hasLoadedSettings, uiState.settings.firstRunSetupCompleted, uiState.settings.hasValidSerial) {
        if (!notifPermissionAsked &&
            uiState.hasLoadedSettings &&
            uiState.settings.firstRunSetupCompleted &&
            uiState.settings.hasValidSerial &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionAsked = true
            alarmNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Continuous foreground Hotspot auto-reconnect & auto-IP watcher while offline
    // Only runs when Phone Hotspot (or Setup AP 192.168.4.x) is active — never scans home/office WiFi routers.
    LaunchedEffect(
        lifecycleOwner,
        uiState.hasLoadedSettings,
        uiState.isModuleConnected,
        uiState.localNetwork.hasLocalLan
    ) {
        if (uiState.hasLoadedSettings &&
            !uiState.isModuleConnected &&
            uiState.localNetwork.hasLocalLan
        ) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var tick = 0
                while (true) {
                    val waitMs = when {
                        tick < 4 -> 3_000L
                        tick < 8 -> 6_000L
                        tick < 12 -> 12_000L
                        else -> 20_000L
                    }
                    delay(waitMs)
                    tick += 1
                    viewModel.runForegroundHotspotAutoDetectCycle(
                        forceScan = tick <= 2 || tick % 3 == 0
                    )
                }
            }
        }
    }

    val tabBackStack = remember { mutableStateListOf(WifiMotorRoutes.ROUTE_DASHBOARD) }
    var lastBackPressAtMs by remember { mutableLongStateOf(0L) }

    val switchTopLevelDestination = remember(navController) {
        { route: String ->
            if (navController.currentBackStackEntry?.destination?.route != route) {
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    val navigateTopLevel = remember(switchTopLevelDestination) {
        { route: String ->
            if (route == WifiMotorRoutes.ROUTE_DASHBOARD) {
                if (tabBackStack.size != 1 || tabBackStack.firstOrNull() != WifiMotorRoutes.ROUTE_DASHBOARD) {
                    tabBackStack.clear()
                    tabBackStack.add(WifiMotorRoutes.ROUTE_DASHBOARD)
                }
            } else if (tabBackStack.lastOrNull() != route) {
                tabBackStack.remove(route)
                if (tabBackStack.isEmpty()) {
                    tabBackStack.add(WifiMotorRoutes.ROUTE_DASHBOARD)
                }
                tabBackStack.add(route)
            }
            switchTopLevelDestination(route)
        }
    }

    fun handleTopLevelBack() {
        if (tabBackStack.size > 1) {
            tabBackStack.removeAt(tabBackStack.lastIndex)
            val previousRoute = tabBackStack.last()
            switchTopLevelDestination(previousRoute)
            return
        }
        if (currentRoute != WifiMotorRoutes.ROUTE_DASHBOARD) {
            tabBackStack.clear()
            tabBackStack.add(WifiMotorRoutes.ROUTE_DASHBOARD)
            switchTopLevelDestination(WifiMotorRoutes.ROUTE_DASHBOARD)
            return
        }
        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs - lastBackPressAtMs <= 2_000L) {
            (context as? Activity)?.finish()
        } else {
            lastBackPressAtMs = nowMs
            viewModel.emitCommandFeedback(
                message = "Tekan kembali sekali lagi untuk keluar"
            )
        }
    }
    val openNetworkRoute = remember(navigateTopLevel) { { navigateTopLevel(WifiMotorRoutes.ROUTE_NETWORK) } }
    val openMotorsRoute = remember(navigateTopLevel) { { navigateTopLevel(WifiMotorRoutes.ROUTE_MOTORS) } }
    // Kode Perangkat hanya diatur di satu tempat: formulir kendaraan di Garasi
    var openVehicleEditor by remember { mutableStateOf(false) }
    val openVehicleEditorRoute = remember(navigateTopLevel) {
        {
            openVehicleEditor = true
            navigateTopLevel(WifiMotorRoutes.ROUTE_MOTORS)
        }
    }
    val openPasswordRoute = remember(navController) {
        {
            passwordInitialTab = AppLockMethod.PIN
            if (navController.currentBackStackEntry?.destination?.route != WifiMotorRoutes.ROUTE_PASSWORD) {
                navController.navigate(WifiMotorRoutes.ROUTE_PASSWORD) {
                    launchSingleTop = true
                }
            }
        }
    }
    // Satu jalan memperbarui firmware, dipakai spanduk Kokpit dan menu Tentang
    val requestOwnerVerification = rememberOwnerVerification(
        uiState = uiState,
        onVerifyPin = viewModel::verifyOwnerPinAsync,
        onVerifyPattern = viewModel::verifyOwnerPatternAsync,
        onOpenPinSettings = openPasswordRoute
    )
    val openFirmwareUpdate: () -> Unit = {
        requestOwnerVerification(
            OwnerVerificationRequest(
                featureName = "Pembaruan Perangkat",
                subtitle = "Konfirmasi pemilik sebelum memperbarui perangkat lunak kendaraan",
                actionButtonLabel = "Lanjutkan",
                onVerified = {
                    viewModel.resetOtaState()
                    showOtaDialog = true
                }
            )
        )
    }
    val openPatternRoute = remember(navController) {
        {
            passwordInitialTab = AppLockMethod.PATTERN
            if (navController.currentBackStackEntry?.destination?.route != WifiMotorRoutes.ROUTE_PASSWORD) {
                navController.navigate(WifiMotorRoutes.ROUTE_PASSWORD) {
                    launchSingleTop = true
                }
            }
        }
    }
    val popBack = remember(navController) { { navController.popBackStack(); Unit } }
    val onQuickReconnectAuto = remember(viewModel) { { viewModel.quickReconnect(autoFallbackScan = true) } }
    val onExtendWarmUpOneMin = remember(viewModel) { { viewModel.extendWarmUpTimer(1) } }
    val onScanFromToast = remember(viewModel) {
        {
            viewModel.dismissCommandFeedback()
            viewModel.quickReconnect(autoFallbackScan = true)
        }
    }
    val onReconnectFromConnectionToast = remember(viewModel) {
        {
            viewModel.dismissConnectionToast()
            viewModel.quickReconnect(autoFallbackScan = true)
        }
    }
    val currentCaptureParkingSpot by rememberUpdatedState(::handleCaptureParkingSpot)
    val onCaptureParkingSpotStable = remember { { currentCaptureParkingSpot() } }
    val systemInDark = isSystemInDarkTheme()
    val effectiveDarkTheme = uiState.settings.resolvedDarkTheme(systemInDark)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        CockpitAdaptiveBackground(
            darkTheme = effectiveDarkTheme
        )

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        )
                )
            },
            bottomBar = {
                if (showTopLevelNav) {
                    CockpitFloatingNavBar(
                        currentRoute = currentRoute,
                        isModuleConnected = uiState.isModuleConnected,
                        isAutoReconnecting = uiState.isAutoReconnecting,
                        isSerialConfigured = uiState.settings.isSerialConfigured,
                        isCarMode = uiState.isCarMode,
                        onNavigate = navigateTopLevel
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    val tabOrder = remember {
                        mapOf(
                            WifiMotorRoutes.ROUTE_DASHBOARD to 0,
                            WifiMotorRoutes.ROUTE_MOTORS to 1,
                            WifiMotorRoutes.ROUTE_NETWORK to 2,
                            WifiMotorRoutes.ROUTE_SETTINGS to 3,
                            WifiMotorRoutes.ROUTE_GUIDE_ABOUT to 4
                        )
                    }
                    val emphasizedDecel = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
                    NavHost(
                        navController = navController,
                        startDestination = WifiMotorRoutes.ROUTE_DASHBOARD,
                        enterTransition = {
                            val fromRoute = initialState.destination.route
                            val toRoute = targetState.destination.route
                            val fromIdx = tabOrder[fromRoute]
                            val toIdx = tabOrder[toRoute]
                            when {
                                toRoute == WifiMotorRoutes.ROUTE_PASSWORD -> {
                                    slideInHorizontally(
                                        animationSpec = tween(250, easing = emphasizedDecel),
                                        initialOffsetX = { fullWidth -> fullWidth / 5 }
                                    ) + fadeIn(animationSpec = tween(200, easing = emphasizedDecel))
                                }
                                fromIdx != null && toIdx != null && fromIdx != toIdx -> {
                                    val dir = if (toIdx > fromIdx) 1 else -1
                                    slideInHorizontally(
                                        animationSpec = tween(250, easing = emphasizedDecel),
                                        initialOffsetX = { fullWidth -> dir * (fullWidth / 14) }
                                    ) + fadeIn(animationSpec = tween(210, delayMillis = 20, easing = emphasizedDecel))
                                }
                                else -> {
                                    fadeIn(animationSpec = tween(180, delayMillis = 20, easing = emphasizedDecel))
                                }
                            }
                        },
                        exitTransition = {
                            val fromRoute = initialState.destination.route
                            val toRoute = targetState.destination.route
                            val fromIdx = tabOrder[fromRoute]
                            val toIdx = tabOrder[toRoute]
                            when {
                                toRoute == WifiMotorRoutes.ROUTE_PASSWORD -> {
                                    slideOutHorizontally(
                                        animationSpec = tween(180, easing = FastOutLinearInEasing),
                                        targetOffsetX = { fullWidth -> -fullWidth / 10 }
                                    ) + fadeOut(animationSpec = tween(120, easing = FastOutLinearInEasing))
                                }
                                fromIdx != null && toIdx != null && fromIdx != toIdx -> {
                                    val dir = if (toIdx > fromIdx) -1 else 1
                                    slideOutHorizontally(
                                        animationSpec = tween(160, easing = FastOutLinearInEasing),
                                        targetOffsetX = { fullWidth -> dir * (fullWidth / 22) }
                                    ) + fadeOut(animationSpec = tween(115, easing = FastOutLinearInEasing))
                                }
                                else -> {
                                    fadeOut(animationSpec = tween(95, easing = FastOutLinearInEasing))
                                }
                            }
                        },
                        popEnterTransition = {
                            val fromRoute = initialState.destination.route
                            val toRoute = targetState.destination.route
                            val fromIdx = tabOrder[fromRoute]
                            val toIdx = tabOrder[toRoute]
                            when {
                                fromRoute == WifiMotorRoutes.ROUTE_PASSWORD -> {
                                    slideInHorizontally(
                                        animationSpec = tween(240, easing = emphasizedDecel),
                                        initialOffsetX = { fullWidth -> -fullWidth / 8 }
                                    ) + fadeIn(animationSpec = tween(190, delayMillis = 20, easing = emphasizedDecel))
                                }
                                fromIdx != null && toIdx != null && fromIdx != toIdx -> {
                                    val dir = if (toIdx > fromIdx) 1 else -1
                                    slideInHorizontally(
                                        animationSpec = tween(250, easing = emphasizedDecel),
                                        initialOffsetX = { fullWidth -> dir * (fullWidth / 14) }
                                    ) + fadeIn(animationSpec = tween(210, delayMillis = 20, easing = emphasizedDecel))
                                }
                                else -> {
                                    fadeIn(animationSpec = tween(180, delayMillis = 20, easing = emphasizedDecel))
                                }
                            }
                        },
                        popExitTransition = {
                            val fromRoute = initialState.destination.route
                            val toRoute = targetState.destination.route
                            val fromIdx = tabOrder[fromRoute]
                            val toIdx = tabOrder[toRoute]
                            when {
                                fromRoute == WifiMotorRoutes.ROUTE_PASSWORD -> {
                                    slideOutHorizontally(
                                        animationSpec = tween(190, easing = FastOutLinearInEasing),
                                        targetOffsetX = { fullWidth -> fullWidth / 5 }
                                    ) + fadeOut(animationSpec = tween(130, easing = FastOutLinearInEasing))
                                }
                                fromIdx != null && toIdx != null && fromIdx != toIdx -> {
                                    val dir = if (toIdx > fromIdx) -1 else 1
                                    slideOutHorizontally(
                                        animationSpec = tween(160, easing = FastOutLinearInEasing),
                                        targetOffsetX = { fullWidth -> dir * (fullWidth / 22) }
                                    ) + fadeOut(animationSpec = tween(115, easing = FastOutLinearInEasing))
                                }
                                else -> {
                                    fadeOut(animationSpec = tween(95, easing = FastOutLinearInEasing))
                                }
                            }
                        }
                    ) {
                        composable(WifiMotorRoutes.ROUTE_DASHBOARD) {
                            BackHandler(enabled = currentRoute == WifiMotorRoutes.ROUTE_DASHBOARD) {
                                handleTopLevelBack()
                            }
                            DashboardScreen(
                                uiState = uiState,
                                hasLocationPermission = hasLocationPermission,
                                onSelectMotor = viewModel::selectMotor,
                                onUpdateVehicleMode = viewModel::setVehicleMode,
                                onToggleIgnition = viewModel::toggleIgnition,
                                onStarterPressDown = viewModel::onStarterPressDown,
                                onStarterRelease = viewModel::onStarterRelease,
                                onExecuteAction = viewModel::executeAction,
                                onDismissAlarmAlert = viewModel::dismissAlarmAlert,
                                onDismissWalkAwayAlert = viewModel::dismissWalkAwayAlert,
                                onCaptureParkingSpot = onCaptureParkingSpotStable,
                                onUpdateParkingNote = viewModel::updateParkingSpotNote,
                                onUpdateParkingPhoto = viewModel::updateParkingSpotPhoto,
                                onClearParkingSpot = viewModel::clearParkingSpot,
                                onQuickReconnect = onQuickReconnectAuto,
                                onStartWarmUp = viewModel::startWarmUpTimer,
                                onExtendWarmUp = onExtendWarmUpOneMin,
                                onStopWarmUpAndKill = viewModel::stopWarmUpAndKillEngine,
                                onCancelWarmUpKeepRunning = viewModel::cancelWarmUpKeepRunning,
                                onToggleAutoStart = viewModel::toggleAutoStart,
                                onToggleSilence = viewModel::toggleSilenceMode,
                                onSetSilenceMode = viewModel::setSilenceMode,
                                onToggleVibrationSensor = viewModel::toggleVibrationSensor,
                                onPromptOffline = viewModel::promptConnectDevice,
                                onRefreshNetwork = viewModel::refreshLocalNetwork,
                                onOpenVehicleEditor = openVehicleEditorRoute,
                                onOpenMotorsScreen = openMotorsRoute,
                                onDismissLowBatteryAlert = viewModel::dismissLowBatteryAlert,
                                onToggleValetMode = viewModel::toggleValetMode,
                                onSetValetMode = viewModel::setValetMode,
                                onVerifyOwnerPin = viewModel::verifyOwnerPinAsync,
                                onVerifyOwnerPattern = viewModel::verifyOwnerPatternAsync,
                                onOpenPasswordScreen = openPasswordRoute,
                                onSuppressNextBackgroundLock = viewModel::suppressNextBackgroundLock,
                                onDismissAppUpdate = viewModel::dismissAppUpdate,
                                onOpenFirmwareUpdate = openFirmwareUpdate,
                                onDismissFirmwareUpdate = viewModel::dismissFirmwareUpdate,
                                onOpenNetworkScreen = openNetworkRoute,
                                onMarkOilChanged = viewModel::markSelectedVehicleOilChanged,
                                onMarkStnkPaid = viewModel::markSelectedVehicleStnkPaid
                            )
                        }
                        composable(WifiMotorRoutes.ROUTE_MOTORS) {
                            BackHandler(enabled = currentRoute == WifiMotorRoutes.ROUTE_MOTORS) {
                                handleTopLevelBack()
                            }
                            PilihMotorScreen(
                                uiState = uiState,
                                openEditorForActive = openVehicleEditor,
                                onEditorOpened = { openVehicleEditor = false },
                                onSelectMotor = viewModel::selectMotor,
                                onSaveMotor = viewModel::saveMotor,
                                onDeleteMotor = viewModel::deleteMotor,
                                onOpenCockpit = { navigateTopLevel(WifiMotorRoutes.ROUTE_DASHBOARD) },
                                onSuppressNextBackgroundLock = viewModel::suppressNextBackgroundLock,
                                onVerifyOwnerPin = viewModel::verifyOwnerPinAsync,
                                onVerifyOwnerPattern = viewModel::verifyOwnerPatternAsync,
                                onOpenPasswordScreen = openPasswordRoute
                            )
                        }
                        composable(WifiMotorRoutes.ROUTE_NETWORK) {
                            BackHandler(enabled = currentRoute == WifiMotorRoutes.ROUTE_NETWORK) {
                                handleTopLevelBack()
                            }
                            IpNetworkScreen(
                                uiState = uiState,
                                onSaveIpConfig = viewModel::saveActiveIpConfig,
                                onRefreshNetwork = viewModel::refreshLocalNetwork,
                                onQuickReconnect = onQuickReconnectAuto,
                                onStopScan = viewModel::stopSubnetScan,
                                onDetectSetupApModule = viewModel::detectSetupApModule,
                                onProvisionModuleHotspot = viewModel::provisionModuleHotspot,
                                onResetModuleWifiToSetupAp = viewModel::resetModuleWifiToSetupAp,
                                onClearHotspotProvisionMessage = viewModel::clearHotspotProvisionMessage,
                                onConsumeOpenWifiProvisioning = viewModel::consumeOpenWifiProvisioning,
                                onExecuteAction = viewModel::executeAction
                            )
                        }
                        composable(WifiMotorRoutes.ROUTE_SETTINGS) {
                            BackHandler(enabled = currentRoute == WifiMotorRoutes.ROUTE_SETTINGS) {
                                handleTopLevelBack()
                            }
                            SettingsHubScreen(
                                uiState = uiState,
                                onToggleRequirePin = viewModel::toggleRequireAppPin,
                                onToggleFingerprintUnlock = viewModel::toggleFingerprintUnlock,
                                onToggleFingerprintMotorControl = viewModel::toggleFingerprintMotorControl,
                                onSelectAutoLockDelay = viewModel::setAutoLockDelay,
                                onSelectVibrationLevel = viewModel::setVibrationSensitivityLevel,
                                onSelectAntiBegalKeySec = viewModel::setAntiBegalKeySec,
                                onSelectRfAllowNoPhone = viewModel::setRfAllowNoPhone,
                                onSendLendingCommand = viewModel::sendLendingCommand,
                                onSetBatteryOffsetMv = viewModel::setBatteryOffsetMv,
                                onSetEmergencyPin = viewModel::setEmergencyPin,
                                onDisableEmergencyPin = viewModel::disableEmergencyPin,
                                onClearSecurityEventLog = viewModel::clearSecurityEventLog,
                                onToggleHaptic = viewModel::toggleHaptic,
                                onToggleAutoNightSilence = viewModel::toggleAutoNightSilence,
                                onToggleVoiceCommand = viewModel::toggleVoiceCommandEnabled,
                                onToggleVoiceReplyTts = viewModel::toggleVoiceReplyTtsEnabled,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onSelectMotorTheme = viewModel::setMotorTheme,
                                onSelectCarTheme = viewModel::setCarTheme,
                                onOpenPasswordScreen = openPasswordRoute,
                                onOpenPatternScreen = openPatternRoute,
                                onRefreshRfPairingState = viewModel::refreshRfPairingState,
                                onStartRfLearnSlot = viewModel::startRfLearnSlot,
                                onCancelRfLearn = viewModel::cancelRfLearn,
                                onClearRfRemoteCodes = viewModel::clearRfRemoteCodes,
                                onSaveStarterCalibration = viewModel::saveStarterCalibration,
                                onClearStarterCalibrationStatus = viewModel::clearStarterCalibrationStatus,
                                onVerifyOwnerPin = viewModel::verifyOwnerPinAsync,
                                onVerifyOwnerPattern = viewModel::verifyOwnerPatternAsync,
                                onExecuteCarAction = viewModel::executeAction,
                                onToggleRemoteFisik = viewModel::toggleRemoteFisik,
                                onOpenScanNetwork = openNetworkRoute,
                                onExportGarageBackup = viewModel::exportGarageBackup,
                                onRestoreGarageBackup = viewModel::restoreGarageBackup,
                                onSuppressNextBackgroundLock = viewModel::suppressNextBackgroundLock
                            )
                        }
                        composable(WifiMotorRoutes.ROUTE_PASSWORD) {
                            PasswordScreen(
                                uiState = uiState,
                                initialTab = passwordInitialTab,
                                onBack = popBack,
                                onSaveAppPin = viewModel::saveAppPinWithConfirm,
                                onSaveAppPattern = viewModel::saveAppPattern,
                                onVerifyOwnerPin = viewModel::verifyOwnerPinAsync,
                                onVerifyOwnerPattern = viewModel::verifyOwnerPatternAsync
                            )
                        }
                        composable(WifiMotorRoutes.ROUTE_GUIDE_ABOUT) {
                            BackHandler(enabled = currentRoute == WifiMotorRoutes.ROUTE_GUIDE_ABOUT) {
                                handleTopLevelBack()
                            }
                            GuideAndAboutScreen(
                                uiState = uiState,
                                onOpenWifiProvisioning = {
                                    viewModel.requestOpenWifiProvisioning()
                                    openNetworkRoute()
                                },
                                onOpenFirmwareUpdate = openFirmwareUpdate,
                                onSuppressNextBackgroundLock = viewModel::suppressNextBackgroundLock
                            )
                        }
                    }
                }
            }
        }

        val topToastOffset = 8.dp
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                )
                .padding(top = topToastOffset, start = 14.dp, end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CommandFeedbackToastOverlay(
                feedback = uiState.commandFeedback,
                onDismiss = viewModel::dismissCommandFeedback,
                onScanIp = onScanFromToast
            )
            ConnectionStatusToastOverlay(
                toast = if (uiState.commandFeedback == null && uiState.connectionToast?.isConnected == false) {
                    uiState.connectionToast
                } else {
                    null
                },
                onDismiss = viewModel::dismissConnectionToast,
                onReconnect = onReconnectFromConnectionToast
            )
        }
    }

    if (uiState.hasLoadedSettings && !uiState.settings.firstRunSetupCompleted) {
        FirstRunSecuritySetupDialog(
            onSaveSetup = viewModel::completeFirstRunSecuritySetup,
            onSkip = viewModel::skipFirstRunSecuritySetup,
            onOpenWifiProvisioning = {
                viewModel.requestOpenWifiProvisioning()
                openNetworkRoute()
            }
        )
    }

    var showBatteryExemption by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isModuleConnected, uiState.settings.firstRunSetupCompleted) {
        // Ditanyakan sekali, setelah kendaraan benar-benar pernah tersambung
        if (uiState.isModuleConnected && uiState.settings.firstRunSetupCompleted &&
            id.sarama.autora.ui.screens.BatteryExemption.shouldAsk(context)
        ) {
            showBatteryExemption = true
        }
    }
    if (showBatteryExemption) {
        id.sarama.autora.ui.screens.BatteryExemptionDialog(
            onAllow = {
                showBatteryExemption = false
                id.sarama.autora.ui.screens.BatteryExemption.markAsked(context)
                viewModel.suppressNextBackgroundLock()
                id.sarama.autora.ui.screens.BatteryExemption.request(context)
            },
            onDismiss = {
                showBatteryExemption = false
                id.sarama.autora.ui.screens.BatteryExemption.markAsked(context)
            }
        )
    }

    if (showOtaDialog) {
        id.sarama.autora.ui.screens.OtaFirmwareDialog(
            isModuleConnected = uiState.isModuleConnected,
            ignitionOn = uiState.ignitionOn,
            lockModeAman = uiState.lockModeAman,
            otaState = uiState.otaState,
            connectedVariant = uiState.resolvedConnectedOtaVariant,
            currentFirmwareVersion = uiState.espHandshakeConfig?.firmwareVersion,
            batteryVolts = uiState.moduleBatteryVolts,
            onStartOtaUpdate = viewModel::startOtaFirmwareUpdate,
            onSuppressNextBackgroundLock = viewModel::suppressNextBackgroundLock,
            onDismiss = {
                if (!uiState.otaState.isUploading) {
                    viewModel.resetOtaState()
                    showOtaDialog = false
                }
            }
        )
    }
}
