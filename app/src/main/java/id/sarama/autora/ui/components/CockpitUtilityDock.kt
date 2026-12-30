package id.sarama.autora.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.ui.theme.CarCockpitTheme
import id.sarama.autora.ui.theme.ChakraPetchFamily
import id.sarama.autora.ui.theme.JetBrainsMonoFamily
import id.sarama.autora.ui.theme.LocalCockpitDesignTokens
import id.sarama.autora.viewmodel.WifiMotorUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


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
    val liveAuraColor by animateColorAsState(
        targetValue = resolveLiveCockpitAuraColor(uiState, palette),
        animationSpec = tween(320),
        label = "dock_live_aura"
    )
    val dockAccent = if (isCar) palette.themeAccent else palette.neonCyan
    val isCarArmorDock = carTheme == CarCockpitTheme.GT_GRAND_TOURER || carTheme == CarCockpitTheme.DAYLIGHT_CRYSTAL
    val isCopperArmorDock = carTheme == CarCockpitTheme.GT_GRAND_TOURER
    val isChampagneDock = carTheme == CarCockpitTheme.EXECUTIVE_CHAMPAGNE
    val shellShape: Shape = when (carTheme) {
        CarCockpitTheme.EXECUTIVE_CHAMPAGNE -> RoundedCornerShape(18.dp)
        CarCockpitTheme.AVIATION_HUD -> RoundedCornerShape(12.dp)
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
    val ctaEndColor = lerp(dockAccent, if (palette.isDark) Color(0xFF0A192F) else Color(0xFF0F172A), 0.28f)
    val ctaContentColor = if (dockAccent.luminance() > 0.45f) Color(0xFF06101B) else Color.White
    val hasCustomBg = uiState.settings.customBackgroundPath.isNotBlank()
    val savedSpot = uiState.settings.lastParkingSpot
    val statusDotColor = if (palette.isDark) Color(0xFF10E88A) else Color(0xFF059669)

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
                            else -> liveAuraColor.copy(alpha = if (palette.isDark) 0.42f else 0.30f)
                        },
                        shape = shellShape
                    )
                }
            ),
        shape = shellShape,
        color = if (hasCustomBg) Color.Transparent else palette.shellBgTop,
        shadowElevation = 0.dp
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isCompactDock = maxHeight < 104.dp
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
                                    // Subtle ambient glow anchored under the radar panel
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                dockAccent.copy(alpha = if (palette.isDark) 0.14f else 0.08f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.22f, size.height * 0.50f),
                                            radius = size.height * 1.15f
                                        ),
                                        radius = size.height * 1.15f,
                                        center = Offset(size.width * 0.22f, size.height * 0.50f)
                                    )
                                    // Crisp top specular hairline synced to Live Ambient Aura
                                    drawLine(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                liveAuraColor.copy(alpha = if (palette.isDark) 0.62f else 0.46f),
                                                Color.White.copy(alpha = if (palette.isDark) 0.32f else 0.65f),
                                                liveAuraColor.copy(alpha = if (palette.isDark) 0.46f else 0.34f),
                                                Color.Transparent
                                            )
                                        ),
                                        start = Offset(0f, 1.dp.toPx()),
                                        end = Offset(size.width, 1.dp.toPx()),
                                        strokeWidth = 1.2.dp.toPx()
                                    )
                                    if (isCarArmorDock) {
                                        drawTopographicContours(accent = dockAccent, isDark = palette.isDark)
                                        drawArmorCornerRivets(palette.isDark, insetDp = 5.5f, radiusDp = 1.9f, accent = dockAccent)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = if (isCompactDock) 5.dp else 7.dp)
                        }
                    ),
                verticalArrangement = Arrangement.spacedBy(if (isCompactDock) 4.dp else 6.dp)
            ) {
            if (savedSpot != null) {
                val context = androidx.compose.ui.platform.LocalContext.current
                val idLocale = remember { Locale.forLanguageTag("id-ID") }
                val dayDateLabel = remember(savedSpot.savedAtMs) {
                    SimpleDateFormat("EEEE, dd MMM", idLocale).format(Date(savedSpot.savedAtMs))
                }
                val timeOnlyLabel = remember(savedSpot.savedAtMs) {
                    SimpleDateFormat("HH:mm", idLocale).format(Date(savedSpot.savedAtMs))
                }
                val coordShortLabel = remember(savedSpot.latitude, savedSpot.longitude) {
                    String.format(Locale.US, "%.4f, %.4f", savedSpot.latitude, savedSpot.longitude)
                }
                val detailNote = savedSpot.note.trim()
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
                val navInteraction = remember { MutableInteractionSource() }
                val navPressed by navInteraction.collectIsPressedAsState()
                val navScale by animateFloatAsState(
                    targetValue = if (navPressed) 0.965f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
                    label = "parking_nav_scale"
                )
                val mapPanelShape = RoundedCornerShape(14.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(
                            if (hasCustomBg) {
                                val glassShape = RoundedCornerShape(18.dp)
                                Modifier
                                    .clip(glassShape)
                                    .background(if (palette.isDark) Color(0x8809111C) else Color(0xACFFFFFF))
                                    .border(1.dp, dockAccent.copy(alpha = 0.48f), glassShape)
                                    .padding(horizontal = 7.dp, vertical = 6.dp)
                            } else {
                                Modifier
                            }
                        ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Sisi Kiri 48%: Panel instrumen peta radar GPS taktis berbingkai halus
                    Box(
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxHeight()
                            .clip(mapPanelShape)
                            .background(if (palette.isDark) Color(0x66060D16) else Color(0x55DCEBFA))
                            .border(
                                width = 1.dp,
                                color = dockAccent.copy(alpha = if (palette.isDark) 0.28f else 0.26f),
                                shape = mapPanelShape
                            )
                    ) {
                        ParkingInteractiveMapView(
                            latitude = savedSpot.latitude,
                            longitude = savedSpot.longitude,
                            accuracyMeters = savedSpot.accuracyMeters,
                            label = pinLabel,
                            interactive = false,
                            seamlessContainer = true,
                            mapHeight = androidx.compose.ui.unit.Dp.Unspecified,
                            radarAccentOverride = dockAccent,
                            onTapMap = onOpenParkingSheet,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Sisi Kanan 52%: Header status + jam, tanggal & catatan/koordinat, CTA gradien Navigasi
                    Column(
                        modifier = Modifier
                            .weight(0.52f)
                            .fillMaxHeight()
                            .clickable(onClick = onOpenParkingSheet)
                            .padding(end = 2.dp, top = if (isCompactDock) 1.dp else 2.dp, bottom = if (isCompactDock) 1.dp else 2.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isCompactDock) 3.dp else 7.dp, Alignment.CenterVertically)
                    ) {
                        // Baris 1: Status pill LOKASI PARKIR + badge jam monospaced
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.weight(1f, fill = false),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(statusDotColor)
                                )
                                Text(
                                    text = "LOKASI PARKIR",
                                    fontFamily = ChakraPetchFamily,
                                    fontSize = 8.8.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp,
                                    color = dockAccent,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.weight(0.01f))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(dockAccent.copy(alpha = if (palette.isDark) 0.16f else 0.12f))
                                    .padding(horizontal = 5.5.dp, vertical = 1.5.dp)
                            ) {
                                Text(
                                    text = timeOnlyLabel,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp,
                                    lineHeight = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // Baris 2: Tanggal & catatan (atau koordinat GPS monospaced)
                        Column(verticalArrangement = Arrangement.spacedBy(if (isCompactDock) 1.dp else 2.dp)) {
                            Text(
                                text = dayDateLabel,
                                fontFamily = ChakraPetchFamily,
                                fontSize = if (isCompactDock) 11.5.sp else 12.5.sp,
                                lineHeight = if (isCompactDock) 13.5.sp else 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.5.dp)
                            ) {
                                Icon(
                                    imageVector = if (detailNote.isNotBlank()) Icons.Filled.LocationOn else Icons.Filled.MyLocation,
                                    contentDescription = null,
                                    tint = palette.inkMuted,
                                    modifier = Modifier.size(10.5.dp)
                                )
                                Text(
                                    text = detailNote.ifBlank { coordShortLabel },
                                    fontFamily = if (detailNote.isNotBlank()) ChakraPetchFamily else JetBrainsMonoFamily,
                                    fontSize = 9.2.sp,
                                    lineHeight = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Baris 3: Tombol CTA Navigasi bergradien + kilau specular + pegas GPU
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isCompactDock) 30.dp else 36.dp)
                                .graphicsLayer {
                                    scaleX = navScale
                                    scaleY = navScale
                                }
                                .clip(navShape)
                                .background(Brush.horizontalGradient(listOf(dockAccent, ctaEndColor)))
                                .drawBehind {
                                    drawLine(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color.White.copy(alpha = 0.28f),
                                                Color.Transparent
                                            )
                                        ),
                                        start = Offset(0f, 1.dp.toPx()),
                                        end = Offset(size.width, 1.dp.toPx()),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }
                                .border(
                                    1.dp,
                                    Color.White.copy(alpha = if (palette.isDark) 0.24f else 0.35f),
                                    navShape
                                )
                                .clickable(
                                    interactionSource = navInteraction,
                                    indication = LocalIndication.current
                                ) {
                                    id.sarama.autora.network.ParkingLocationHelper.openWalkingNavigation(
                                        context = context,
                                        latitude = savedSpot.latitude,
                                        longitude = savedSpot.longitude,
                                        label = pinLabel
                                    )
                                }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Navigation,
                                contentDescription = "Arahkan ke Google Maps",
                                tint = ctaContentColor,
                                modifier = Modifier.size(if (isCompactDock) 13.dp else 14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Navigasi",
                                fontFamily = ChakraPetchFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.4.sp,
                                color = ctaContentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                val saveInteraction = remember { MutableInteractionSource() }
                val savePressed by saveInteraction.collectIsPressedAsState()
                val saveScale by animateFloatAsState(
                    targetValue = if (savePressed) 0.965f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
                    label = "parking_save_scale"
                )
                val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(
                            if (hasCustomBg) {
                                val glassShape = RoundedCornerShape(18.dp)
                                Modifier
                                    .clip(glassShape)
                                    .background(if (palette.isDark) Color(0x8809111C) else Color(0xACFFFFFF))
                                    .border(1.dp, dockAccent.copy(alpha = 0.48f), glassShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            interactionSource = saveInteraction,
                            indication = LocalIndication.current,
                            onClick = onOpenParkingSheet
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Mini-radar standby emblem
                    Box(
                        modifier = Modifier.size(if (isCompactDock) 52.dp else 62.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension * 0.48f
                            val c = Offset(size.width * 0.5f, size.height * 0.5f)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        dockAccent.copy(alpha = if (palette.isDark) 0.24f else 0.14f),
                                        Color.Transparent
                                    ),
                                    center = c,
                                    radius = r
                                ),
                                radius = r,
                                center = c
                            )
                            drawCircle(
                                color = dockAccent.copy(alpha = if (palette.isDark) 0.42f else 0.34f),
                                radius = r * 0.92f,
                                center = c,
                                style = Stroke(width = 1.1.dp.toPx(), pathEffect = dashEffect)
                            )
                            drawCircle(
                                color = dockAccent.copy(alpha = if (palette.isDark) 0.32f else 0.24f),
                                radius = r * 0.62f,
                                center = c,
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (palette.isDark) Color(0xEB0A1420) else Color(0xF7FFFFFF))
                                .border(1.5.dp, dockAccent.copy(alpha = 0.85f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = androidx.compose.ui.res.painterResource(
                                    id = id.sarama.autora.core.designsystem.R.drawable.ic_btn_parking_pin
                                ),
                                contentDescription = "Lokasi Parkir",
                                tint = dockAccent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "LOKASI PARKIR",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 8.8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = dockAccent,
                            maxLines = 1
                        )
                        Text(
                            text = "Belum Tersimpan",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 13.sp,
                            lineHeight = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Ketuk untuk tandai titik GPS",
                            fontSize = 10.sp,
                            color = palette.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier
                            .height(if (isCompactDock) 32.dp else 36.dp)
                            .graphicsLayer {
                                scaleX = saveScale
                                scaleY = saveScale
                            }
                            .clip(navShape)
                            .background(Brush.horizontalGradient(listOf(dockAccent, ctaEndColor)))
                            .drawBehind {
                                drawLine(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.28f),
                                            Color.Transparent
                                        )
                                    ),
                                    start = Offset(0f, 1.dp.toPx()),
                                    end = Offset(size.width, 1.dp.toPx()),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                            .border(
                                1.dp,
                                Color.White.copy(alpha = if (palette.isDark) 0.24f else 0.35f),
                                navShape
                            )
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = null,
                            tint = ctaContentColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Simpan",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.3.sp,
                            color = ctaContentColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            }
        }
    }
}
