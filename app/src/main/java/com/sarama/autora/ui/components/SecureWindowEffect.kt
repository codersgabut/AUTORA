package com.sarama.autora.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import java.util.WeakHashMap

private object SecureWindowRegistry {
    private val counts = WeakHashMap<Window, Int>()

    @Synchronized
    fun acquire(window: Window) {
        val prev = counts[window] ?: 0
        counts[window] = prev + 1
        if (prev == 0) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    @Synchronized
    fun release(window: Window) {
        val prev = counts[window] ?: 0
        val next = (prev - 1).coerceAtLeast(0)
        if (next == 0) {
            counts.remove(window)
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            counts[window] = next
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Applies WindowManager.LayoutParams.FLAG_SECURE to both the current dialog window (if inside
 * a Compose Dialog) and the hosting Activity window while composed, using reference counting
 * so nested sensitive dialogs never clear the flag prematurely.
 */
@Composable
fun SecureScreenEffect(enabled: Boolean = true) {
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(context, view, enabled) {
        val windows = if (enabled) {
            val dialogWindow = (view.parent as? DialogWindowProvider)?.window
            val activityWindow = context.findActivity()?.window
            listOfNotNull(dialogWindow, activityWindow).distinct()
        } else {
            emptyList()
        }
        windows.forEach { SecureWindowRegistry.acquire(it) }
        onDispose {
            windows.forEach { SecureWindowRegistry.release(it) }
        }
    }
}
