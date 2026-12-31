package id.sarama.autora.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.network.StandTest
import id.sarama.autora.ui.theme.ChakraPetchFamily
import id.sarama.autora.ui.theme.JetBrainsMonoFamily
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import id.sarama.autora.viewmodel.WarmUpTimerState

@Composable
internal fun VibrationAlertBanner(
    message: String,
    onLockAman: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = isCockpitDarkTheme()
    val alertAccent = MaterialTheme.colorScheme.error
    val infiniteTransition = rememberInfiniteTransition(label = "vibration_alert_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.40f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vibration_border_alpha"
    )
    val iconScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vibration_icon_scale"
    )

    val cardShape = RoundedCornerShape(24.dp)
    val bgBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(Color(0xF5210D14), Color(0xF8130A10))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFAFFF5F5), Color(0xFAFFECEE))
        )
    }
    val titleColor = if (isDark) Color(0xFFFFB4AB) else Color(0xFF93000A)
    val bodyColor = if (isDark) Color(0xFFE6D5D7) else Color(0xFF4A2529)

    Surface(
        color = Color.Transparent,
        shape = cardShape,
        border = BorderStroke(
            width = 1.35.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    alertAccent.copy(alpha = pulseAlpha),
                    alertAccent.copy(alpha = pulseAlpha * 0.35f)
                )
            )
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("banner_alarm_vibration_alert")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .scale(iconScale)
                        .clip(CircleShape)
                        .background(alertAccent.copy(alpha = if (isDark) 0.22f else 0.14f))
                        .border(1.dp, alertAccent.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = "Peringatan Mode Aman",
                        tint = alertAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "PERINGATAN MODE AMAN!",
                    fontFamily = ChakraPetchFamily,
                    style = MaterialTheme.typography.titleSmall,
                    color = titleColor,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = bodyColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onLockAman,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = alertAccent,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("btn_alert_silence_alarm")
                ) {
                    Text(
                        text = "Kunci Aman",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("btn_alert_dismiss")
                ) {
                    Text(
                        text = "Tutup",
                        color = titleColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/** Motor hanya mati sendiri setelah pemanasan bila standar samping terbukti mematikan mesin (Uji Standar Samping). */
internal fun warmUpEndHint(isCar: Boolean, standTest: StandTest?): String = when {
    isCar -> "Mesin mati otomatis saat waktu selesai."
    standTest == StandTest.PASSED ->
        "Turunkan standar samping agar mesin mati saat waktu selesai. Di standar tengah, mesin tetap menyala."
    standTest == null ->
        "Periksa mesin saat waktu selesai, dan batalkan timer sebelum berkendara."
    else ->
        "Uji Standar Samping belum lulus, jadi mesin mungkin tetap menyala setelah waktu selesai. " +
            "Lakukan ujinya di Setelan → Perangkat → Mesin Mati Otomatis."
}

internal fun warmUpCardHint(isCar: Boolean, standTest: StandTest?): String = when {
    isCar -> "Mesin mati otomatis saat waktu selesai"
    standTest == StandTest.PASSED -> "Mesin mati saat waktu selesai bila standar samping turun"
    else -> "Periksa mesin saat waktu selesai. Batalkan timer sebelum berkendara."
}

@Composable
internal fun ActiveWarmUpCard(
    warmUpState: WarmUpTimerState,
    endHint: String,
    onExtendWarmUp: () -> Unit,
    onStopAndKill: () -> Unit,
    onCancelKeepRunning: () -> Unit,
    onMinimize: (() -> Unit)? = null
) {
    val isDark = isCockpitDarkTheme()
    val accent = MaterialTheme.colorScheme.primary
    val secondaryAccent = MaterialTheme.colorScheme.tertiary

    val infiniteTransition = rememberInfiniteTransition(label = "warmup_premium_pulse")
    val beaconScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "warmup_beacon_scale"
    )
    val borderGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "warmup_border_glow"
    )
    val smoothProgress by animateFloatAsState(
        targetValue = warmUpState.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "warmup_smooth_progress"
    )

    val cardShape = RoundedCornerShape(26.dp)
    val bgBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(Color(0xF50E1B2B), Color(0xF809121E))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFAFFFFFF), Color(0xFAF0F6FD))
        )
    }
    val inkPrimary = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val inkMuted = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)

    Surface(
        shape = cardShape,
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.25.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    accent.copy(alpha = borderGlowAlpha),
                    accent.copy(alpha = 0.16f)
                )
            )
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_warmup_timer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row: pulsing status badge + title + optional circular minimize button
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = if (onMinimize != null) 36.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = if (isDark) 0.18f else 0.12f))
                            .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .scale(beaconScale)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = "PEMANASAN MESIN",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp,
                            color = inkPrimary,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
                if (onMinimize != null) {
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(inkMuted.copy(alpha = if (isDark) 0.14f else 0.10f))
                            .testTag("btn_warmup_minimize")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Sembunyikan popup",
                            tint = inkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Hero Countdown Display
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = warmUpState.formattedRemaining,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                    color = accent,
                    modifier = Modifier.testTag("text_warmup_countdown")
                )
                Text(
                    text = endHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = inkMuted,
                    textAlign = TextAlign.Center
                )
            }

            // Custom Smooth Luminous Progress Track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent.copy(alpha = if (isDark) 0.16f else 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = smoothProgress.coerceAtLeast(0.02f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(accent, secondaryAccent)
                            )
                        )
                )
            }

            // Primary Action Row: +1 Mnt & Matikan Mesin
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onExtendWarmUp,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(0.85f)
                        .height(46.dp)
                        .testTag("btn_warmup_extend")
                ) {
                    Text(
                        text = "+1 Menit",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onStopAndKill,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(46.dp)
                        .testTag("btn_warmup_stop_kill")
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Matikan Mesin",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }

            // Secondary Ghost Action: Cancel timer but keep engine running
            OutlinedButton(
                onClick = onCancelKeepRunning,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("btn_warmup_cancel_keep")
            ) {
                Text(
                    text = "Lanjut Tanpa Timer",
                    fontWeight = FontWeight.SemiBold,
                    color = inkPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
    }
}
