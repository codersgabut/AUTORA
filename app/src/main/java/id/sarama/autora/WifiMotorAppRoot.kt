package id.sarama.autora

import id.sarama.autora.R
import id.sarama.autora.network.BiometricAuthHelper
import id.sarama.autora.ui.theme.CarCockpitTheme
import id.sarama.autora.ui.theme.MotorCockpitTheme

import android.Manifest
import android.app.Activity
import android.app.StatusBarManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon as AndroidIcon
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.runtime.rememberCoroutineScope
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
import id.sarama.autora.data.LocalPhotoHelper
import id.sarama.autora.network.ParkingLocationHelper
import id.sarama.autora.ui.components.ConnectionStatusToastOverlay
import id.sarama.autora.service.FloatingControlService
import id.sarama.autora.service.MotorDiscoveryService
import id.sarama.autora.service.MotorQuickTileService
import id.sarama.autora.ui.components.CockpitAdaptiveBackground
import id.sarama.autora.ui.components.FirstRunSecuritySetupDialog
import id.sarama.autora.ui.navigation.WifiMotorRoutes
import id.sarama.autora.ui.navigation.topLevelDestinations
import id.sarama.autora.ui.screens.DashboardScreen
import id.sarama.autora.ui.screens.GuideAndAboutScreen
import id.sarama.autora.ui.screens.IpNetworkScreen
import id.sarama.autora.ui.screens.PasswordScreen
import id.sarama.autora.ui.screens.PilihMotorScreen
import id.sarama.autora.ui.screens.SerialScreen
import id.sarama.autora.ui.screens.SettingsHubScreen
import id.sarama.autora.viewmodel.WifiMotorViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
internal fun WifiMotorAppRoot(
    viewModel: WifiMotorViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val context = LocalContext.current
    val uiScope = rememberCoroutineScope()
    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    var showDashboardOtaDialog by remember { mutableStateOf(false) }
    var showDashboardOtaAuthGate by remember { mutableStateOf(false) }
    var hasLocationPermission by remember {
        mutableStateOf(ParkingLocationHelper.hasLocationPermission(context))
    }
    var isTtsSpeaking by remember { mutableStateOf(false) }
    var pendingParkingCapture by remember { mutableStateOf(false) }
    var passwordInitialTab by remember { mutableStateOf(AppLockMethod.PIN) }
    var suppressNextBackgroundLock by remember { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val backgroundPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            uiScope.launch {
                val savedPath = LocalPhotoHelper.saveBackgroundPhotoToInternal(
                    context = context,
                    uri = uri,
                    previousPath = uiState.settings.customBackgroundPath
                )
                if (!savedPath.isNullOrBlank()) {
                    viewModel.updateCustomBackgroundPath(savedPath)
                }
            }
        }
    }

    // Smart instant reconnect + auto-scan on Hotspot subnet change on launch (skip if already connected)
    LaunchedEffect(Unit) {
        (context.applicationContext as WifiMotorApp).repository.updateFloatingRunning(
            FloatingControlService.isRunning
        )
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

    // Pause auto-reconnect in background (battery-friendly) and resume immediately on foreground
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    suppressNextBackgroundLock = false
                    hasLocationPermission = ParkingLocationHelper.hasLocationPermission(context)
                    FloatingControlService.stopIfUserReturnedToFullApp(context)
                    viewModel.onAppForegrounded()
                    viewModel.resumeConnectionOnForeground()
                    viewModel.refreshAppUpdateSilently()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.ensureStarterReleasedSafety()
                }
                Lifecycle.Event.ON_STOP -> {
                    viewModel.onAppBackgrounded(
                        keepWebSocketAlive = FloatingControlService.isRunning,
                        shouldLockApp = !suppressNextBackgroundLock
                    )
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!FloatingControlService.isRunning) {
                viewModel.stopAutoReconnectLoop()
            }
        }
    }

    // Keep Screen On while mounted on handlebar (setting enabled or Glove Mode active)
    val keepScreenOnActive = uiState.settings.keepScreenOn || uiState.gloveModeActive
    DisposableEffect(context, keepScreenOnActive) {
        val window = (context as? Activity)?.window
        if (keepScreenOnActive) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // TextToSpeech (Indonesian, initialized lazily on first voice announcement to save startup RAM/IPC)
    val ttsHolder = remember {
        object {
            var engine: TextToSpeech? = null
            var isReady: Boolean = false
            var pendingSpeech: String? = null
        }
    }
    DisposableEffect(context) {
        onDispose {
            synchronized(ttsHolder) {
                ttsHolder.engine?.stop()
                ttsHolder.engine?.shutdown()
                ttsHolder.engine = null
                ttsHolder.isReady = false
                ttsHolder.pendingSpeech = null
            }
        }
    }

    fun speakIndonesian(text: String) {
        if (text.isBlank()) return
        isTtsSpeaking = true
        synchronized(ttsHolder) {
            val existing = ttsHolder.engine
            if (existing != null) {
                if (ttsHolder.isReady) {
                    existing.speak(text, TextToSpeech.QUEUE_FLUSH, null, "wifi_motor_tts")
                } else {
                    ttsHolder.pendingSpeech = text
                }
                return
            }
            ttsHolder.pendingSpeech = text
            var created: TextToSpeech? = null
            var initStatus: Int? = null
            val utteranceListener = object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    mainHandler.post { isTtsSpeaking = true }
                }

                override fun onDone(utteranceId: String?) {
                    mainHandler.postDelayed({ isTtsSpeaking = false }, 260L)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post { isTtsSpeaking = false }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    mainHandler.post { isTtsSpeaking = false }
                }
            }
            fun configureAndSpeak(engine: TextToSpeech) {
                engine.language = Locale.forLanguageTag("id-ID")
                engine.setPitch(1.0f)
                engine.setSpeechRate(1.0f)
                engine.setOnUtteranceProgressListener(utteranceListener)
                ttsHolder.isReady = true
                val queued = ttsHolder.pendingSpeech
                ttsHolder.pendingSpeech = null
                if (!queued.isNullOrBlank()) {
                    engine.speak(queued, TextToSpeech.QUEUE_FLUSH, null, "wifi_motor_tts")
                } else {
                    mainHandler.post { isTtsSpeaking = false }
                }
            }
            val tts = TextToSpeech(context.applicationContext) { status ->
                synchronized(ttsHolder) {
                    initStatus = status
                    val target = created
                    if (target == null) {
                        // Synchronous callback before constructor returned; handled immediately below.
                        return@synchronized
                    }
                    if (status == TextToSpeech.SUCCESS && ttsHolder.engine === target) {
                        configureAndSpeak(target)
                    } else {
                        if (ttsHolder.engine === target) {
                            ttsHolder.engine = null
                        }
                        ttsHolder.isReady = false
                        ttsHolder.pendingSpeech = null
                        runCatching { target.stop() }
                        runCatching { target.shutdown() }
                        mainHandler.post { isTtsSpeaking = false }
                    }
                }
            }
            created = tts
            when (initStatus) {
                TextToSpeech.SUCCESS -> {
                    ttsHolder.engine = tts
                    configureAndSpeak(tts)
                }
                null -> {
                    ttsHolder.engine = tts
                }
                else -> {
                    ttsHolder.engine = null
                    ttsHolder.isReady = false
                    ttsHolder.pendingSpeech = null
                    runCatching { tts.stop() }
                    runCatching { tts.shutdown() }
                    mainHandler.post { isTtsSpeaking = false }
                }
            }
        }
    }

    LaunchedEffect(isTtsSpeaking) {
        if (isTtsSpeaking) {
            delay(16000L)
            isTtsSpeaking = false
        }
    }

    val startFloatingServiceNow = {
        FloatingControlService.start(context)
        // Close/minimize the main app window so it is replaced cleanly by the floating icon
        (context as? Activity)?.moveTaskToBack(true)
    }

    val floatingNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (Settings.canDrawOverlays(context)) {
                startFloatingServiceNow()
            } else {
                showOverlayPermissionDialog = true
            }
        }
    }

    val alarmNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleAlarmNotification(true)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (result[Manifest.permission.ACCESS_COARSE_LOCATION] == true) ||
            ParkingLocationHelper.hasLocationPermission(context)
        hasLocationPermission = granted
        if (granted && pendingParkingCapture) {
            viewModel.captureParkingSpotNow()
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

    val walkAwayNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Enable Walk-Away Alert regardless; if denied, in-app banner & vibration still work
        viewModel.toggleWalkAwayAlert(true)
    }

    fun handleToggleWalkAwayAlert(enabled: Boolean) {
        if (!enabled) {
            viewModel.toggleWalkAwayAlert(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasNotif = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasNotif) {
                walkAwayNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.toggleWalkAwayAlert(true)
    }

    fun handleToggleAlarmNotification(enabled: Boolean) {
        if (!enabled) {
            viewModel.toggleAlarmNotification(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasNotif = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasNotif) {
                alarmNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.toggleAlarmNotification(true)
    }

    val overlaySettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(context)) {
            startFloatingServiceNow()
        }
    }

    var lastFloatingToggleAtMs by remember { mutableStateOf(0L) }
    fun handleToggleFloatingControl() {
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastFloatingToggleAtMs < 600L) return
        lastFloatingToggleAtMs = nowMs
        val actuallyRunning = FloatingControlService.isRunning
        if (actuallyRunning) {
            FloatingControlService.stop(context)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasNotif = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasNotif) {
                floatingNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }

        if (!Settings.canDrawOverlays(context)) {
            showOverlayPermissionDialog = true
            return
        }

        startFloatingServiceNow()
    }

    fun handleOpenGoogleMapsWithFloating() {
        viewModel.suppressNextBackgroundLock()
        val hasNotif = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        if (Settings.canDrawOverlays(context) && hasNotif) {
            if (!FloatingControlService.isRunning) {
                FloatingControlService.start(context)
            }
        } else {
            android.widget.Toast.makeText(
                context,
                "Tips: Aktifkan izin Tombol Mengambang agar kendali Autora tampil di atas Google Maps.",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }

        val pm = context.packageManager
        val mapsIntent = pm.getLaunchIntentForPackage("com.google.android.apps.maps")?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { context.startActivity(mapsIntent) }.isSuccess
        if (!launched) {
            val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }.onFailure {
                android.widget.Toast.makeText(
                    context,
                    "Aplikasi Google Maps tidak ditemukan di perangkat ini.",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val backgroundDiscoveryNotifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.toggleBackgroundDiscovery(true)
        if (uiState.settings.hasValidSerial) {
            MotorDiscoveryService.start(context)
        }
    }

    fun handleToggleBackgroundDiscovery(enabled: Boolean) {
        if (!enabled) {
            viewModel.toggleBackgroundDiscovery(false)
            MotorDiscoveryService.stop(context)
            return
        }
        if (!uiState.settings.hasValidSerial) {
            viewModel.toggleBackgroundDiscovery(true)
            viewModel.emitCommandFeedback(
                message = "Pencarian latar belakang akan aktif otomatis setelah Kode Perangkat diisi."
            )
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasNotif = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasNotif) {
                backgroundDiscoveryNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.toggleBackgroundDiscovery(true)
        MotorDiscoveryService.start(context)
    }

    fun handleRequestAddQuickTile() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val statusBarManager = context.getSystemService(StatusBarManager::class.java)
            statusBarManager?.requestAddTileService(
                ComponentName(context, MotorQuickTileService::class.java),
                context.getString(R.string.app_name),
                AndroidIcon.createWithResource(context, id.sarama.autora.core.designsystem.R.drawable.ic_motor_notif),
                ContextCompat.getMainExecutor(context)
            ) { _ -> }
        }
    }

    LaunchedEffect(uiState.pendingTtsAnnouncement) {
        val announcement = uiState.pendingTtsAnnouncement ?: return@LaunchedEffect
        speakIndonesian(announcement)
        viewModel.consumeTtsAnnouncement()
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: WifiMotorRoutes.ROUTE_DASHBOARD
    val hideNavForGlove = currentRoute == WifiMotorRoutes.ROUTE_DASHBOARD && uiState.gloveModeActive
    val showTopLevelNav = !hideNavForGlove && topLevelDestinations.any { it.route == currentRoute }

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

    // Sync background mDNS & ARP discovery service with persisted preference while Activity is foreground
    LaunchedEffect(
        lifecycleOwner,
        uiState.hasLoadedSettings,
        uiState.settings.backgroundDiscoveryEnabled,
        uiState.settings.hasValidSerial
    ) {
        if (!uiState.hasLoadedSettings) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (uiState.settings.backgroundDiscoveryEnabled && uiState.settings.hasValidSerial) {
                if (!MotorDiscoveryService.isRunning) {
                    MotorDiscoveryService.start(context)
                }
            } else if (MotorDiscoveryService.isRunning) {
                MotorDiscoveryService.stop(context)
            }
        }
    }

    // Continuous foreground Hotspot auto-reconnect & auto-IP watcher while offline
    // Only runs when Phone Hotspot (or Setup AP 192.168.4.x) is active — never scans home/office WiFi routers.
    LaunchedEffect(
        lifecycleOwner,
        uiState.hasLoadedSettings,
        uiState.isModuleConnected,
        uiState.settings.autoReconnectEnabled,
        uiState.settings.autoIpMode,
        uiState.localNetwork.hasLocalLan
    ) {
        if (uiState.hasLoadedSettings &&
            !uiState.isModuleConnected &&
            uiState.localNetwork.hasLocalLan &&
            (uiState.settings.autoReconnectEnabled || uiState.settings.autoIpMode)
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
    val openSerialRoute = remember(navController) {
        {
            if (navController.currentBackStackEntry?.destination?.route != WifiMotorRoutes.ROUTE_SERIAL) {
                navController.navigate(WifiMotorRoutes.ROUTE_SERIAL) {
                    launchSingleTop = true
                }
            }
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
    val onQuickReconnectDirect = remember(viewModel) { { viewModel.quickReconnect(autoFallbackScan = false) } }
    val onExtendWarmUpOneMin = remember(viewModel) { { viewModel.extendWarmUpTimer(1) } }
    val onExitGloveMode = remember(viewModel) { { viewModel.setGloveMode(false) } }
    val onAutoScanDefault = remember(viewModel) { { viewModel.autoScanAndSaveModuleIp() } }
    val onTriggerBgScanNow = remember(context) { { MotorDiscoveryService.triggerScanNow(context) } }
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
    val currentToggleFloating by rememberUpdatedState(::handleToggleFloatingControl)
    val onToggleFloatingStable = remember { { currentToggleFloating() } }
    val currentToggleAlarmNotif by rememberUpdatedState(::handleToggleAlarmNotification)
    val onToggleAlarmNotifStable = remember { { enabled: Boolean -> currentToggleAlarmNotif(enabled) } }
    val currentToggleWalkAway by rememberUpdatedState(::handleToggleWalkAwayAlert)
    val onToggleWalkAwayStable = remember { { enabled: Boolean -> currentToggleWalkAway(enabled) } }
    val currentToggleBgDiscovery by rememberUpdatedState(::handleToggleBackgroundDiscovery)
    val onToggleBgDiscoveryStable = remember { { enabled: Boolean -> currentToggleBgDiscovery(enabled) } }
    val currentRequestAddQuickTile by rememberUpdatedState(::handleRequestAddQuickTile)
    val onRequestAddQuickTileStable = remember { { currentRequestAddQuickTile() } }
    val onStartScanStable = remember(viewModel) {
        { prefix: String, port: Int ->
            viewModel.startSubnetScan(customPrefix = prefix, port = port)
        }
    }
    val onAutoScanAndSaveStable = remember(viewModel) {
        { prefix: String, port: Int ->
            viewModel.autoScanAndSaveModuleIp(customPrefix = prefix, port = port)
        }
    }
    val onPickCustomBackgroundStable = remember(backgroundPickerLauncher) {
        {
            suppressNextBackgroundLock = true
            backgroundPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    val systemInDark = isSystemInDarkTheme()
    val effectiveDarkTheme = uiState.settings.resolvedDarkTheme(systemInDark)
    val navMenuPosition = uiState.settings.navMenuPosition
    val menuLayoutStyle = uiState.settings.menuLayoutStyle
    val showAutoReconnectBar = false

    androidx.compose.runtime.CompositionLocalProvider(
        id.sarama.autora.ui.components.LocalHasCustomBackground provides uiState.settings.customBackgroundPath.isNotBlank()
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        CockpitAdaptiveBackground(
            darkTheme = effectiveDarkTheme,
            customBackgroundPath = uiState.settings.customBackgroundPath,
            backgroundDimLevel = uiState.settings.backgroundDimLevel
        )

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        )
                ) {
                    AutoReconnectTopStatusBar(
                        visible = showAutoReconnectBar,
                        attempt = maxOf(uiState.autoReconnectAttempt, uiState.wsReconnectAttempt),
                        isCarMode = uiState.isCarMode,
                        onRetryNow = onQuickReconnectDirect
                    )
                    if (showTopLevelNav && navMenuPosition == id.sarama.autora.data.NavMenuPosition.TOP) {
                        CockpitTopNavBar(
                            currentRoute = currentRoute,
                            isModuleConnected = uiState.isModuleConnected,
                            isAutoReconnecting = uiState.isAutoReconnecting,
                            isSerialConfigured = uiState.settings.isSerialConfigured,
                            menuLayoutStyle = menuLayoutStyle,
                            isCarMode = uiState.isCarMode,
                            onNavigate = navigateTopLevel
                        )
                    }
                }
            },
            bottomBar = {
                if (showTopLevelNav && navMenuPosition == id.sarama.autora.data.NavMenuPosition.BOTTOM) {
                    CockpitFloatingNavBar(
                        currentRoute = currentRoute,
                        isModuleConnected = uiState.isModuleConnected,
                        isAutoReconnecting = uiState.isAutoReconnecting,
                        isSerialConfigured = uiState.settings.isSerialConfigured,
                        menuLayoutStyle = menuLayoutStyle,
                        isCarMode = uiState.isCarMode,
                        hasCustomBg = uiState.settings.customBackgroundPath.isNotBlank(),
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
                if (showTopLevelNav && navMenuPosition == id.sarama.autora.data.NavMenuPosition.SIDE_RAIL) {
                    CockpitSideNavRail(
                        currentRoute = currentRoute,
                        isModuleConnected = uiState.isModuleConnected,
                        isAutoReconnecting = uiState.isAutoReconnecting,
                        isSerialConfigured = uiState.settings.isSerialConfigured,
                        menuLayoutStyle = menuLayoutStyle,
                        isCarMode = uiState.isCarMode,
                        onNavigate = navigateTopLevel
                    )
                }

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
                    NavHost(
                        navController = navController,
                        startDestination = WifiMotorRoutes.ROUTE_DASHBOARD,
                        enterTransition = {
                            val fromRoute = initialState.destination.route
                            val toRoute = targetState.destination.route
                            val fromIdx = tabOrder[fromRoute]
                            val toIdx = tabOrder[toRoute]
                            when {
                                toRoute == WifiMotorRoutes.ROUTE_SERIAL || toRoute == WifiMotorRoutes.ROUTE_PASSWORD -> {
                                    slideInHorizontally(
                                        animationSpec = tween(230, easing = FastOutSlowInEasing),
                                        initialOffsetX = { fullWidth -> fullWidth / 5 }
                                    ) + fadeIn(animationSpec = tween(190, easing = FastOutSlowInEasing))
                                }
                                fromIdx != null && toIdx != null && fromIdx != toIdx -> {
                                    val dir = if (toIdx > fromIdx) 1 else -1
                                    slideInHorizontally(
                                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                                        initialOffsetX = { fullWidth -> dir * (fullWidth / 16) }
                                    ) + fadeIn(animationSpec = tween(190, delayMillis = 25, easing = FastOutSlowInEasing))
                                }
                                else -> {
                                    fadeIn(animationSpec = tween(160, delayMillis = 25, easing = FastOutSlowInEasing))
                                }
                            }
                        },
                        exitTransition = {
                            val fromRoute = initialState.destination.route
                            val toRoute = targetState.destination.route
                            val fromIdx = tabOrder[fromRoute]
                            val toIdx = tabOrder[toRoute]
                            when {
                                toRoute == WifiMotorRoutes.ROUTE_SERIAL || toRoute == WifiMotorRoutes.ROUTE_PASSWORD -> {
                                    slideOutHorizontally(
                                        animationSpec = tween(180, easing = FastOutLinearInEasing),
                                        targetOffsetX = { fullWidth -> -fullWidth / 10 }
                                    ) + fadeOut(animationSpec = tween(120, easing = FastOutLinearInEasing))
                                }
                                fromIdx != null && toIdx != null && fromIdx != toIdx -> {
                                    val dir = if (toIdx > fromIdx) -1 else 1
                                    slideOutHorizontally(
                                        animationSpec = tween(150, easing = FastOutLinearInEasing),
                                        targetOffsetX = { fullWidth -> dir * (fullWidth / 24) }
                                    ) + fadeOut(animationSpec = tween(110, easing = FastOutLinearInEasing))
                                }
                                else -> {
                                    fadeOut(animationSpec = tween(90, easing = FastOutLinearInEasing))
                                }
                            }
                        },
                        popEnterTransition = {
                            val fromRoute = initialState.destination.route
                            val toRoute = targetState.destination.route
                            val fromIdx = tabOrder[fromRoute]
                            val toIdx = tabOrder[toRoute]
                            when {
                                fromRoute == WifiMotorRoutes.ROUTE_SERIAL || fromRoute == WifiMotorRoutes.ROUTE_PASSWORD -> {
                                    slideInHorizontally(
                                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                                        initialOffsetX = { fullWidth -> -fullWidth / 8 }
                                    ) + fadeIn(animationSpec = tween(180, delayMillis = 25, easing = FastOutSlowInEasing))
                                }
                                fromIdx != null && toIdx != null && fromIdx != toIdx -> {
                                    val dir = if (toIdx > fromIdx) 1 else -1
                                    slideInHorizontally(
                                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                                        initialOffsetX = { fullWidth -> dir * (fullWidth / 16) }
                                    ) + fadeIn(animationSpec = tween(190, delayMillis = 25, easing = FastOutSlowInEasing))
                                }
                                else -> {
                                    fadeIn(animationSpec = tween(160, delayMillis = 25, easing = FastOutSlowInEasing))
                                }
                            }
                        },
                        popExitTransition = {
                            val fromRoute = initialState.destination.route
                            val toRoute = targetState.destination.route
                            val fromIdx = tabOrder[fromRoute]
                            val toIdx = tabOrder[toRoute]
                            when {
                                fromRoute == WifiMotorRoutes.ROUTE_SERIAL || fromRoute == WifiMotorRoutes.ROUTE_PASSWORD -> {
                                    slideOutHorizontally(
                                        animationSpec = tween(190, easing = FastOutLinearInEasing),
                                        targetOffsetX = { fullWidth -> fullWidth / 5 }
                                    ) + fadeOut(animationSpec = tween(130, easing = FastOutLinearInEasing))
                                }
                                fromIdx != null && toIdx != null && fromIdx != toIdx -> {
                                    val dir = if (toIdx > fromIdx) -1 else 1
                                    slideOutHorizontally(
                                        animationSpec = tween(150, easing = FastOutLinearInEasing),
                                        targetOffsetX = { fullWidth -> dir * (fullWidth / 24) }
                                    ) + fadeOut(animationSpec = tween(110, easing = FastOutLinearInEasing))
                                }
                                else -> {
                                    fadeOut(animationSpec = tween(90, easing = FastOutLinearInEasing))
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
                                onCycleThemeStyle = {
                                    if (uiState.isCarMode) {
                                        val allCar = CarCockpitTheme.entries
                                        val nextIndex = (allCar.indexOf(uiState.settings.carTheme) + 1) % allCar.size
                                        viewModel.setCarTheme(allCar[nextIndex])
                                    } else {
                                        val allMotor = MotorCockpitTheme.entries
                                        val nextIndex = (allMotor.indexOf(uiState.settings.motorTheme) + 1) % allMotor.size
                                        viewModel.setMotorTheme(allMotor[nextIndex])
                                    }
                                },
                                onToggleIgnition = viewModel::toggleIgnition,
                                onStarterPressDown = viewModel::onStarterPressDown,
                                onStarterRelease = viewModel::onStarterRelease,
                                onExecuteAction = viewModel::executeAction,
                                onDismissAlarmAlert = viewModel::dismissAlarmAlert,
                                onDismissWalkAwayAlert = viewModel::dismissWalkAwayAlert,
                                onCaptureParkingSpot = onCaptureParkingSpotStable,
                                onUpdateParkingNote = viewModel::updateParkingSpotNote,
                                onClearParkingSpot = viewModel::clearParkingSpot,
                                onQuickReconnect = onQuickReconnectAuto,
                                onStartWarmUp = viewModel::startWarmUpTimer,
                                onExtendWarmUp = onExtendWarmUpOneMin,
                                onStopWarmUpAndKill = viewModel::stopWarmUpAndKillEngine,
                                onCancelWarmUpKeepRunning = viewModel::cancelWarmUpKeepRunning,
                                onToggleAutoStart = viewModel::toggleAutoStart,
                                onToggleSilence = viewModel::toggleSilenceMode,
                                onToggleRemoteFisik = viewModel::toggleRemoteFisik,
                                onToggleVibrationSensor = viewModel::toggleVibrationSensor,
                                onPromptOffline = viewModel::promptConnectDevice,
                                onRefreshNetwork = viewModel::refreshLocalNetwork,
                                onToggleFloating = onToggleFloatingStable,
                                onOpenMapsWithFloating = ::handleOpenGoogleMapsWithFloating,
                                onToggleGloveMode = viewModel::toggleGloveMode,
                                onExitGloveMode = onExitGloveMode,
                                onOpenNetworkScreen = openNetworkRoute,
                                onOpenMotorsScreen = openMotorsRoute,
                                onOpenSerialScreen = openSerialRoute,
                                onToggleDynamicSwitch = viewModel::toggleDynamicSwitch,
                                onPreviewDynamicSlider = viewModel::previewDynamicSlider,
                                onCommitDynamicSlider = viewModel::commitDynamicSlider,
                                onAutoScanAndSave = onAutoScanDefault,
                                onDismissLowBatteryAlert = viewModel::dismissLowBatteryAlert,
                                onToggleValetMode = viewModel::toggleValetMode,
                                onSuppressNextBackgroundLock = viewModel::suppressNextBackgroundLock,
                                onDismissAppUpdateBanner = viewModel::dismissAppUpdateBanner,
                                onOpenFirmwareUpdate = {
                                    val hasPinOrPattern = uiState.settings.hasAppPin || uiState.settings.hasAppPattern
                                    val canUseBio = BiometricAuthHelper.isBiometricOrDeviceCredentialAvailable(context)
                                    val allowFp = uiState.settings.fingerprintUnlockEnabled && canUseBio
                                    when {
                                        hasPinOrPattern && allowFp -> {
                                            BiometricAuthHelper.authenticate(
                                                context = context,
                                                title = "Verifikasi Pemilik",
                                                subtitle = "Konfirmasi pemilik sebelum memperbarui sistem perangkat kendaraan",
                                                negativeButtonText = "Pakai Kunci Aplikasi",
                                                onNegativeButton = { showDashboardOtaAuthGate = true },
                                                onSuccess = {
                                                    viewModel.resetOtaState()
                                                    showDashboardOtaDialog = true
                                                },
                                                onError = { showDashboardOtaAuthGate = true }
                                            )
                                        }
                                        hasPinOrPattern -> showDashboardOtaAuthGate = true
                                        uiState.settings.hasAnyAppLockCredential && canUseBio -> {
                                            BiometricAuthHelper.authenticateWithDeviceCredential(
                                                context = context,
                                                title = "Verifikasi Pemilik",
                                                subtitle = "Konfirmasi kunci layar HP sebelum memperbarui perangkat",
                                                onSuccess = {
                                                    viewModel.resetOtaState()
                                                    showDashboardOtaDialog = true
                                                },
                                                onError = { msg ->
                                                    if (msg.isNotBlank()) {
                                                        viewModel.emitCommandFeedback(message = msg, isError = true)
                                                    }
                                                }
                                            )
                                        }
                                        uiState.settings.hasAnyAppLockCredential -> {
                                            showDashboardOtaAuthGate = true
                                        }
                                        else -> {
                                            viewModel.resetOtaState()
                                            showDashboardOtaDialog = true
                                        }
                                    }
                                },
                                onDismissFirmwareUpdateBanner = viewModel::dismissFirmwareUpdateBanner
                            )
                        }
                        composable(WifiMotorRoutes.ROUTE_MOTORS) {
                            BackHandler(enabled = currentRoute == WifiMotorRoutes.ROUTE_MOTORS) {
                                handleTopLevelBack()
                            }
                            PilihMotorScreen(
                                uiState = uiState,
                                onSelectMotor = viewModel::selectMotor,
                                onSaveMotor = viewModel::saveMotor,
                                onDeleteMotor = viewModel::deleteMotor,
                                onSuppressNextBackgroundLock = viewModel::suppressNextBackgroundLock,
                                onVerifyOwnerPin = viewModel::verifyOwnerPinAsync,
                                onVerifyOwnerPattern = viewModel::verifyOwnerPatternAsync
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
                                onStartScan = onStartScanStable,
                                onStopScan = viewModel::stopSubnetScan,
                                onAutoScanAndSave = onAutoScanAndSaveStable,
                                onDetectSetupApModule = viewModel::detectSetupApModule,
                                onProvisionModuleHotspot = viewModel::provisionModuleHotspot,
                                onResetModuleWifiToSetupAp = viewModel::resetModuleWifiToSetupAp,
                                onClearHotspotProvisionMessage = viewModel::clearHotspotProvisionMessage,
                                onConsumeOpenWifiProvisioning = viewModel::consumeOpenWifiProvisioning,
                                onToggleAutoReconnect = viewModel::toggleAutoReconnect,
                                onToggleBackgroundDiscovery = onToggleBgDiscoveryStable,
                                onTriggerBackgroundScanNow = onTriggerBgScanNow,
                                onExecuteAction = viewModel::executeAction
                            )
                        }
                        composable(WifiMotorRoutes.ROUTE_SETTINGS) {
                            BackHandler(enabled = currentRoute == WifiMotorRoutes.ROUTE_SETTINGS) {
                                handleTopLevelBack()
                            }
                            SettingsHubScreen(
                                uiState = uiState,
                                onToggleAutoReconnect = viewModel::toggleAutoReconnect,
                                onRequestAddQuickTile = onRequestAddQuickTileStable,
                                onToggleRequirePin = viewModel::toggleRequireAppPin,
                                onToggleBiometricUnlock = viewModel::toggleBiometricUnlock,
                                onToggleFingerprintUnlock = viewModel::toggleFingerprintUnlock,
                                onToggleFingerprintMotorControl = viewModel::toggleFingerprintMotorControl,
                                onSelectAutoLockDelay = viewModel::setAutoLockDelay,
                                onSelectPreferredLockMethod = viewModel::setPreferredLockMethod,
                                onLockAppNow = viewModel::lockAppIfProtected,
                                onToggleSafeHoldButtons = viewModel::toggleSafeHoldButtons,
                                onToggleAlarmNotification = onToggleAlarmNotifStable,
                                onToggleWalkAwayAlert = onToggleWalkAwayStable,
                                onToggleVibrationSensor = viewModel::setVibrationSensorEnabled,
                                onSelectVibrationLevel = viewModel::setVibrationSensitivityLevel,
                                onSelectAntiBegalKeySec = viewModel::setAntiBegalKeySec,
                                onSelectRfAllowNoPhone = viewModel::setRfAllowNoPhone,
                                onSendLendingCommand = viewModel::sendLendingCommand,
                                onSetBatteryOffsetMv = viewModel::setBatteryOffsetMv,
                                onSetEmergencyPin = viewModel::setEmergencyPin,
                                onDisableEmergencyPin = viewModel::disableEmergencyPin,
                                onClearSecurityEventLog = viewModel::clearSecurityEventLog,
                                onToggleHaptic = viewModel::toggleHaptic,
                                onToggleDarkTheme = viewModel::toggleDarkTheme,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onSelectNavMenuPosition = viewModel::setNavMenuPosition,
                                onSelectMenuLayoutStyle = viewModel::setMenuLayoutStyle,
                                onOpenGuideScreen = { navigateTopLevel(WifiMotorRoutes.ROUTE_GUIDE_ABOUT) },
                                onSelectAccentTheme = viewModel::setAccentTheme,
                                onToggleKeepScreenOn = viewModel::toggleKeepScreenOn,
                                onPickCustomBackground = onPickCustomBackgroundStable,
                                onResetCustomBackground = viewModel::resetCustomBackground,
                                onBackgroundDimChange = viewModel::updateBackgroundDimLevel,
                                onOpenPasswordScreen = openPasswordRoute,
                                onOpenPatternScreen = openPatternRoute,
                                onOpenSerialScreen = openSerialRoute,
                                onStartOtaUpdate = viewModel::startOtaFirmwareUpdate,
                                onResetOtaState = viewModel::resetOtaState,
                                onRefreshRfPairingState = viewModel::refreshRfPairingState,
                                onStartRfLearnSlot = viewModel::startRfLearnSlot,
                                onCancelRfLearn = viewModel::cancelRfLearn,
                                onClearRfRemoteCodes = viewModel::clearRfRemoteCodes,
                                onSaveStarterCalibration = viewModel::saveStarterCalibration,
                                onClearStarterCalibrationStatus = viewModel::clearStarterCalibrationStatus,
                                onToggleBackgroundDiscovery = onToggleBgDiscoveryStable,
                                onTriggerBackgroundScanNow = onTriggerBgScanNow,
                                onSuppressNextBackgroundLock = viewModel::suppressNextBackgroundLock,
                                onVerifyOwnerPin = viewModel::verifyOwnerPinAsync,
                                onVerifyOwnerPattern = viewModel::verifyOwnerPatternAsync,
                                onExecuteCarAction = viewModel::executeAction,
                                onToggleSilenceMode = viewModel::toggleSilenceMode,
                                onToggleRemoteFisik = viewModel::toggleRemoteFisik,
                                onToggleValetMode = viewModel::toggleValetMode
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
                        composable(WifiMotorRoutes.ROUTE_SERIAL) {
                            SerialScreen(
                                uiState = uiState,
                                onBack = popBack,
                                onSaveSerial = viewModel::saveDeviceSerial,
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
                                onStartOtaUpdate = viewModel::startOtaFirmwareUpdate,
                                onResetOtaState = viewModel::resetOtaState,
                                onSuppressNextBackgroundLock = viewModel::suppressNextBackgroundLock,
                                onVerifyOwnerPin = viewModel::verifyOwnerPinAsync,
                                onVerifyOwnerPattern = viewModel::verifyOwnerPatternAsync,
                                onOpenPinSettings = openPasswordRoute
                            )
                        }
                    }
                }
            }
        }

        val hasTopNavBar = showTopLevelNav && navMenuPosition == id.sarama.autora.data.NavMenuPosition.TOP
        val topToastOffset by animateDpAsState(
            targetValue = when {
                hasTopNavBar -> 74.dp
                showAutoReconnectBar -> 58.dp
                else -> 8.dp
            },
            animationSpec = tween(220, easing = FastOutSlowInEasing),
            label = "top_toast_offset"
        )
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

    if (showOverlayPermissionDialog) {
        OverlayPermissionDialog(
            isCarMode = uiState.isCarMode,
            onOpenSettings = {
                showOverlayPermissionDialog = false
                suppressNextBackgroundLock = true
                val packageIntent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
                try {
                    overlaySettingsLauncher.launch(packageIntent)
                } catch (_: ActivityNotFoundException) {
                    try {
                        overlaySettingsLauncher.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                    } catch (_: ActivityNotFoundException) {
                        suppressNextBackgroundLock = false
                        viewModel.emitCommandFeedback(
                            message = "Perangkat ini tidak mendukung izin tampilan overlay melayang.",
                            isError = true
                        )
                    }
                }
            },
            onDismiss = { showOverlayPermissionDialog = false }
        )
    }

    if (uiState.hasLoadedSettings && !uiState.settings.firstRunSetupCompleted && !showOverlayPermissionDialog) {
        FirstRunSecuritySetupDialog(
            initialSafeHoldEnabled = uiState.settings.safeHoldButtonsEnabled,
            initialAlarmNotifEnabled = uiState.settings.alarmNotificationEnabled,
            onSaveSetup = viewModel::completeFirstRunSecuritySetup,
            onSkip = viewModel::skipFirstRunSecuritySetup,
            onCompleted = { alarmNotifEnabled ->
                if (alarmNotifEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val hasNotif = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasNotif) {
                        alarmNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            },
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

    if (showDashboardOtaDialog) {
        id.sarama.autora.ui.screens.OtaFirmwareDialog(
            isModuleConnected = uiState.isModuleConnected,
            ignitionOn = uiState.ignitionOn,
            lockModeAman = uiState.lockModeAman,
            activeIp = uiState.selectedMotor?.ipAddress ?: uiState.settings.activeIp,
            otaState = uiState.otaState,
            connectedVariant = uiState.resolvedConnectedOtaVariant,
            currentFirmwareVersion = uiState.espHandshakeConfig?.firmwareVersion,
            batteryVolts = uiState.moduleBatteryVolts,
            onStartOtaUpdate = viewModel::startOtaFirmwareUpdate,
            onSuppressNextBackgroundLock = viewModel::suppressNextBackgroundLock,
            onDismiss = {
                if (!uiState.otaState.isUploading) {
                    viewModel.resetOtaState()
                    showDashboardOtaDialog = false
                }
            }
        )
    }

    if (showDashboardOtaAuthGate) {
        id.sarama.autora.ui.screens.OwnerSecurityAuthGateDialog(
            featureName = "Pembaruan Perangkat",
            actionButtonLabel = "Lanjutkan",
            expectedPin = uiState.settings.appPin,
            expectedPattern = uiState.settings.appPattern,
            biometricLockEnabled = uiState.settings.fingerprintUnlockEnabled,
            preferredLockMethod = uiState.settings.effectivePrimaryLockMethod,
            failedAttempts = uiState.lockFailedAttempts,
            lockoutUntilElapsedMs = uiState.lockoutUntilElapsedMs,
            onVerifyPin = viewModel::verifyOwnerPinAsync,
            onVerifyPattern = viewModel::verifyOwnerPatternAsync,
            onVerified = {
                showDashboardOtaAuthGate = false
                viewModel.resetOtaState()
                showDashboardOtaDialog = true
            },
            onOpenPinSettings = {
                showDashboardOtaAuthGate = false
                openPasswordRoute()
            },
            onDismiss = { showDashboardOtaAuthGate = false }
        )
    }
    }
}
