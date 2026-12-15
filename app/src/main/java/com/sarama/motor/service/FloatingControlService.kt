package com.sarama.motor.service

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
import com.sarama.motor.MainActivity
import com.sarama.motor.R
import com.sarama.motor.WifiMotorApp
import com.sarama.motor.data.AppSettings
import com.sarama.motor.data.LiveMotorButtonSnapshot
import com.sarama.motor.data.MotorAction
import com.sarama.motor.network.MotorCommandResult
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
    private var rootFrame: FrameLayout? = null
    private var hudCard: LinearLayout? = null
    private var feedbackContainer: LinearLayout? = null
    private var closeButton: TextView? = null
    private var statusBadge: TextView? = null
    private var statusSubtext: TextView? = null
    private var statusDot: View? = null
    private var processSpinner: ProgressBar? = null
    private var podRefs: Map<HudPodId, HudPodRefs> = emptyMap()
    private var activePod: HudPodId? = null
    private var hasStyledPods = false
    private var liveSyncJob: Job? = null
    private var settingsSyncJob: Job? = null
    private var isDismissing = false
    private var activeOverlayAnimator: Animator? = null
    private var pulseAnimator: ObjectAnimator? = null
    private var resetStatusJob: Job? = null
    private var currentPalette: FloatingMaterialPalette? = null
    private var currentSettings: AppSettings = AppSettings()
    private var currentSelectedMotor: com.sarama.motor.data.MotorEntity? = null
    private var currentFeedbackTag: String = "SIAP"
    private var currentFeedbackDetail: String = "BIKORA • Ketuk kontrol motor"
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
                applyPodVisualState(resolvePodFromSnapshot(snapshot))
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
            .setSmallIcon(com.sarama.motor.core.designsystem.R.drawable.ic_motor_notif)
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

    private fun showOverlayControl(palette: FloatingMaterialPalette) {
        currentPalette = palette
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        // Responsive horizontal Material You dock (capped at 520dp for tablets/foldables)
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
            y = dp(48)
        }

        val root = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
            clipChildren = false
            clipToPadding = false
            setPadding(dp(12), dp(6), dp(12), dp(12))
        }

        // Material You Tonal Surface Container Card (28dp radius, tonal elevation)
        val panel = LinearLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            elevation = dpFloat(4f)
            clipChildren = false
            clipToPadding = false
        }

        val topRow = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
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
            minimumHeight = dp(38)
            setPadding(dp(12), dp(7), dp(12), dp(7))
        }
        feedbackContainer = statusPill

        val pulseDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply {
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
            text = "SIAP"
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.04f
            setTextColor(palette.readyAccent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, 0, dp(7), 0)
            maxLines = 1
        }
        statusBadge = statusTag

        val statusDetail = TextView(this).apply {
            text = "BIKORA • Ketuk kontrol motor"
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.onSurface)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        statusSubtext = statusDetail

        statusPill.addView(pulseDot)
        statusPill.addView(spinner)
        statusPill.addView(statusTag)
        statusPill.addView(statusDetail)

        // Material You Tonal Circular Close Button
        val closeBtn = TextView(this).apply {
            text = "✕"
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.onErrorContainer)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            contentDescription = "Tutup mode melayang dan masuk ke aplikasi penuh"
            setOnClickListener { view ->
                runCatching { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
                animateTapPop(view)
                dismissOverlayAndStop(openAppAfter = true)
            }
        }
        closeButton = closeBtn

        topRow.addView(statusPill)
        topRow.addView(closeBtn)
        panel.addView(topRow)

        // Full-Width Material You Tonal Action Pods: HIDUP | MATI | KONTAK
        val buttonRow = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }

        val isCarInit = isCarModeActive()
        val hidupPod = createMaterialYouPod(
            id = HudPodId.HIDUP,
            label = "STARTER",
            iconRes = com.sarama.motor.core.designsystem.R.drawable.ic_hud_start,
            weight = 1.05f,
            marginEndDp = 8
        ) {}
        floatingStarterHeld = false
        hidupPod.container.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(70L).start()
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                    floatingStarterHeld = true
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
            iconRes = com.sarama.motor.core.designsystem.R.drawable.ic_hud_power_off,
            weight = 1f,
            marginEndDp = 8
        ) {
            val isCar = isCarModeActive()
            val vCap = if (isCar) "Mobil" else "Motor"
            sendFloatingCommand(
                podId = HudPodId.MATI,
                action = if (isCar) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF,
                sendingDetail = "Mematikan mesin & kontak...",
                successDetail = "$vCap dimatikan"
            )
        }

        val kontakPod = createMaterialYouPod(
            id = HudPodId.KONTAK,
            label = "KONTAK",
            iconRes = com.sarama.motor.core.designsystem.R.drawable.ic_hud_key,
            weight = 1.05f,
            marginEndDp = 0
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

        podRefs = mapOf(
            HudPodId.HIDUP to hidupPod,
            HudPodId.MATI to matiPod,
            HudPodId.KONTAK to kontakPod
        )

        buttonRow.addView(hidupPod.container)
        buttonRow.addView(matiPod.container)
        buttonRow.addView(kontakPod.container)

        panel.addView(buttonRow)
        root.addView(panel)

        hudCard = panel
        rootFrame = root
        isDismissing = false

        currentFeedbackTag = "SIAP"
        currentFeedbackDetail = "BIKORA • Ketuk kontrol motor"
        currentFeedbackKind = FeedbackKind.READY
        currentFeedbackProcessing = false

        refreshOverlayTheme()

        // Apply initial synced state from repository snapshot immediately
        val initialSnapshot = (application as WifiMotorApp).repository.liveSnapshot.value
        applyPodVisualState(resolvePodFromSnapshot(initialSnapshot), force = true)

        // Allow smooth vertical-only positioning on the feedback strip while staying locked full-width left-to-right
        attachVerticalSlideListener(statusPill, wm, root, params) { isDismissing }

        panel.alpha = 0f
        panel.scaleX = 0.96f
        panel.scaleY = 0.90f
        panel.translationY = -dp(12).toFloat()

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
        hudCard?.background = buildM3RoundedDrawable(
            fillColor = palette.surfaceContainer,
            cornerRadiusPx = dpFloat(28f)
        )
        closeButton?.apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(palette.errorContainer)
            }
            setTextColor(palette.onErrorContainer)
        }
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
        val (pillBg, tagColor, detailColor) = when (kind) {
            FeedbackKind.READY -> Triple(palette.surfaceContainerHigh, palette.readyAccent, palette.onSurface)
            FeedbackKind.INFO -> Triple(palette.secondaryContainer, palette.onSecondaryContainer, palette.onSecondaryContainer)
            FeedbackKind.PROCESS -> Triple(palette.primaryContainer, palette.onPrimaryContainer, palette.onPrimaryContainer)
            FeedbackKind.SUCCESS -> Triple(palette.activeStartBg, palette.activeStartInk, palette.activeStartInk)
            FeedbackKind.FAILURE -> Triple(palette.errorContainer, palette.onErrorContainer, palette.onErrorContainer)
        }

        statusDot?.visibility = if (isProcessing) View.GONE else View.VISIBLE
        (statusDot?.background as? GradientDrawable)?.setColor(tagColor)
        processSpinner?.visibility = if (isProcessing) View.VISIBLE else View.GONE
        processSpinner?.indeterminateTintList = ColorStateList.valueOf(tagColor)

        feedbackContainer?.background = buildM3RoundedDrawable(
            fillColor = pillBg,
            cornerRadiusPx = dpFloat(999f)
        )
        statusBadge?.apply {
            text = tag
            setTextColor(tagColor)
        }
        statusSubtext?.apply {
            text = detail
            setTextColor(detailColor)
        }
    }

    private fun applyPodVisualState(selected: HudPodId?, force: Boolean = false) {
        if (!force && hasStyledPods && selected == activePod) return
        activePod = selected
        hasStyledPods = true
        applyPodVisualStateToRefs(podRefs, selected, activePalette())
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

    private fun isCarModeActive(settings: AppSettings = currentSettings): Boolean {
        val repo = (application as WifiMotorApp).repository
        return com.sarama.motor.data.VehicleMode.resolveEffective(
            preferred = settings.vehicleMode,
            motor = currentSelectedMotor,
            liveVehicleType = repo.liveSnapshot.value.detectedVehicleType,
            deviceSerialFallback = settings.deviceSerial
        ) == com.sarama.motor.data.VehicleMode.CAR
    }

    private fun sendFloatingCommand(
        podId: HudPodId,
        action: MotorAction,
        sendingDetail: String,
        successDetail: String
    ) {
        if (isDismissing) return
        val vName = if (isCarModeActive()) "mobil" else "motor"
        val isStartOrIgnition = action.isEngineStartAction ||
            action == MotorAction.STARTER_PRESS ||
            action == MotorAction.IGNITION_ON ||
            action == MotorAction.CAR_KONTAK_ON
        val isShutdownAction = action == MotorAction.IGNITION_OFF ||
            action == MotorAction.CAR_ENGINE_STOP ||
            action == MotorAction.CAR_KONTAK_OFF ||
            action == MotorAction.STARTER_RELEASE
        if (currentSettings.fingerprintMotorControlEnabled && isStartOrIgnition) {
            if (action == MotorAction.STARTER_PRESS) floatingStarterHeld = false
            updateFeedbackBar(
                tag = "SIDIK JARI",
                detail = "Nyalakan $vName lewat Sidik Jari di aplikasi",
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
        val appLockEnforced = currentSettings.requireAppPin && currentSettings.hasAnyAppLockCredential
        if (appLockEnforced && !isShutdownAction) {
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            if (km?.isKeyguardLocked == true) {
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
        if (action != MotorAction.STARTER_RELEASE &&
            (isCommandInFlight.get() || (nowMs - lastFloatingTapAtMs) < 650L)
        ) {
            if (action == MotorAction.STARTER_PRESS) floatingStarterHeld = false
            return
        }

        val repo = (application as WifiMotorApp).repository
        val prevSnap = repo.liveSnapshot.value
        if (action == MotorAction.STARTER_PRESS && !prevSnap.ignitionOn) {
            floatingStarterHeld = false
            updateFeedbackBar(
                tag = "KONTAK OFF",
                detail = "Nyalakan KONTAK dulu sebelum Starter",
                kind = FeedbackKind.FAILURE,
                isProcessing = false,
                autoReturnToReady = true
            )
            return
        }
        val activeIp = currentSelectedMotor?.ipAddress?.takeIf { it.isNotBlank() } ?: currentSettings.activeIp
        val isSnapLive = prevSnap.updatedAtMs > 0L && (
            (activeIp.isNotBlank() && repo.isWebSocketConnectedTo(activeIp)) ||
                (nowMs - prevSnap.updatedAtMs) < 10_000L
            )
        if (isSnapLive && action != MotorAction.STARTER_RELEASE) {
            val alreadyInStateMsg = when (podId) {
                HudPodId.HIDUP -> if (prevSnap.ignitionOn && !prevSnap.lockModeAman && prevSnap.engineStartedInCycle) {
                    "Mesin $vName sudah hidup"
                } else null
                // Never block MATI optimistically so emergency shutoff always transmits even if vehicle was started via key/RF
                HudPodId.MATI -> null
                HudPodId.KONTAK -> if (prevSnap.ignitionOn && !prevSnap.lockModeAman) {
                    "Kontak $vName sudah ON"
                } else null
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
            } else if (action == MotorAction.STARTER_PRESS) {
                floatingStarterHeld = false
            }
            return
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
                            applyPodVisualState(podId)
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
                delay(3200L)
                currentFeedbackTag = "SIAP"
                currentFeedbackDetail = "Terakhir: $detail"
                currentFeedbackKind = FeedbackKind.READY
                currentFeedbackProcessing = false
                renderFeedbackPillColors(
                    tag = currentFeedbackTag,
                    detail = currentFeedbackDetail,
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
                if (intent?.action == Intent.ACTION_SCREEN_OFF &&
                    currentSettings.requireAppPin &&
                    currentSettings.hasAnyAppLockCredential
                ) {
                    dismissOverlayAndStop(openAppAfter = false)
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
        rootFrame = null
        hudCard = null
        feedbackContainer = null
        closeButton = null
        statusBadge = null
        statusSubtext = null
        statusDot = null
        processSpinner = null
        podRefs = emptyMap()
        activePod = null
        hasStyledPods = false
    }

    override fun onDestroy() {
        releaseHeldStarterIfNeeded()
        unregisterScreenOffReceiver()
        liveSyncJob?.cancel()
        settingsSyncJob?.cancel()
        resetStatusJob?.cancel()
        pulseAnimator?.cancel()
        activeOverlayAnimator?.cancel()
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
        const val ACTION_START = "com.sarama.motor.wifimotor.ACTION_START_FLOATING"
        const val ACTION_STOP = "com.sarama.motor.wifimotor.ACTION_STOP_FLOATING"
        private const val CHANNEL_ID = "wifi_motor_floating_channel"
        private const val NOTIFICATION_ID = 4102
        private const val ENTER_ANIM_DURATION_MS = 220L
        private const val EXIT_ANIM_DURATION_MS = 170L
        private const val AUTO_STOP_GRACE_MS = 1200L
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
