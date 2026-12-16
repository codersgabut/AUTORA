package com.sarama.autora.service

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.sarama.autora.data.AccentTheme
import com.sarama.autora.ui.theme.toCarCockpitTheme
import com.sarama.autora.ui.theme.toMotorCockpitTheme
import kotlin.math.abs

internal enum class HudPodId {
    HIDUP, MATI, KONTAK, AUX
}

internal data class HudPodRefs(
    val id: HudPodId,
    val container: LinearLayout,
    val edgeBar: View,
    val iconCircle: FrameLayout,
    val iconView: ImageView,
    val labelView: TextView,
    val subtitleView: TextView
)

internal data class FloatingMaterialPalette(
    val isDark: Boolean,
    val surfaceContainer: Int,
    val surfaceContainerHigh: Int,
    val surfaceContainerHighest: Int,
    val cardBorder: Int,
    val onSurface: Int,
    val onSurfaceVariant: Int,
    val outlineVariant: Int,
    val primary: Int,
    val onPrimary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val errorContainer: Int,
    val onErrorContainer: Int,
    val readyAccent: Int,
    val infoAccent: Int,
    val warningAccent: Int,
    val dangerAccent: Int,
    val activeStartBg: Int,
    val activeStartInk: Int,
    val activeStopBg: Int,
    val activeStopInk: Int,
    val activeKontakBg: Int,
    val activeKontakInk: Int
)

internal fun resolveFloatingMaterialPalette(
    context: Context,
    darkTheme: Boolean,
    accentTheme: AccentTheme,
    isCarMode: Boolean = false,
    motorTheme: com.sarama.autora.ui.theme.MotorCockpitTheme = accentTheme.toMotorCockpitTheme(),
    carTheme: com.sarama.autora.ui.theme.CarCockpitTheme = accentTheme.toCarCockpitTheme()
): FloatingMaterialPalette {
    val scheme = com.sarama.autora.ui.theme.resolveCockpitColorScheme(
        isCarMode = isCarMode,
        darkTheme = darkTheme,
        motorTheme = motorTheme,
        carTheme = carTheme
    )
    fun androidx.compose.ui.graphics.Color.toArgbInt(): Int =
        Color.argb(
            (alpha * 255f).toInt().coerceIn(0, 255),
            (red * 255f).toInt().coerceIn(0, 255),
            (green * 255f).toInt().coerceIn(0, 255),
            (blue * 255f).toInt().coerceIn(0, 255)
        )

    val frostedCardBg = if (darkTheme) {
        Color.argb(244, 20, 25, 32)
    } else {
        withAlpha(scheme.surfaceContainer.toArgbInt(), 246)
    }
    val cardBorder = if (darkTheme) {
        Color.argb(46, 255, 255, 255)
    } else {
        withAlpha(scheme.outlineVariant.toArgbInt(), 180)
    }
    val emeraldGlow = Color.parseColor(if (darkTheme) "#34D399" else "#059669")
    val emeraldOnGlow = Color.parseColor(if (darkTheme) "#052E1E" else "#FFFFFF")
    val crimsonAccent = Color.parseColor(if (darkTheme) "#F87171" else "#DC2626")

    return FloatingMaterialPalette(
        isDark = darkTheme,
        surfaceContainer = frostedCardBg,
        surfaceContainerHigh = if (darkTheme) Color.argb(210, 36, 43, 53) else scheme.surfaceContainerHigh.toArgbInt(),
        surfaceContainerHighest = if (darkTheme) Color.argb(225, 48, 56, 68) else scheme.surfaceContainerHighest.toArgbInt(),
        cardBorder = cardBorder,
        onSurface = if (darkTheme) Color.parseColor("#F1F5F9") else scheme.onSurface.toArgbInt(),
        onSurfaceVariant = if (darkTheme) Color.parseColor("#94A3B8") else scheme.onSurfaceVariant.toArgbInt(),
        outlineVariant = withAlpha(scheme.outlineVariant.toArgbInt(), if (darkTheme) 140 else 185),
        primary = scheme.primary.toArgbInt(),
        onPrimary = scheme.onPrimary.toArgbInt(),
        primaryContainer = scheme.primaryContainer.toArgbInt(),
        onPrimaryContainer = scheme.onPrimaryContainer.toArgbInt(),
        secondaryContainer = scheme.secondaryContainer.toArgbInt(),
        onSecondaryContainer = scheme.onSecondaryContainer.toArgbInt(),
        errorContainer = scheme.errorContainer.toArgbInt(),
        onErrorContainer = scheme.onErrorContainer.toArgbInt(),
        readyAccent = emeraldGlow,
        infoAccent = scheme.primary.toArgbInt(),
        warningAccent = Color.parseColor(if (darkTheme) "#FBBF24" else "#B45309"),
        dangerAccent = crimsonAccent,
        activeStartBg = emeraldGlow,
        activeStartInk = emeraldOnGlow,
        activeStopBg = Color.argb(if (darkTheme) 84 else 42, 239, 68, 68),
        activeStopInk = if (darkTheme) Color.parseColor("#FCA5A5") else Color.parseColor("#B91C1C"),
        activeKontakBg = emeraldGlow,
        activeKontakInk = emeraldOnGlow
    )
}

internal fun Context.dp(value: Int): Int = dpFloat(value.toFloat()).toInt()

internal fun Context.dpFloat(value: Float): Float = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP,
    value,
    resources.displayMetrics
)

internal fun withAlpha(color: Int, alpha: Int): Int {
    return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}

internal fun buildM3RoundedDrawable(
    fillColor: Int,
    strokeColor: Int = Color.TRANSPARENT,
    strokeWidthPx: Int = 0,
    cornerRadiusPx: Float
): GradientDrawable {
    return GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = cornerRadiusPx
        setColor(fillColor)
        if (strokeWidthPx > 0 && strokeColor != Color.TRANSPARENT) {
            setStroke(strokeWidthPx, strokeColor)
        }
    }
}

internal fun Context.createMaterialYouPod(
    id: HudPodId,
    label: String,
    subtitle: String = "",
    iconRes: Int,
    weight: Float,
    marginEndDp: Int,
    onClick: () -> Unit
): HudPodRefs {
    val edgeBar = View(this).apply {
        visibility = View.GONE
    }

    val iconView = ImageView(this).apply {
        setImageResource(iconRes)
        layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
    }

    // Full-pill tactile icon capsule (matches OEM cockpit dock)
    val iconCircle = FrameLayout(this).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(46)
        ).apply {
            bottomMargin = dp(6)
        }
        addView(iconView)
    }

    val labelView = TextView(this).apply {
        text = label
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.03f
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
    }

    val subtitleView = TextView(this).apply {
        text = subtitle
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
        maxLines = 1
        visibility = if (subtitle.isBlank()) View.INVISIBLE else View.VISIBLE
    }

    val container = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(2), dp(2), dp(2), dp(2))
        elevation = 0f
        layoutParams = LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            weight
        ).apply {
            marginEnd = dp(marginEndDp)
        }
        addView(edgeBar)
        addView(iconCircle)
        addView(labelView)
        addView(subtitleView)
        contentDescription = if (subtitle.isBlank()) label else "$label ($subtitle)"

        setOnClickListener { pod ->
            runCatching { pod.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
            animateTapPop(pod)
            onClick()
        }
    }

    return HudPodRefs(
        id = id,
        container = container,
        edgeBar = edgeBar,
        iconCircle = iconCircle,
        iconView = iconView,
        labelView = labelView,
        subtitleView = subtitleView
    )
}

/**
 * OEM Frosted Cockpit pill styling:
 * - Active KONTAK / STARTER lights up with vivid emerald glow pill + dark icon contrast
 * - MATIKAN carries a subtle crimson safety border (intensifies when held)
 * - Inactive pods use frosted dark glass with subtle 1dp hairline border
 */
internal fun Context.applyPodVisualStateToRefs(
    podRefs: Map<HudPodId, HudPodRefs>,
    selected: HudPodId?,
    palette: FloatingMaterialPalette,
    isIgnitionOn: Boolean = false,
    isStopHeld: Boolean = false
) {
    val pillRadius = dpFloat(23f)
    val hairlinePx = dp(1).coerceAtLeast(1)
    val emphasisStrokePx = dp(2).coerceAtLeast(2)

    podRefs.values.forEach { pod ->
        pod.container.background = null
        val isActive = pod.id == selected

        when (pod.id) {
            HudPodId.HIDUP -> {
                if (isActive) {
                    pod.iconCircle.background = buildM3RoundedDrawable(
                        fillColor = palette.activeStartBg,
                        strokeColor = withAlpha(Color.WHITE, 90),
                        strokeWidthPx = hairlinePx,
                        cornerRadiusPx = pillRadius
                    )
                    pod.iconView.setColorFilter(palette.activeStartInk)
                    pod.labelView.setTextColor(palette.readyAccent)
                } else {
                    pod.iconCircle.background = buildM3RoundedDrawable(
                        fillColor = if (palette.isDark) Color.argb(85, 16, 85, 58) else withAlpha(palette.readyAccent, 28),
                        strokeColor = withAlpha(palette.readyAccent, if (palette.isDark) 110 else 130),
                        strokeWidthPx = hairlinePx,
                        cornerRadiusPx = pillRadius
                    )
                    pod.iconView.setColorFilter(palette.readyAccent)
                    pod.labelView.setTextColor(palette.onSurface)
                }
            }

            HudPodId.MATI -> {
                val strokeW = if (isStopHeld) emphasisStrokePx else hairlinePx
                val strokeAlpha = when {
                    isStopHeld -> 255
                    isIgnitionOn -> 190
                    else -> 95
                }
                val fillColor = when {
                    isStopHeld -> withAlpha(palette.dangerAccent, if (palette.isDark) 115 else 65)
                    isActive -> palette.activeStopBg
                    else -> if (palette.isDark) Color.argb(72, 127, 29, 29) else withAlpha(palette.dangerAccent, 24)
                }
                pod.iconCircle.background = buildM3RoundedDrawable(
                    fillColor = fillColor,
                    strokeColor = withAlpha(palette.dangerAccent, strokeAlpha),
                    strokeWidthPx = strokeW,
                    cornerRadiusPx = pillRadius
                )
                pod.iconView.setColorFilter(if (isStopHeld) Color.WHITE else palette.dangerAccent)
                pod.labelView.setTextColor(if (isStopHeld) palette.dangerAccent else palette.onSurface)
            }

            HudPodId.KONTAK -> {
                val kontakLit = isActive || isIgnitionOn
                if (kontakLit) {
                    pod.iconCircle.background = buildM3RoundedDrawable(
                        fillColor = palette.activeKontakBg,
                        strokeColor = withAlpha(Color.WHITE, 110),
                        strokeWidthPx = hairlinePx,
                        cornerRadiusPx = pillRadius
                    )
                    pod.iconView.setColorFilter(palette.activeKontakInk)
                    pod.labelView.setTextColor(palette.onSurface)
                } else {
                    pod.iconCircle.background = buildM3RoundedDrawable(
                        fillColor = palette.surfaceContainerHigh,
                        strokeColor = palette.cardBorder,
                        strokeWidthPx = hairlinePx,
                        cornerRadiusPx = pillRadius
                    )
                    pod.iconView.setColorFilter(palette.onSurface)
                    pod.labelView.setTextColor(palette.onSurface)
                }
            }

            HudPodId.AUX -> {
                if (isActive) {
                    pod.iconCircle.background = buildM3RoundedDrawable(
                        fillColor = palette.primaryContainer,
                        strokeColor = withAlpha(palette.primary, 150),
                        strokeWidthPx = hairlinePx,
                        cornerRadiusPx = pillRadius
                    )
                    pod.iconView.setColorFilter(palette.onPrimaryContainer)
                    pod.labelView.setTextColor(palette.onSurface)
                } else {
                    pod.iconCircle.background = buildM3RoundedDrawable(
                        fillColor = palette.surfaceContainerHigh,
                        strokeColor = palette.cardBorder,
                        strokeWidthPx = hairlinePx,
                        cornerRadiusPx = pillRadius
                    )
                    pod.iconView.setColorFilter(palette.onSurface)
                    pod.labelView.setTextColor(palette.onSurface)
                }
            }
        }
        pod.subtitleView.setTextColor(palette.onSurfaceVariant)
    }
}

internal fun animateTapPop(view: View) {
    view.animate().cancel()
    view.scaleX = 0.93f
    view.scaleY = 0.93f
    view.animate()
        .scaleX(1f)
        .scaleY(1f)
        .setDuration(150L)
        .setInterpolator(OvershootInterpolator(1.35f))
        .start()
}

internal fun createDotPulseAnimator(dot: View): ObjectAnimator {
    return ObjectAnimator.ofFloat(dot, View.ALPHA, 1f, 0.35f).apply {
        duration = 1100L
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
        start()
    }
}

internal fun createOverlayEnterAnimator(target: View, durationMs: Long): AnimatorSet {
    target.visibility = View.VISIBLE
    target.isEnabled = true

    val alphaAnim = ObjectAnimator.ofFloat(target, View.ALPHA, target.alpha, 1f).apply {
        duration = durationMs
        interpolator = DecelerateInterpolator(1.8f)
    }
    val scaleXAnim = ObjectAnimator.ofFloat(target, View.SCALE_X, target.scaleX, 1f).apply {
        duration = durationMs
        interpolator = DecelerateInterpolator(1.6f)
    }
    val scaleYAnim = ObjectAnimator.ofFloat(target, View.SCALE_Y, target.scaleY, 1f).apply {
        duration = durationMs
        interpolator = OvershootInterpolator(1.08f)
    }
    val translateYAnim = ObjectAnimator.ofFloat(target, View.TRANSLATION_Y, target.translationY, 0f).apply {
        duration = durationMs
        interpolator = DecelerateInterpolator(1.8f)
    }

    return AnimatorSet().apply {
        playTogether(alphaAnim, scaleXAnim, scaleYAnim, translateYAnim)
        start()
    }
}

internal fun Context.createOverlayExitAnimator(
    target: View,
    durationMs: Long,
    isDismissingProvider: () -> Boolean,
    onCompleted: () -> Unit
): AnimatorSet {
    val alphaAnim = ObjectAnimator.ofFloat(target, View.ALPHA, target.alpha, 0f)
    val scaleYAnim = ObjectAnimator.ofFloat(target, View.SCALE_Y, target.scaleY, 0.88f)
    val translateYAnim = ObjectAnimator.ofFloat(target, View.TRANSLATION_Y, target.translationY, -dp(10).toFloat())

    return AnimatorSet().apply {
        duration = durationMs
        interpolator = AccelerateInterpolator(1.6f)
        playTogether(alphaAnim, scaleYAnim, translateYAnim)
        addListener(object : AnimatorListenerAdapter() {
            private var cancelled = false

            override fun onAnimationCancel(animation: Animator) {
                cancelled = true
            }

            override fun onAnimationEnd(animation: Animator) {
                if (cancelled || !isDismissingProvider()) return
                onCompleted()
            }
        })
        start()
    }
}

/**
 * Keeps the HUD dock locked edge-to-edge horizontally (x = 0) while allowing gentle vertical
 * adjustment along the screen height if the user drags the feedback bar up or down.
 */
internal fun Context.attachVerticalSlideListener(
    handleView: View,
    wm: WindowManager,
    root: View,
    params: WindowManager.LayoutParams,
    isDismissingProvider: () -> Boolean
) {
    var initialY = 0
    var touchY = 0f
    var moved = false

    handleView.setOnTouchListener { view, event ->
        if (isDismissingProvider()) return@setOnTouchListener true
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                initialY = params.y
                touchY = event.rawY
                moved = false
                true
            }
            MotionEvent.ACTION_MOVE -> {
                val dy = (event.rawY - touchY).toInt()
                if (abs(dy) > dp(4)) {
                    moved = true
                    val maxY = (resources.displayMetrics.heightPixels - dp(150)).coerceAtLeast(dp(48))
                    params.x = 0
                    params.y = (initialY + dy).coerceIn(dp(24), maxY)
                    runCatching { wm.updateViewLayout(root, params) }
                }
                true
            }
            MotionEvent.ACTION_UP -> {
                if (!moved) {
                    view.performClick()
                }
                true
            }
            else -> true
        }
    }
}
