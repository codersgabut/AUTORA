package id.sarama.autora.service

import android.animation.Animator
import android.animation.ObjectAnimator
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import id.sarama.autora.MainActivity
import id.sarama.autora.R
import id.sarama.autora.WifiMotorApp
import id.sarama.autora.data.AppSettings
import id.sarama.autora.data.LiveMotorButtonSnapshot
import id.sarama.autora.data.MotorAction
import id.sarama.autora.network.ModuleTelemetryParser
import id.sarama.autora.network.MotorCommandResult
import id.sarama.autora.core.designsystem.R as DesignR
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

class FloatingControlService : Service() {

    private enum class FeedbackKind {
        READY, INFO, PROCESS, SUCCESS, FAILURE
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var overlayLayoutParams: WindowManager.LayoutParams? = null
    private var rootFrame: FrameLayout? = null
    private var hudCard: LinearLayout? = null
    private var feedbackContainer: LinearLayout? = null
    private var buttonRowContainer: LinearLayout? = null
    private var minimizeButton: TextView? = null
    private var closeButton: TextView? = null
    private var statusBadge: TextView? = null
    private var telemetryDivider: View? = null
    private var batteryBadge: TextView? = null
    private var statusSubtext: TextView? = null
    private var statusDot: View? = null
    private var processSpinner: ProgressBar? = null
    private var podRefs: Map<HudPodId, HudPodRefs> = emptyMap()
    private var activePod: HudPodId? = null
    private var hasStyledPods = false
    private var isMinimized = false
    private var isStopHeld = false
    private var stopHoldJob: Job? = null
    private var starterMaxCrankJob: Job? = null
    private var latestSnapshot: LiveMotorButtonSnapshot = LiveMotorButtonSnapshot()
    private var liveSyncJob: Job? = null
    private var settingsSyncJob: Job? = null
    private var isDismissing = false
    private var activeOverlayAnimator: Animator? = null
    private var pulseAnimator: ObjectAnimator? = null
    private var resetStatusJob: Job? = null
    private var currentPalette: FloatingMaterialPalette? = null
    private var currentSettings: AppSettings = AppSettings()
    private var currentSelectedMotor: id.sarama.autora.data.MotorEntity? = null
    private var currentFeedbackTag: String = "SIAP"
    private var currentFeedbackDetail: String = ""
    private var currentFeedbackKind: FeedbackKind = FeedbackKind.READY
    private var currentFeedbackProcessing: Boolean = false
    private val isCommandInFlight = AtomicBoolean(false)
    @Volatile private var floatingStarterHeld = false
    @Volatile private var pendingStarterRelease = false
    @Volatile private var pendingStarterReleasePod: HudPodId? = null
    @Volatile private var lastFloatingTapAtMs = 0L
    private var screenOffReceiver: BroadcastReceiver? = null

    private fun isSystemNightMode(config: Configuration = resources.configuration): Boolean {
        return (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (rootFrame != null) {
            val isCar = isCarModeActive(currentSettings)
            val nextPalette = resolveFloatingMaterialPalette(
                context = this,
                darkTheme = currentSettings.resolvedDarkTheme(isSystemNightMode(newConfig)),
                accentTheme = currentSettings.accentTheme,
                isCarMode = isCar,
                motorTheme = currentSettings.motorTheme,
                carTheme = currentSettings.carTheme
            )
            if (nextPalette != currentPalette) {
                currentPalette = nextPalette
                refreshOverlayTheme()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private var isCreatingOverlay = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            if (!isRunning) {
                startForegroundNotification()
            }
            dismissOverlayAndStop(openAppAfter = false)
            return START_NOT_STICKY
        }

        // Always enter foreground promptly when started via startForegroundService
        if (!startForegroundNotification()) {
            markRunningState(false)
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            markRunningState(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        // If user re-activated while an exit animation was mid-flight, reverse smoothly back into view
        if (isDismissing && rootFrame != null) {
            isDismissing = false
            markRunningState(true)
            hudCard?.let {
                it.isEnabled = true
                animateOverlayEnter(it)
            }
            return START_NOT_STICKY
        }

        if (rootFrame == null && !isCreatingOverlay) {
            isCreatingOverlay = true
            serviceScope.launch {
                try {
                    val repo = (application as WifiMotorApp).repository
                    val initialSettings = runCatching { repo.getSettingsOnce() }.getOrDefault(AppSettings())
                    currentSettings = initialSettings
                    val palette = resolveOverlayPalette(initialSettings)
                    if (rootFrame == null && !isDismissing) {
                        currentPalette = palette
                        showOverlayControl(palette)
                        registerScreenOffReceiver()
                        observeLiveStateSync()
                        observeSettingsSync()
                    }
                } finally {
                    isCreatingOverlay = false
                }
            }
        }
        markRunningState(true)
        return START_NOT_STICKY
    }

    private fun observeLiveStateSync() {
        liveSyncJob?.cancel()
        val repo = (application as WifiMotorApp).repository
        liveSyncJob = serviceScope.launch {
            repo.liveSnapshot.collect { snapshot ->
                latestSnapshot = snapshot
                updateStopPodSubtitle(snapshot.ignitionOn)
                applyPodVisualState(resolvePodFromSnapshot(snapshot), force = true)
                if (currentFeedbackKind == FeedbackKind.READY && !currentFeedbackProcessing) {
                    renderFeedbackPillColors(
                        tag = resolveIdleStatusTag(snapshot),
                        detail = "",
                        kind = FeedbackKind.READY,
                        isProcessing = false,
                        palette = activePalette()
                    )
                }
            }
        }
    }

    private fun observeSettingsSync() {
        settingsSyncJob?.cancel()
        val repo = (application as WifiMotorApp).repository
        settingsSyncJob = serviceScope.launch {
            kotlinx.coroutines.flow.combine(
                repo.settingsFlow,
                repo.selectedMotorFlow,
                repo.liveSnapshot
            ) { settings, selectedMotor, _ ->
                settings to selectedMotor
            }.collect { (settings, selectedMotor) ->
                currentSettings = settings
                currentSelectedMotor = selectedMotor
                val isCar = isCarModeActive(settings)
                podRefs[HudPodId.MATI]?.labelView?.text = if (isCar) "MATI" else "MATIKAN"
                podRefs[HudPodId.AUX]?.apply {
                    labelView.text = auxPodLabel(isCar)
                    iconView.setImageResource(auxPodIcon(isCar))
                }
                val nextPalette = resolveOverlayPalette(settings)
                if (nextPalette != currentPalette) {
                    currentPalette = nextPalette
                    refreshOverlayTheme()
                }
            }
        }
    }

    private fun resolveOverlayPalette(
        settings: AppSettings,
        config: Configuration = resources.configuration
    ): FloatingMaterialPalette {
        val isCar = isCarModeActive(settings)
        return resolveFloatingMaterialPalette(
            context = this,
            darkTheme = settings.resolvedDarkTheme(isSystemNightMode(config)),
            accentTheme = settings.accentTheme,
            isCarMode = isCar,
            motorTheme = settings.motorTheme,
            carTheme = settings.carTheme
        )
    }

    private fun activePalette(): FloatingMaterialPalette {
        return currentPalette ?: resolveOverlayPalette(currentSettings).also { currentPalette = it }
    }

    private fun resolvePodFromSnapshot(snapshot: LiveMotorButtonSnapshot): HudPodId? {
        return when {
            snapshot.ignitionOn && (snapshot.engineStartedInCycle ||
                snapshot.lastAction == MotorAction.DIRECT_START ||
                snapshot.lastAction == MotorAction.ENGINE_START) -> HudPodId.HIDUP
            snapshot.ignitionOn -> HudPodId.KONTAK
            snapshot.updatedAtMs > 0L && !snapshot.ignitionOn -> HudPodId.MATI
            else -> activePod
        }
    }

    private fun markRunningState(running: Boolean) {
        isRunningFlag.set(running)
        // Use an independent IO scope so DataStore write completes even when serviceScope is cancelled in onDestroy
        val app = application as WifiMotorApp
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { app.repository.updateFloatingRunning(running) }
        }
    }

    private fun startForegroundNotification(): Boolean {
        createNotificationChannel()

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingControlService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(id.sarama.autora.core.designsystem.R.drawable.ic_motor_notif)
            .setContentTitle(getString(R.string.notif_floating_title))
            .setContentText(getString(R.string.notif_floating_text))
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.action_close), stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (_: IllegalStateException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_floating),
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
    }

    private fun resolveIdleStatusTag(snapshot: LiveMotorButtonSnapshot): String {
        return when {
            snapshot.lockModeAman -> "MODE AMAN"
            snapshot.ignitionOn && snapshot.engineStartedInCycle -> "MESIN HIDUP"
            snapshot.ignitionOn -> "KONTAK ON"
            snapshot.updatedAtMs > 0L -> "KONTAK OFF"
            else -> "SIAP"
        }
    }

    private fun updateStopPodSubtitle(ignitionOn: Boolean) {
        val sub = podRefs[HudPodId.MATI]?.subtitleView ?: return
        if (ignitionOn) {
            sub.text = "Tahan 1 dtk"
            sub.visibility = View.VISIBLE
        } else {
            sub.text = ""
            sub.visibility = View.INVISIBLE
        }
    }

    private fun setMinimized(minimized: Boolean) {
        if (isMinimized == minimized || isDismissing) return
        isMinimized = minimized
        if (minimized) {
            stopHoldJob?.cancel()
            stopHoldJob = null
            if (isStopHeld) {
                isStopHeld = false
                applyPodVisualState(activePod, force = true)
            }
            releaseHeldStarterIfNeeded()
        }
        val row = buttonRowContainer
        val params = overlayLayoutParams
        val root = rootFrame
        val wm = windowManager

        row?.visibility = if (minimized) View.GONE else View.VISIBLE
        minimizeButton?.apply {
            text = if (minimized) "⌄" else "—"
            contentDescription = if (minimized) "Buka panel kontrol penuh" else "Kecilkan menjadi kapsul ringkas"
        }
        (hudCard?.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
            lp.width = if (minimized) FrameLayout.LayoutParams.WRAP_CONTENT else FrameLayout.LayoutParams.MATCH_PARENT
            hudCard?.layoutParams = lp
        }
        (feedbackContainer?.parent as? LinearLayout)?.let { topRow ->
            (topRow.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
                lp.width = if (minimized) LinearLayout.LayoutParams.WRAP_CONTENT else LinearLayout.LayoutParams.MATCH_PARENT
                lp.bottomMargin = if (minimized) 0 else dp(12)
                topRow.layoutParams = lp
            }
        }
        (feedbackContainer?.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
            lp.width = if (minimized) LinearLayout.LayoutParams.WRAP_CONTENT else 0
            lp.weight = if (minimized) 0f else 1f
            feedbackContainer?.layoutParams = lp
        }
        (statusSubtext?.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
            lp.width = if (minimized) LinearLayout.LayoutParams.WRAP_CONTENT else 0
            lp.weight = if (minimized) 0f else 1f
            statusSubtext?.layoutParams = lp
        }
        hudCard?.setPadding(dp(12), dp(10), dp(12), if (minimized) dp(10) else dp(12))

        if (params != null && root != null && wm != null && root.isAttachedToWindow) {
            val dockWidth = minOf(resources.displayMetrics.widthPixels, dp(520))
            params.width = if (minimized) WindowManager.LayoutParams.WRAP_CONTENT else dockWidth
            runCatching { wm.updateViewLayout(root, params) }
        }
        hudCard?.let { card ->
            card.animate().cancel()
            card.scaleX = 0.96f
            card.scaleY = 0.96f
            card.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(150L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    private fun showOverlayControl(palette: FloatingMaterialPalette) {
        currentPalette = palette
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val initialSnapshot = (application as WifiMotorApp).repository.liveSnapshot.value
        latestSnapshot = initialSnapshot

        // Position comfortably in lower-middle area so Google Maps top turn-by-turn banner stays unobstructed
        val screenH = resources.displayMetrics.heightPixels
        val defaultY = (screenH * 0.62f).toInt().coerceIn(dp(120), (screenH - dp(215)).coerceAtLeast(dp(120)))
        val dockWidth = minOf(resources.displayMetrics.widthPixels, dp(520))
        val params = WindowManager.LayoutParams(
            dockWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = defaultY
        }
        overlayLayoutParams = params

        val root = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
            clipChildren = false
            clipToPadding = false
            setPadding(dp(12), dp(6), dp(12), dp(12))
        }

        // Frosted Dark Cockpit Card (24dp radius, hairline border, soft elevation)
        val panel = LinearLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            elevation = dpFloat(10f)
            clipChildren = false
            clipToPadding = false
        }

        val topRow = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val statusPill = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(34)
            setPadding(dp(4), dp(4), dp(8), dp(4))
            setOnClickListener {
                if (isMinimized) {
                    runCatching { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
                    setMinimized(false)
                }
            }
        }
        feedbackContainer = statusPill

        val pulseDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply {
                marginEnd = dp(8)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(palette.readyAccent)
            }
        }
        statusDot = pulseDot
        startDotPulse(pulseDot)

        val spinner = ProgressBar(this, null, android.R.attr.progressBarStyleSmall).apply {
            layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply {
                marginEnd = dp(8)
            }
            indeterminateTintList = ColorStateList.valueOf(palette.infoAccent)
            visibility = View.GONE
        }
        processSpinner = spinner

        val statusTag = TextView(this).apply {
            text = resolveIdleStatusTag(initialSnapshot)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.03f
            setTextColor(palette.onSurface)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            maxLines = 1
        }
        statusBadge = statusTag

        val divider = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(1).coerceAtLeast(1), dp(14)).apply {
                marginStart = dp(10)
                marginEnd = dp(10)
            }
            setBackgroundColor(palette.cardBorder)
            visibility = View.GONE
        }
        telemetryDivider = divider

        val battView = TextView(this).apply {
            text = ""
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.warningAccent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            maxLines = 1
            visibility = View.GONE
        }
        batteryBadge = battView

        val statusDetail = TextView(this).apply {
            text = ""
            setTextColor(palette.onSurfaceVariant)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(8)
            }
            visibility = View.GONE
        }
        statusSubtext = statusDetail

        statusPill.addView(pulseDot)
        statusPill.addView(spinner)
        statusPill.addView(statusTag)
        statusPill.addView(divider)
        statusPill.addView(battView)
        statusPill.addView(statusDetail)

        // Subtle Circular Minimize Button (collapses to compact mini-pill)
        val minBtn = TextView(this).apply {
            text = "—"
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.onSurface)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                marginEnd = dp(8)
            }
            contentDescription = "Kecilkan menjadi kapsul ringkas"
            setOnClickListener { view ->
                runCatching { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
                animateTapPop(view)
                setMinimized(!isMinimized)
            }
        }
        minimizeButton = minBtn

        // Subtle Circular Close Button (returns directly to Mode Stang / full app)
        val closeBtn = TextView(this).apply {
            text = "✕"
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.onSurface)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            contentDescription = "Tutup mode melayang dan masuk ke aplikasi penuh"
            setOnClickListener { view ->
                runCatching { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
                animateTapPop(view)
                dismissOverlayAndStop(openAppAfter = true)
            }
        }
        closeButton = closeBtn

        topRow.addView(statusPill)
        topRow.addView(minBtn)
        topRow.addView(closeBtn)
        panel.addView(topRow)

        // 4 Glove-Friendly Vertical OEM Action Pods: STARTER | MATIKAN | KONTAK | JOK (PINTU)
        val buttonRow = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            clipChildren = false
            clipToPadding = false
        }
        buttonRowContainer = buttonRow

        val isCarInit = isCarModeActive()
        val hidupPod = createMaterialYouPod(
            id = HudPodId.HIDUP,
            label = "STARTER",
            subtitle = "Tahan",
            iconRes = id.sarama.autora.core.designsystem.R.drawable.ic_hud_start,
            weight = 1f,
            marginEndDp = 8
        ) {}
        floatingStarterHeld = false
        hidupPod.container.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(70L).start()
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    floatingStarterHeld = true
                    starterMaxCrankJob?.cancel()
                    starterMaxCrankJob = serviceScope.launch {
                        delay(6000L)
                        if (floatingStarterHeld) {
                            releaseHeldStarterIfNeeded()
                        }
                    }
                    sendFloatingCommand(
                        podId = HudPodId.HIDUP,
                        action = MotorAction.STARTER_PRESS,
                        sendingDetail = "Starter aktif (tahan)...",
                        successDetail = "Starter aktif"
                    )
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(90L).start()
                    starterMaxCrankJob?.cancel()
                    starterMaxCrankJob = null
                    if (floatingStarterHeld) {
                        floatingStarterHeld = false
                        sendFloatingCommand(
                            podId = HudPodId.HIDUP,
                            action = MotorAction.STARTER_RELEASE,
                            sendingDetail = "Melepas starter...",
                            successDetail = "Starter dilepas"
                        )
                    }
                    true
                }
                else -> false
            }
        }

        val matiPod = createMaterialYouPod(
            id = HudPodId.MATI,
            label = if (isCarInit) "MATI" else "MATIKAN",
            subtitle = if (initialSnapshot.ignitionOn) "Tahan 1 dtk" else "",
            iconRes = id.sarama.autora.core.designsystem.R.drawable.ic_hud_power_off,
            weight = 1f,
            marginEndDp = 8
        ) {}
        matiPod.container.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(70L).start()
                    val requiresHold = latestSnapshot.ignitionOn
                    if (!requiresHold) {
                        runCatching { v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
                        val isCar = isCarModeActive()
                        val vCap = if (isCar) "Mobil" else "Motor"
                        sendFloatingCommand(
                            podId = HudPodId.MATI,
                            action = if (isCar) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF,
                            sendingDetail = "Mematikan mesin & kontak...",
                            successDetail = "$vCap dimatikan"
                        )
                    } else {
                        isStopHeld = true
                        applyPodVisualState(activePod, force = true)
                        updateFeedbackBar(
                            tag = "TAHAN 1 DTK",
                            detail = "Tahan untuk mematikan mesin...",
                            kind = FeedbackKind.INFO,
                            isProcessing = false,
                            autoReturnToReady = false
                        )
                        stopHoldJob?.cancel()
                        stopHoldJob = serviceScope.launch {
                            delay(STOP_HOLD_DURATION_MS)
                            if (isStopHeld) {
                                isStopHeld = false
                                runCatching { v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
                                applyPodVisualState(activePod, force = true)
                                val isCar = isCarModeActive()
                                val vCap = if (isCar) "Mobil" else "Motor"
                                sendFloatingCommand(
                                    podId = HudPodId.MATI,
                                    action = if (isCar) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF,
                                    sendingDetail = "Mematikan mesin & kontak...",
                                    successDetail = "$vCap dimatikan"
                                )
                            }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(90L).start()
                    if (isStopHeld) {
                        isStopHeld = false
                        stopHoldJob?.cancel()
                        stopHoldJob = null
                        applyPodVisualState(activePod, force = true)
                        if (event.actionMasked == MotionEvent.ACTION_UP) {
                            updateFeedbackBar(
                                tag = "TAHAN",
                                detail = "Tahan 1 detik untuk mematikan",
                                kind = FeedbackKind.INFO,
                                isProcessing = false,
                                autoReturnToReady = true
                            )
                        } else {
                            updateFeedbackBar(
                                tag = resolveIdleStatusTag(latestSnapshot),
                                detail = "",
                                kind = FeedbackKind.READY,
                                isProcessing = false,
                                autoReturnToReady = false
                            )
                        }
                    }
                    true
                }
                else -> false
            }
        }

        val kontakPod = createMaterialYouPod(
            id = HudPodId.KONTAK,
            label = "KONTAK",
            subtitle = "",
            iconRes = id.sarama.autora.core.designsystem.R.drawable.ic_hud_key,
            weight = 1f,
            marginEndDp = 8
        ) {
            val isCar = isCarModeActive()
            val vName = if (isCar) "mobil" else "motor"
            sendFloatingCommand(
                podId = HudPodId.KONTAK,
                action = if (isCar) MotorAction.CAR_KONTAK_ON else MotorAction.IGNITION_ON,
                sendingDetail = "Mengaktifkan kontak $vName...",
                successDetail = "Kontak $vName aktif"
            )
        }

        val auxPod = createMaterialYouPod(
            id = HudPodId.AUX,
            label = auxPodLabel(isCarInit),
            subtitle = "",
            iconRes = auxPodIcon(isCarInit),
            weight = 1f,
            marginEndDp = 0
        ) {
            val isCar = isCarModeActive()
            sendFloatingCommand(
                podId = HudPodId.AUX,
                action = when {
                    isCar -> MotorAction.CAR_UNLOCK
                    hasSeatActuator() -> MotorAction.SEAT
                    else -> MotorAction.MODE_NORMAL
                },
                sendingDetail = when {
                    isCar -> "Membuka kunci pintu..."
                    hasSeatActuator() -> "Membuka jok motor..."
                    else -> "Membuka kunci motor..."
                },
                successDetail = when {
                    isCar -> "Pintu dibuka"
                    hasSeatActuator() -> "Jok dibuka"
                    else -> "Motor terbuka"
                }
            )
        }

        podRefs = mapOf(
            HudPodId.HIDUP to hidupPod,
            HudPodId.MATI to matiPod,
            HudPodId.KONTAK to kontakPod,
            HudPodId.AUX to auxPod
        )

        buttonRow.addView(hidupPod.container)
        buttonRow.addView(matiPod.container)
        buttonRow.addView(kontakPod.container)
        buttonRow.addView(auxPod.container)

        panel.addView(buttonRow)
        root.addView(panel)

        hudCard = panel
        rootFrame = root
        isDismissing = false
        isMinimized = false
        isStopHeld = false

        currentFeedbackTag = resolveIdleStatusTag(initialSnapshot)
        currentFeedbackDetail = ""
        currentFeedbackKind = FeedbackKind.READY
        currentFeedbackProcessing = false

        refreshOverlayTheme()
        applyPodVisualState(resolvePodFromSnapshot(initialSnapshot), force = true)

        // Allow smooth vertical positioning on the header strip while staying centered
        attachVerticalSlideListener(statusPill, wm, root, params) { isDismissing }

        panel.alpha = 0f
        panel.scaleX = 0.96f
        panel.scaleY = 0.92f
        panel.translationY = dp(12).toFloat()

        runCatching { wm.addView(root, params) }
            .onSuccess {
                animateOverlayEnter(panel)
            }
            .onFailure {
                markRunningState(false)
                stopSelf()
            }
    }

    private fun refreshOverlayTheme() {
        val palette = activePalette()
        val hairlinePx = dp(1).coerceAtLeast(1)
        hudCard?.background = buildM3RoundedDrawable(
            fillColor = palette.surfaceContainer,
            strokeColor = palette.cardBorder,
            strokeWidthPx = hairlinePx,
            cornerRadiusPx = dpFloat(24f)
        )
        val circleBtnBg = {
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(palette.surfaceContainerHigh)
                setStroke(hairlinePx, palette.cardBorder)
            }
        }
        minimizeButton?.apply {
            background = circleBtnBg()
            setTextColor(palette.onSurface)
        }
        closeButton?.apply {
            background = circleBtnBg()
            setTextColor(palette.onSurface)
        }
        telemetryDivider?.setBackgroundColor(palette.cardBorder)
        renderFeedbackPillColors(
            tag = currentFeedbackTag,
            detail = currentFeedbackDetail,
            kind = currentFeedbackKind,
            isProcessing = currentFeedbackProcessing,
            palette = palette
        )
        applyPodVisualState(activePod, force = true)
    }

    private fun renderFeedbackPillColors(
        tag: String,
        detail: String,
        kind: FeedbackKind,
        isProcessing: Boolean,
        palette: FloatingMaterialPalette
    ) {
        val isIdleReady = kind == FeedbackKind.READY && !isProcessing
        val idleDotColor = when {
            latestSnapshot.lockModeAman -> palette.warningAccent
            latestSnapshot.ignitionOn -> palette.readyAccent
            else -> palette.onSurfaceVariant
        }
        val (dotColor, tagColor, detailColor) = when (kind) {
            FeedbackKind.READY -> Triple(idleDotColor, palette.onSurface, palette.onSurfaceVariant)
            FeedbackKind.INFO -> Triple(palette.warningAccent, palette.warningAccent, palette.onSurface)
            FeedbackKind.PROCESS -> Triple(palette.infoAccent, palette.infoAccent, palette.onSurface)
            FeedbackKind.SUCCESS -> Triple(palette.readyAccent, palette.readyAccent, palette.onSurface)
            FeedbackKind.FAILURE -> Triple(palette.dangerAccent, palette.dangerAccent, palette.onSurface)
        }

        statusDot?.visibility = if (isProcessing) View.GONE else View.VISIBLE
        (statusDot?.background as? GradientDrawable)?.setColor(dotColor)
        processSpinner?.visibility = if (isProcessing) View.VISIBLE else View.GONE
        processSpinner?.indeterminateTintList = ColorStateList.valueOf(dotColor)

        feedbackContainer?.background = null
        statusBadge?.apply {
            text = if (isIdleReady) resolveIdleStatusTag(latestSnapshot) else tag
            setTextColor(tagColor)
        }

        val battV = latestSnapshot.batteryVolts
        val showBattery = isIdleReady && battV > 1.0f
        telemetryDivider?.visibility = if (showBattery) View.VISIBLE else View.GONE
        batteryBadge?.apply {
            if (showBattery) {
                text = String.format(java.util.Locale.US, "%.1fV", battV)
                setTextColor(
                    if (battV < ModuleTelemetryParser.BATTERY_LOW_WARN_V) {
                        palette.dangerAccent
                    } else {
                        palette.warningAccent
                    }
                )
                visibility = View.VISIBLE
            } else {
                visibility = View.GONE
            }
        }

        statusSubtext?.apply {
            val showDetail = !isIdleReady && detail.isNotBlank()
            text = detail
            setTextColor(detailColor)
            visibility = if (showDetail) View.VISIBLE else View.GONE
        }
    }

    private fun applyPodVisualState(selected: HudPodId?, force: Boolean = false) {
        if (!force && hasStyledPods && selected == activePod) return
        activePod = selected
        hasStyledPods = true
        applyPodVisualStateToRefs(
            podRefs = podRefs,
            selected = selected,
            palette = activePalette(),
            isIgnitionOn = latestSnapshot.ignitionOn,
            isStopHeld = isStopHeld
        )
    }

    private fun startDotPulse(dot: View) {
        pulseAnimator?.cancel()
        pulseAnimator = createDotPulseAnimator(dot)
    }

    private fun animateOverlayEnter(target: View) {
        activeOverlayAnimator?.cancel()
        activeOverlayAnimator = createOverlayEnterAnimator(target, ENTER_ANIM_DURATION_MS)
    }

    private fun releaseHeldStarterIfNeeded() {
        starterMaxCrankJob?.cancel()
        starterMaxCrankJob = null
        val shouldRelease = floatingStarterHeld || pendingStarterRelease
        floatingStarterHeld = false
        pendingStarterRelease = false
        pendingStarterReleasePod = null
        if (!shouldRelease) return
        val repo = (application as? WifiMotorApp)?.repository ?: return
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { repo.executeAction(action = MotorAction.STARTER_RELEASE, triggerHaptic = false) }
        }
    }

    private fun dismissOverlayAndStop(openAppAfter: Boolean) {
        releaseHeldStarterIfNeeded()
        if (isDismissing) return
        markRunningState(false)

        // Launch full app immediately while overlay window is still attached (Android 12+ BAL reliability)
        if (openAppAfter) {
            launchMainApp()
        }

        val root = rootFrame
        val visibleView = hudCard
        if (root == null || visibleView == null || !root.isAttachedToWindow) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        isDismissing = true
        activeOverlayAnimator?.cancel()
        visibleView.isEnabled = false

        activeOverlayAnimator = createOverlayExitAnimator(
            target = visibleView,
            durationMs = EXIT_ANIM_DURATION_MS,
            isDismissingProvider = { isDismissing },
            onCompleted = {
                removeOverlayViewSafely()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        )
    }

    private fun launchMainApp() {
        val launch = Intent(this@FloatingControlService, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        runCatching { startActivity(launch) }
    }

    /** Tombol ke-4: PINTU (mobil), JOK (motor dengan selenoid jok), atau BUKA kunci (motor tanpa selenoid jok). */
    private fun hasSeatActuator(): Boolean = currentSelectedMotor?.hasSeatActuator == true

    private fun auxPodLabel(isCar: Boolean): String = when {
        isCar -> "PINTU"
        hasSeatActuator() -> "JOK"
        else -> "BUKA"
    }

    private fun auxPodIcon(isCar: Boolean): Int = when {
        !isCar && hasSeatActuator() -> DesignR.drawable.ic_btn_seat_open
        else -> DesignR.drawable.ic_car_unlock
    }

    private fun isCarModeActive(settings: AppSettings = currentSettings): Boolean {
        val repo = (application as WifiMotorApp).repository
        return id.sarama.autora.data.VehicleMode.resolveEffective(
            preferred = settings.vehicleMode,
            motor = currentSelectedMotor,
            liveVehicleType = repo.liveSnapshot.value.detectedVehicleType,
            deviceSerialFallback = settings.deviceSerial
        ) == id.sarama.autora.data.VehicleMode.CAR
    }

    private fun sendFloatingCommand(
        podId: HudPodId,
        action: MotorAction,
        sendingDetail: String,
        successDetail: String
    ) {
        if (isDismissing) return
        val vName = if (isCarModeActive()) "mobil" else "motor"
        val isFingerprintProtectedAction = action.isEngineStartAction ||
            action == MotorAction.STARTER_PRESS ||
            action == MotorAction.IGNITION_ON ||
            action == MotorAction.CAR_KONTAK_ON ||
            action == MotorAction.CAR_UNLOCK ||
            action == MotorAction.SEAT ||
            action == MotorAction.MODE_NORMAL ||
            action == MotorAction.CAR_MODE_NORMAL
        val isShutdownAction = action == MotorAction.IGNITION_OFF ||
            action == MotorAction.CAR_ENGINE_STOP ||
            action == MotorAction.CAR_KONTAK_OFF ||
            action == MotorAction.STARTER_RELEASE
        if (currentSettings.fingerprintMotorControlEnabled && isFingerprintProtectedAction) {
            if (action == MotorAction.STARTER_PRESS) floatingStarterHeld = false
            updateFeedbackBar(
                tag = "SIDIK JARI",
                detail = "Akses $vName butuh Sidik Jari di aplikasi",
                kind = FeedbackKind.FAILURE,
                isProcessing = false,
                autoReturnToReady = true
            )
            return
        }
        val isCrankAction = action.isEngineStartAction || action == MotorAction.STARTER_PRESS
        if (isCrankAction && currentSelectedMotor?.isManualTransmission == true) {
            if (action == MotorAction.STARTER_PRESS) {
                floatingStarterHeld = false
                pendingStarterRelease = false
                pendingStarterReleasePod = null
            }
            updateFeedbackBar(
                tag = "MANUAL",
                detail = "Transmisi Manual: pastikan Netral lewat kokpit",
                kind = FeedbackKind.FAILURE,
                isProcessing = false,
                autoReturnToReady = true
            )
            return
        }
        val repoForLock = (application as WifiMotorApp).repository
        val appLockEnforced = currentSettings.requireAppPin && currentSettings.hasAnyAppLockCredential
        if (appLockEnforced && !isShutdownAction) {
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            val isAppSessionLocked = repoForLock.isAppLockCurrentlyLocked(currentSettings)
            if (km?.isKeyguardLocked == true || isAppSessionLocked) {
                if (action == MotorAction.STARTER_PRESS) floatingStarterHeld = false
                updateFeedbackBar(
                    tag = "TERKUNCI",
                    detail = "Buka kunci HP & aplikasi terlebih dahulu",
                    kind = FeedbackKind.FAILURE,
                    isProcessing = false,
                    autoReturnToReady = false
                )
                dismissOverlayAndStop(openAppAfter = false)
                return
            }
        }
        val nowMs = System.currentTimeMillis()
        if (!isShutdownAction &&
            (isCommandInFlight.get() || (nowMs - lastFloatingTapAtMs) < 650L)
        ) {
            if (action == MotorAction.STARTER_PRESS) floatingStarterHeld = false
            return
        }

        val repo = (application as WifiMotorApp).repository
        val prevSnap = repo.liveSnapshot.value
        if (action != MotorAction.STARTER_RELEASE &&
            BackgroundCommandGuard.isHardwareModeMismatch(isCarModeActive(), prevSnap.detectedVehicleType)
        ) {
            if (action == MotorAction.STARTER_PRESS) floatingStarterHeld = false
            updateFeedbackBar(
                tag = "MODE SALAH",
                detail = "Mode tidak cocok dengan modul terhubung",
                kind = FeedbackKind.FAILURE,
                isProcessing = false,
                autoReturnToReady = true
            )
            return
        }
        if (action == MotorAction.STARTER_PRESS && !prevSnap.ignitionOn) {
            floatingStarterHeld = false
            updateFeedbackBar(
                tag = "KONTAK OFF",
                detail = "Nyalakan Kontak ON terlebih dahulu sebelum Starter",
                kind = FeedbackKind.FAILURE,
                isProcessing = false,
                autoReturnToReady = true
            )
            return
        }
        val activeIp = currentSelectedMotor?.ipAddress?.takeIf { it.isNotBlank() } ?: currentSettings.activeIp
        val isSnapLive = BackgroundCommandGuard.isSnapshotFresh(
            repo = repo,
            activeIp = activeIp,
            snapshot = prevSnap,
            nowMs = nowMs,
            ttlMs = 10_000L
        )
        if (isSnapLive && action != MotorAction.STARTER_RELEASE) {
            val alreadyInStateMsg = when (podId) {
                HudPodId.HIDUP -> if (action.isEngineStartAction && prevSnap.ignitionOn && !prevSnap.lockModeAman && prevSnap.engineStartedInCycle) {
                    "Mesin $vName sudah hidup"
                } else null
                // Never block MATI optimistically so emergency shutoff always transmits even if vehicle was started via key/RF
                HudPodId.MATI -> null
                HudPodId.KONTAK -> if (prevSnap.ignitionOn && !prevSnap.lockModeAman) {
                    "Kontak $vName sudah ON"
                } else null
                HudPodId.AUX -> null
            }
            if (alreadyInStateMsg != null) {
                if (action == MotorAction.STARTER_PRESS) floatingStarterHeld = false
                updateFeedbackBar(
                    tag = "INFO",
                    detail = alreadyInStateMsg,
                    kind = FeedbackKind.INFO,
                    isProcessing = false,
                    autoReturnToReady = true
                )
                return
            }
        }

        if (!isCommandInFlight.compareAndSet(false, true)) {
            if (action == MotorAction.STARTER_RELEASE) {
                pendingStarterRelease = true
                pendingStarterReleasePod = podId
                return
            } else if (!isShutdownAction) {
                if (action == MotorAction.STARTER_PRESS) {
                    floatingStarterHeld = false
                }
                return
            }
            // Aksi shutdown darurat (IGNITION_OFF / CAR_ENGINE_STOP / CAR_KONTAK_OFF) tidak boleh dibuang saat in-flight
            isCommandInFlight.set(true)
        }
        if (action == MotorAction.STARTER_RELEASE) {
            pendingStarterRelease = false
            pendingStarterReleasePod = null
        }
        lastFloatingTapAtMs = nowMs

        val previousPod = activePod
        repo.triggerInstantActionFeedback(action)
        // Instant 0ms highlight across the floating dock
        applyPodVisualState(podId)

        updateFeedbackBar(
            tag = "PROSES",
            detail = sendingDetail,
            kind = FeedbackKind.PROCESS,
            isProcessing = true,
            autoReturnToReady = false
        )
        serviceScope.launch {
            try {
                val motor = repo.getSelectedMotorOnce()
                if (isCrankAction && motor?.isManualTransmission == true) {
                    if (action == MotorAction.STARTER_PRESS) {
                        floatingStarterHeld = false
                        pendingStarterRelease = false
                        pendingStarterReleasePod = null
                    }
                    withContext(Dispatchers.Main) {
                        applyPodVisualState(previousPod)
                        updateFeedbackBar(
                            tag = "MANUAL",
                            detail = "Transmisi Manual: pastikan Netral lewat kokpit",
                            kind = FeedbackKind.FAILURE,
                            isProcessing = false,
                            autoReturnToReady = true
                        )
                    }
                    return@launch
                }
                val targetIp = motor?.ipAddress?.takeIf { it.isNotBlank() } ?: currentSettings.activeIp
                val targetPort = motor?.port ?: currentSettings.activePort
                val netSnap = withContext(Dispatchers.IO) { repo.inspectLocalNetwork() }
                val hostTrusted = repo.isBleConnectedAndAuthed() ||
                    (targetIp.isNotBlank() && repo.isWebSocketConnectedTo(targetIp)) ||
                    netSnap.isHotspotActive ||
                    (netSnap.hasLocalLan && targetIp.isNotBlank() && repo.isGenuineSmartKeyModule(targetIp, targetPort, timeoutMs = 600))
                val result = if (hostTrusted) {
                    repo.executeAction(
                        action = action,
                        triggerHaptic = false,
                        allowMdnsFallback = true
                    )
                } else {
                    MotorCommandResult.Failure("Perangkat tidak ditemukan di jaringan ini.")
                }
                withContext(Dispatchers.Main) {
                    when (result) {
                        is MotorCommandResult.Success -> {
                            val nextPod = if (podId == HudPodId.AUX) {
                                resolvePodFromSnapshot(latestSnapshot) ?: previousPod
                            } else {
                                podId
                            }
                            applyPodVisualState(nextPod, force = true)
                            updateFeedbackBar(
                                tag = "BERHASIL",
                                detail = successDetail,
                                kind = FeedbackKind.SUCCESS,
                                isProcessing = false,
                                autoReturnToReady = true
                            )
                        }
                        is MotorCommandResult.Failure -> {
                            // Roll back visual pod highlight instantly if module could not be reached
                            applyPodVisualState(previousPod)
                            updateFeedbackBar(
                                tag = "GAGAL",
                                detail = "Perangkat terputus • pastikan Hotspot HP atau Bluetooth aktif",
                                kind = FeedbackKind.FAILURE,
                                isProcessing = false,
                                autoReturnToReady = true
                            )
                        }
                    }
                }
            } catch (_: Throwable) {
                withContext(Dispatchers.Main) {
                    applyPodVisualState(previousPod)
                    updateFeedbackBar(
                        tag = "GAGAL",
                        detail = "Gagal mengirim perintah ke perangkat",
                        kind = FeedbackKind.FAILURE,
                        isProcessing = false,
                        autoReturnToReady = true
                    )
                }
            } finally {
                isCommandInFlight.set(false)
                if (pendingStarterRelease) {
                    pendingStarterRelease = false
                    val releasePod = pendingStarterReleasePod ?: HudPodId.HIDUP
                    pendingStarterReleasePod = null
                    serviceScope.launch(Dispatchers.Main) {
                        sendFloatingCommand(
                            podId = releasePod,
                            action = MotorAction.STARTER_RELEASE,
                            sendingDetail = "Melepas starter...",
                            successDetail = "Starter dilepas"
                        )
                    }
                }
            }
        }
    }

    private fun updateFeedbackBar(
        tag: String,
        detail: String,
        kind: FeedbackKind,
        isProcessing: Boolean,
        autoReturnToReady: Boolean
    ) {
        resetStatusJob?.cancel()
        currentFeedbackTag = tag
        currentFeedbackDetail = detail
        currentFeedbackKind = kind
        currentFeedbackProcessing = isProcessing

        renderFeedbackPillColors(
            tag = tag,
            detail = detail,
            kind = kind,
            isProcessing = isProcessing,
            palette = activePalette()
        )

        feedbackContainer?.let { bar ->
            bar.animate().cancel()
            bar.alpha = 0.72f
            bar.animate()
                .alpha(1f)
                .setDuration(140L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        if (autoReturnToReady) {
            resetStatusJob = serviceScope.launch {
                delay(2800L)
                currentFeedbackTag = resolveIdleStatusTag(latestSnapshot)
                currentFeedbackDetail = ""
                currentFeedbackKind = FeedbackKind.READY
                currentFeedbackProcessing = false
                renderFeedbackPillColors(
                    tag = currentFeedbackTag,
                    detail = "",
                    kind = FeedbackKind.READY,
                    isProcessing = false,
                    palette = activePalette()
                )
            }
        }
    }

    private fun registerScreenOffReceiver() {
        if (screenOffReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                    releaseHeldStarterIfNeeded()
                    if (currentSettings.requireAppPin &&
                        currentSettings.hasAnyAppLockCredential
                    ) {
                        dismissOverlayAndStop(openAppAfter = false)
                    }
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                receiver,
                IntentFilter(Intent.ACTION_SCREEN_OFF),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            screenOffReceiver = receiver
        }
    }

    private fun unregisterScreenOffReceiver() {
        val receiver = screenOffReceiver ?: return
        screenOffReceiver = null
        runCatching { unregisterReceiver(receiver) }
    }

    private fun removeOverlayViewSafely() {
        unregisterScreenOffReceiver()
        stopHoldJob?.cancel()
        stopHoldJob = null
        isStopHeld = false
        liveSyncJob?.cancel()
        liveSyncJob = null
        settingsSyncJob?.cancel()
        settingsSyncJob = null
        rootFrame?.let { view ->
            runCatching {
                if (view.isAttachedToWindow) {
                    windowManager?.removeView(view)
                }
            }
        }
        overlayLayoutParams = null
        rootFrame = null
        hudCard = null
        feedbackContainer = null
        buttonRowContainer = null
        minimizeButton = null
        closeButton = null
        statusBadge = null
        telemetryDivider = null
        batteryBadge = null
        statusSubtext = null
        statusDot = null
        processSpinner = null
        podRefs = emptyMap()
        activePod = null
        hasStyledPods = false
        isMinimized = false
    }

    override fun onDestroy() {
        releaseHeldStarterIfNeeded()
        unregisterScreenOffReceiver()
        stopHoldJob?.cancel()
        liveSyncJob?.cancel()
        settingsSyncJob?.cancel()
        resetStatusJob?.cancel()
        pulseAnimator?.cancel()
        activeOverlayAnimator?.cancel()
        stopHoldJob = null
        liveSyncJob = null
        settingsSyncJob = null
        resetStatusJob = null
        pulseAnimator = null
        activeOverlayAnimator = null
        removeOverlayViewSafely()
        markRunningState(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "id.sarama.autora.wifimotor.ACTION_START_FLOATING"
        const val ACTION_STOP = "id.sarama.autora.wifimotor.ACTION_STOP_FLOATING"
        private const val CHANNEL_ID = "wifi_motor_floating_channel"
        private const val NOTIFICATION_ID = 4102
        private const val ENTER_ANIM_DURATION_MS = 220L
        private const val EXIT_ANIM_DURATION_MS = 170L
        private const val AUTO_STOP_GRACE_MS = 1200L
        private const val STOP_HOLD_DURATION_MS = 800L
        private val isRunningFlag = AtomicBoolean(false)
        @Volatile private var lastStartedAtMs = 0L

        val isRunning: Boolean
            get() = isRunningFlag.get()

        fun start(context: Context) {
            lastStartedAtMs = System.currentTimeMillis()
            isRunningFlag.set(true)
            val intent = Intent(context, FloatingControlService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure {
                isRunningFlag.set(false)
            }
        }

        fun stop(context: Context) {
            if (!isRunningFlag.getAndSet(false)) return
            val intent = Intent(context, FloatingControlService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
                .onFailure {
                    runCatching { context.stopService(Intent(context, FloatingControlService::class.java)) }
                }
        }

        /**
         * Automatically disables floating mode whenever the user enters the full-screen app,
         * while avoiding false stops during the immediate launch/minimize transition.
         */
        fun stopIfUserReturnedToFullApp(context: Context) {
            if (!isRunningFlag.get()) return
            if (System.currentTimeMillis() - lastStartedAtMs < AUTO_STOP_GRACE_MS) return
            stop(context)
        }
    }
}
