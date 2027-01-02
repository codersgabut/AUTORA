package id.sarama.autora.ui.components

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.ui.screens.SettingsIcons
import id.sarama.autora.ui.theme.ChakraPetchFamily
import id.sarama.autora.voice.AutoraVoiceCommandEngine
import id.sarama.autora.voice.VoiceCommandOutcome
import id.sarama.autora.voice.VoiceOutcomeCategory

private val VoiceSpeakerMutedIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "VoiceSpeakerMutedIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = addPathNodes(
                "M16.5 12c0-1.77-1.02-3.29-2.5-4.03v2.21l2.45 2.45c.03-.2.05-.41.05-.63zm2.5 0c0 .94-.2 1.82-.54 2.64l1.51 1.51C20.63 14.91 21 13.5 21 12c0-4.28-2.99-7.86-7-8.77v2.06c2.89.86 5 3.54 5 6.71zM4.27 3L3 4.27 7.73 9H3v6h4l5 5v-6.73l4.25 4.25c-.67.52-1.42.93-2.25 1.18v2.06c1.38-.31 2.63-.95 3.69-1.81L19.73 21 21 19.73l-9-9L4.27 3zM12 4L9.91 6.09 12 8.18V4z"
            ),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceCommandSheet(
    vehicleName: String,
    isCarMode: Boolean,
    isConnected: Boolean,
    isListening: Boolean,
    isSpeaking: Boolean,
    ttsEnabled: Boolean,
    rmsDb: Float,
    transcript: String,
    errorMessage: String?,
    outcome: VoiceCommandOutcome?,
    onToggleTts: () -> Unit,
    onMicTap: () -> Unit,
    onSuggestionTap: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = rememberGlowingCockpitPalette()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val suggestions = remember(isCarMode) {
        AutoraVoiceCommandEngine.suggestedPhrases(isCarMode)
    }

    val pulseScale = if (isListening || isSpeaking) {
        val inf = rememberInfiniteTransition(label = "voice_mic_pulse")
        val p by inf.animateFloat(
            initialValue = 1.0f,
            targetValue = if (isListening) 1.24f else 1.14f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isListening) 720 else 950, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "voice_mic_pulse_scale"
        )
        p
    } else {
        1.0f
    }
    val rmsBoost by animateFloatAsState(
        targetValue = if (isListening) (rmsDb / 12f).coerceIn(0f, 0.22f) else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "voice_rms_boost"
    )

    val accentColor = when {
        isListening -> palette.themeAccent
        isSpeaking -> Color(0xFF22C55E)
        outcome != null -> outcomeColor(outcome.category, palette.themeAccent)
        else -> palette.themeAccent
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.cardBg,
        contentColor = palette.inkPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ASISTEN SUARA AUTORA",
                        fontFamily = ChakraPetchFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        color = palette.inkPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$vehicleName • ${if (isCarMode) "MOBIL" else "MOTOR"} • ${if (isConnected) "TERHUBUNG" else "OFFLINE"}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isConnected) palette.themeAccent else palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (ttsEnabled) palette.themeAccent.copy(alpha = 0.16f)
                            else palette.inkMuted.copy(alpha = 0.12f)
                        )
                        .border(
                            1.dp,
                            if (ttsEnabled) palette.themeAccent.copy(alpha = 0.45f)
                            else palette.inkMuted.copy(alpha = 0.25f),
                            CircleShape
                        )
                        .clickable(onClick = onToggleTts),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (ttsEnabled) SettingsIcons.voiceReply else VoiceSpeakerMutedIcon,
                        contentDescription = if (ttsEnabled) "Matikan balasan suara" else "Aktifkan balasan suara",
                        tint = if (ttsEnabled) palette.themeAccent else palette.inkMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Animated Pulsing Microphone Button
            Box(
                modifier = Modifier.size(104.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .scale(pulseScale + rmsBoost)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = if (isListening || isSpeaking) 0.20f else 0.08f))
                )
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                        .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        .clickable(onClick = onMicTap),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSpeaking) SettingsIcons.voiceReply else SettingsIcons.voiceControl,
                        contentDescription = if (isListening) "Berhenti mendengarkan" else "Mulai bicara",
                        tint = if (palette.isDark) Color(0xFF061018) else Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val stateLabel = when {
                isListening -> "Mendengarkan…"
                isSpeaking -> "Menjawab dengan suara…"
                errorMessage != null -> "Ketuk mikrofon untuk ulangi"
                else -> "Ketuk mikrofon atau pilih contoh perintah"
            }
            Text(
                text = stateLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isListening || isSpeaking) accentColor else palette.inkMuted
            )

            // Live / last transcript
            if (transcript.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "“$transcript”",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Error note
            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Outcome Reply Card
            if (outcome != null) {
                Spacer(modifier = Modifier.height(14.dp))
                val cardAccent = outcomeColor(outcome.category, palette.themeAccent)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardAccent.copy(alpha = if (palette.isDark) 0.13f else 0.09f),
                    border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.40f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(cardAccent)
                            )
                            Text(
                                text = outcome.displayTitle,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary
                            )
                        }
                        Text(
                            text = outcome.spokenReply,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = palette.inkPrimary.copy(alpha = 0.90f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Quick Suggestion Chips
            Text(
                text = "CONTOH PERINTAH ${if (isCarMode) "MOBIL" else "MOTOR"}",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp,
                color = palette.inkMuted,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 8.dp)
            ) {
                items(suggestions) { phrase ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.themeAccent.copy(alpha = if (palette.isDark) 0.12f else 0.08f),
                        border = BorderStroke(1.dp, palette.themeAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onSuggestionTap(phrase) }
                    ) {
                        Text(
                            text = phrase,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.inkPrimary,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Perintah dasar dijalankan langsung tanpa konfirmasi. Hanya pengaturan privasi & keselamatan yang dibatasi.",
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                color = palette.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun outcomeColor(category: VoiceOutcomeCategory, themeAccent: Color): Color = when (category) {
    VoiceOutcomeCategory.SUCCESS -> Color(0xFF22C55E)
    VoiceOutcomeCategory.INFO -> themeAccent
    VoiceOutcomeCategory.NEEDS_OWNER_VERIFICATION -> Color(0xFFF59E0B)
    VoiceOutcomeCategory.PRIVACY_BLOCKED -> Color(0xFFF59E0B)
    VoiceOutcomeCategory.SAFETY_BLOCKED -> Color(0xFFEF4444)
    VoiceOutcomeCategory.UNAVAILABLE -> Color(0xFF94A3B8)
    VoiceOutcomeCategory.NOT_UNDERSTOOD -> Color(0xFF94A3B8)
}
