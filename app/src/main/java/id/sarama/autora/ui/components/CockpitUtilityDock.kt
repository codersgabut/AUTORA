package id.sarama.autora.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.ui.theme.CarCockpitTheme
import id.sarama.autora.ui.theme.ChakraPetchFamily
import id.sarama.autora.ui.theme.LocalCockpitDesignTokens
import id.sarama.autora.viewmodel.WifiMotorUiState


@Composable
fun ThemedCockpitUtilityDock(
    uiState: WifiMotorUiState,
    onOpenParkingSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalCockpitDesignTokens.current
    val palette = rememberGlowingCockpitPalette()
    val isCar = uiState.isCarMode
    val carTheme = if (isCar) tokens.carTheme else null
    val dockAccent = if (isCar) palette.themeAccent else palette.neonCyan
    val isCarArmorDock = carTheme == CarCockpitTheme.GT_GRAND_TOURER || carTheme == CarCockpitTheme.DAYLIGHT_CRYSTAL
    val isCopperArmorDock = carTheme == CarCockpitTheme.GT_GRAND_TOURER
    val isChampagneDock = carTheme == CarCockpitTheme.EXECUTIVE_CHAMPAGNE
    val shellShape: Shape = when (carTheme) {
        CarCockpitTheme.EXECUTIVE_CHAMPAGNE -> RoundedCornerShape(18.dp)
        CarCockpitTheme.GT_GRAND_TOURER,
        CarCockpitTheme.DAYLIGHT_CRYSTAL -> RoundedCornerShape(14.dp)
        else -> RoundedCornerShape(22.dp)
    }
    val navShape: Shape = when (carTheme) {
        CarCockpitTheme.EXECUTIVE_CHAMPAGNE,
        CarCockpitTheme.GT_GRAND_TOURER,
        CarCockpitTheme.DAYLIGHT_CRYSTAL -> RoundedCornerShape(8.dp)
        else -> RoundedCornerShape(12.dp)
    }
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
                        width = if (isCarArmorDock) 1.4.dp else 1.dp,
                        color = when {
                            isChampagneDock -> if (palette.isDark) Color(0xFF8C6F3E).copy(alpha = 0.72f) else Color(0xFFCBB48A)
                            isCopperArmorDock -> if (palette.isDark) Color(0xFF6B5342) else Color(0xFFBBA896)
                            isCarArmorDock -> if (palette.isDark) Color(0xFF45534D) else Color(0xFF8CA097)
                            else -> dockAccent.copy(alpha = if (palette.isDark) 0.28f else 0.22f)
                        },
                        shape = shellShape
                    )
                }
            ),
        shape = shellShape,
        color = if (hasCustomBg) Color.Transparent else palette.shellBgTop,
        shadowElevation = 0.dp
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
                            .drawBehind {
                                if (isCarArmorDock) {
                                    drawTopographicContours(accent = dockAccent, isDark = palette.isDark)
                                    drawArmorCornerRivets(palette.isDark, insetDp = 5.5f, radiusDp = 1.9f, accent = dockAccent)
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                    }
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Baris 1 (Kartu Tunggal Terpadu tanpa kotak dalam): Kiri 54% (radar sonar langsung), Kanan 46% (tanggal, koordinat, tombol Navigasi)
            val savedSpot = uiState.settings.lastParkingSpot
            if (savedSpot != null) {
                val context = androidx.compose.ui.platform.LocalContext.current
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
                    if (trimmed.isBlank() ||
                        trimmed.equals("Bikora SmartKey", ignoreCase = true) ||
                        trimmed.equals("Bikora", ignoreCase = true)
                    ) {
                        "Autora"
                    } else {
                        trimmed
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(
                            if (hasCustomBg) {
                                val glassShape = RoundedCornerShape(18.dp)
                                Modifier
                                    .clip(glassShape)
                                    .background(if (palette.isDark) Color(0x7A0B121C) else Color(0x9EFFFFFF))
                                    .border(1.dp, dockAccent.copy(alpha = 0.45f), glassShape)
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            } else {
                                Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                            }
                        ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Sisi Kiri 54%: Radar sonar langsung di atas latar kartu utama (tanpa kotak dalam)
                    ParkingInteractiveMapView(
                        latitude = savedSpot.latitude,
                        longitude = savedSpot.longitude,
                        accuracyMeters = savedSpot.accuracyMeters,
                        label = pinLabel,
                        interactive = false,
                        seamlessContainer = true,
                        mapHeight = androidx.compose.ui.unit.Dp.Unspecified,
                        radarAccentOverride = if (isCar) dockAccent else null,
                        onTapMap = onOpenParkingSheet,
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight()
                    )

                    // Sisi Kanan 46%: Info tanggal & koordinat + tombol pill Navigasi (rapi di tengah saat dock membesar)
                    Column(
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                            .clickable(onClick = onOpenParkingSheet)
                            .padding(end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = fullDayDateLabel,
                                fontFamily = ChakraPetchFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = String.format(
                                    java.util.Locale.US,
                                    "$timeOnlyLabel • %.4f, %.4f",
                                    savedSpot.latitude,
                                    savedSpot.longitude
                                ),
                                fontSize = 9.5.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = dockAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .clip(navShape)
                                .background(dockAccent.copy(alpha = if (palette.isDark) 0.18f else 0.12f))
                                .border(1.dp, dockAccent.copy(alpha = 0.72f), navShape)
                                .clickable {
                                    id.sarama.autora.network.ParkingLocationHelper.openWalkingNavigation(
                                        context = context,
                                        latitude = savedSpot.latitude,
                                        longitude = savedSpot.longitude,
                                        label = pinLabel
                                    )
                                }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = androidx.compose.ui.res.painterResource(
                                    id = id.sarama.autora.core.designsystem.R.drawable.ic_btn_parking_pin
                                ),
                                contentDescription = "Arahkan ke Google Maps",
                                tint = dockAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Navigasi",
                                fontFamily = ChakraPetchFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = dockAccent,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(
                            if (hasCustomBg) {
                                val glassShape = RoundedCornerShape(18.dp)
                                Modifier
                                    .clip(glassShape)
                                    .background(if (palette.isDark) Color(0x7A0B121C) else Color(0x9EFFFFFF))
                                    .border(1.dp, dockAccent.copy(alpha = 0.45f), glassShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(onClick = onOpenParkingSheet)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(dockAccent.copy(alpha = if (palette.isDark) 0.16f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = androidx.compose.ui.res.painterResource(
                                id = id.sarama.autora.core.designsystem.R.drawable.ic_btn_parking_pin
                            ),
                            contentDescription = "Lokasi Parkir",
                            tint = dockAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Lokasi Parkir",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Ketuk untuk simpan lokasi parkir",
                            fontSize = 10.5.sp,
                            color = palette.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(navShape)
                            .background(dockAccent.copy(alpha = if (palette.isDark) 0.18f else 0.12f))
                            .border(1.dp, dockAccent.copy(alpha = 0.65f), navShape)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Simpan",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = dockAccent,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
