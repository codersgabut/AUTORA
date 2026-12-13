package com.sarama.motor.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarama.motor.data.MotorAction
import com.sarama.motor.data.VehicleMode
import com.sarama.motor.ui.theme.ChakraPetchFamily
import com.sarama.motor.ui.theme.LocalCockpitDesignTokens
import com.sarama.motor.viewmodel.WifiMotorUiState
import kotlinx.coroutines.delay


@Composable
fun ThemedCockpitUtilityDock(
    uiState: WifiMotorUiState,
    @Suppress("UNUSED_PARAMETER") onToggleRemoteFisik: () -> Unit,
    onOpenParkingSheet: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onRequestSleepMode: () -> Unit,
    onToggleFloating: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onExecuteAction: (MotorAction) -> Unit,
    onLaunchVoiceCommand: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleValetMode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = rememberGlowingCockpitPalette()
    val hasSavedParking = uiState.settings.lastParkingSpot != null
    val floatingRunning = uiState.settings.floatingServiceRunning
    val shellShape = RoundedCornerShape(22.dp)
    val hasCustomBg = uiState.settings.customBackgroundPath.isNotBlank()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .then(
                if (hasCustomBg) {
                    Modifier
                } else {
                    Modifier.border(
                        width = 1.dp,
                        color = palette.themeAccent.copy(alpha = if (palette.isDark) 0.24f else 0.18f),
                        shape = shellShape
                    )
                }
            ),
        shape = shellShape,
        color = if (hasCustomBg) Color.Transparent else palette.shellBgTop,
        shadowElevation = if (hasCustomBg || !palette.isDark) 0.dp else 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .then(
                    if (hasCustomBg) {
                        Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                    } else {
                        Modifier
                            .background(Brush.verticalGradient(listOf(palette.shellBgTop, palette.shellBgBottom)))
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                    }
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Baris 1 (Adaptif mengisi sisa ruang): Lokasi Parkir — Kiri 56% (peta), Kanan 44% (hari+tanggal lengkap, lat/long, navigasi)
            val savedSpot = uiState.settings.lastParkingSpot
            if (savedSpot != null) {
                val context = androidx.compose.ui.platform.LocalContext.current
                val mapCardShape = RoundedCornerShape(16.dp)
                val fullDayDateLabel = remember(savedSpot.savedAtMs) {
                    java.text.SimpleDateFormat("EEEE, dd MMM yyyy", java.util.Locale.forLanguageTag("id-ID"))
                        .format(java.util.Date(savedSpot.savedAtMs))
                }
                val timeOnlyLabel = remember(savedSpot.savedAtMs) {
                    java.text.SimpleDateFormat("HH:mm", java.util.Locale.forLanguageTag("id-ID"))
                        .format(java.util.Date(savedSpot.savedAtMs))
                }
                val pinLabel = remember(savedSpot.motorName, uiState.isCarMode) {
                    val trimmed = savedSpot.motorName.trim()
                    if (trimmed.isBlank() || trimmed.equals("Bikora SmartKey", ignoreCase = true)) {
                        if (uiState.isCarMode) "Autora" else "Bikora"
                    } else {
                        trimmed
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(mapCardShape)
                        .background(
                            when {
                                hasCustomBg && palette.isDark -> Color(0x7A0B121C)
                                hasCustomBg -> Color(0x9EFFFFFF)
                                else -> palette.shellBgTop.copy(alpha = 0.92f)
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = palette.neonCyan.copy(alpha = if (hasCustomBg) 0.55f else 0.40f),
                            shape = mapCardShape
                        )
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Sisi Kiri 56%: Tampilan Peta Mini Langsung (titik Bikora/Autora di tengah, tinggi adaptif)
                    ParkingInteractiveMapView(
                        latitude = savedSpot.latitude,
                        longitude = savedSpot.longitude,
                        accuracyMeters = savedSpot.accuracyMeters,
                        label = pinLabel,
                        interactive = false,
                        mapHeight = androidx.compose.ui.unit.Dp.Unspecified,
                        onTapMap = onOpenParkingSheet,
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                    )

                    // Sisi Kanan 44%: Teks mulai dari atas dengan line spacing ideal, tombol Navigasi dikunci di paling bawah mendekati card
                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .clickable(onClick = onOpenParkingSheet)
                            .padding(start = 3.dp, end = 2.dp, top = 2.dp, bottom = 0.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = fullDayDateLabel,
                                fontFamily = ChakraPetchFamily,
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Pukul $timeOnlyLabel",
                                fontSize = 9.5.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.neonCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = String.format(
                                    java.util.Locale.US,
                                    "Lat %.4f • Lon %.4f",
                                    savedSpot.latitude,
                                    savedSpot.longitude
                                ),
                                fontSize = 9.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.inkPrimary.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val navShape = RoundedCornerShape(9.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                                .clip(navShape)
                                .background(palette.neonCyan.copy(alpha = if (palette.isDark) 0.22f else 0.14f))
                                .border(1.dp, palette.neonCyan.copy(alpha = 0.65f), navShape)
                                .clickable {
                                    com.sarama.motor.network.ParkingLocationHelper.openWalkingNavigation(
                                        context = context,
                                        latitude = savedSpot.latitude,
                                        longitude = savedSpot.longitude,
                                        label = pinLabel
                                    )
                                }
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = androidx.compose.ui.res.painterResource(
                                    id = com.sarama.motor.core.designsystem.R.drawable.ic_btn_parking_pin
                                ),
                                contentDescription = "Arahkan ke Google Maps",
                                tint = palette.neonCyan,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Navigasi",
                                fontFamily = ChakraPetchFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.neonCyan,
                                maxLines = 1
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CockpitCompactUtilityCard(
                        title = "Lokasi Parkir",
                        subtitle = "Simpan Lokasi",
                        iconRes = com.sarama.motor.core.designsystem.R.drawable.ic_btn_parking_pin,
                        accent = palette.neonCyan,
                        isActive = false,
                        palette = palette,
                        isGlassMode = hasCustomBg,
                        onClick = onOpenParkingSheet,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Baris 2 (Paling bawah): Bar Suara penuh yang rapi (Tombol Melayang sudah pindah menjadi ikon di header atas)
            val voiceShape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(voiceShape)
                    .background(
                        when {
                            hasCustomBg && palette.isDark -> Color(0x7A0B121C)
                            hasCustomBg -> Color(0x9EFFFFFF)
                            else -> palette.themeAccent.copy(alpha = if (palette.isDark) 0.14f else 0.10f)
                        }
                    )
                    .border(1.dp, palette.themeAccent.copy(alpha = if (hasCustomBg) 0.65f else 0.55f), voiceShape)
                    .clickable(onClick = onLaunchVoiceCommand)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = "Suara",
                    tint = palette.themeAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Suara",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
