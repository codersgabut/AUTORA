package id.sarama.autora.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.ui.theme.JetBrainsMonoFamily
import id.sarama.autora.ui.theme.StatusDangerLight
import id.sarama.autora.ui.theme.StatusOnlineBright
import id.sarama.autora.ui.theme.StatusOnlineLight
import id.sarama.autora.ui.theme.StatusWarningBright
import id.sarama.autora.ui.theme.StatusWarningLight
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import java.util.Locale

/**
 * Kartu lokasi parkir modern berbasis Compose (tanpa WebView / tanpa kebutuhan internet):
 * - Radar pulse halus di titik kendaraan (otomatis berhenti saat di background).
 * - Badge akurasi dinamis berwarna (Hijau = Akurat, Amber = Perkiraan, Merah = Lemah).
 * - Floating glass info card di bagian bawah dengan koordinat & aksi cepat navigasi Maps.
 */
@Composable
fun ParkingInteractiveMapView(
    latitude: Double,
    longitude: Double,
    accuracyMeters: Float,
    label: String,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    seamlessContainer: Boolean = false,
    mapHeight: Dp = 195.dp,
    radarAccentOverride: Color? = null,
    showFooterOverlay: Boolean = true,
    showAccuracyBadge: Boolean = showFooterOverlay,
    onTapMap: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isDark = isCockpitDarkTheme()
    val safeLabel = remember(label) {
        sanitizeLegacyVehicleName(label).ifBlank { "Lokasi Parkir" }.take(32)
    }
    val coordText = remember(latitude, longitude) {
        String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
    }
    val accInt = remember(accuracyMeters) { accuracyMeters.coerceIn(1f, 999f).toInt() }
    val accuracyColor = when {
        accInt <= 8 -> if (isDark) StatusOnlineBright else StatusOnlineLight
        accInt <= 20 -> if (isDark) StatusWarningBright else StatusWarningLight
        else -> if (isDark) Color(0xFFF87171) else StatusDangerLight
    }
    val radarColor = radarAccentOverride ?: accuracyColor
    val accuracyLabel = when {
        accInt <= 8 -> "±${accInt}m • Akurat"
        accInt <= 20 -> "±${accInt}m • Perkiraan"
        else -> "±${accInt}m • Lemah"
    }

    val openInMaps: () -> Unit = {
        val encodedLabel = Uri.encode(safeLabel)
        val geoUri = "geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)".toUri()
        val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
        try {
            context.startActivity(mapIntent)
        } catch (_: Exception) {
            val webUri = "https://maps.google.com/?q=$latitude,$longitude".toUri()
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
            } catch (_: Exception) {
                Toast.makeText(context, "Aplikasi peta tidak tersedia", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val radarPulse = remember { Animatable(1f) }
    LaunchedEffect(latitude, longitude) {
        radarPulse.snapTo(0f)
        radarPulse.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1600, easing = FastOutSlowInEasing)
        )
    }
    val radarPhase = radarPulse.value

    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) }
    val crosshairDash = remember { PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f) }
    val roadSeed = remember(latitude, longitude) {
        val h1 = abs((latitude * 10000.0).toInt() * 31 + (longitude * 10000.0).toInt())
        val angleA = ((h1 % 36) - 18) * 0.9f
        val offsetRatioA = 0.22f + ((h1 % 17) / 100f)
        val offsetRatioB = 0.62f + (((h1 / 7) % 16) / 100f)
        Triple(angleA, offsetRatioA, offsetRatioB)
    }

    val containerShape = RoundedCornerShape(if (interactive) 20.dp else 14.dp)
    val accent = MaterialTheme.colorScheme.primary
    val bgTop = if (isDark) Color(0xFF0C1725) else Color(0xFFEAF3FB)
    val bgBottom = if (isDark) Color(0xFF070F18) else Color(0xFFF6FAFF)
    val gridColor = radarAccentOverride?.copy(alpha = if (isDark) 0.09f else 0.10f)
        ?: if (isDark) Color(0x1264B5F6) else Color(0x181E3A5F)
    val roadOuterColor = radarColor.copy(alpha = if (isDark) 0.13f else 0.14f)
    val roadCoreColor = if (isDark) Color(0x20E2F1FF) else Color(0x2EFFFFFF)
    val glassBg = if (isDark) Color(0xD80A1320) else Color(0xF0FFFFFF)
    val glassBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF1E3A5F).copy(alpha = 0.14f)
    val pinCoreBg = if (isDark) Color(0xEB0A1420) else Color(0xF7FFFFFF)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (mapHeight != Dp.Unspecified) {
                    Modifier.height(mapHeight)
                } else {
                    Modifier.fillMaxSize()
                }
            )
            .then(
                if (seamlessContainer) {
                    Modifier.clip(containerShape)
                } else {
                    Modifier
                        .clip(containerShape)
                        .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
                        .border(
                            width = 1.dp,
                            color = accent.copy(alpha = if (isDark) 0.34f else 0.25f),
                            shape = containerShape
                        )
                }
            )
            .clickable(onClick = onTapMap ?: openInMaps)
    ) {
        // Offline tactical cartography backdrop + compass bezel + static sweep + one-shot ripple
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(
                w * 0.5f,
                h * when {
                    interactive && showFooterOverlay -> 0.34f
                    seamlessContainer || interactive -> 0.50f
                    else -> 0.44f
                }
            )
            val maxR = size.minDimension * if (seamlessContainer) 0.46f else 0.41f

            // Subtle radial spotlight halo beneath the beacon
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        radarColor.copy(alpha = if (isDark) 0.22f else 0.13f),
                        radarColor.copy(alpha = if (isDark) 0.06f else 0.03f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * 1.45f
                ),
                radius = maxR * 1.45f,
                center = center
            )

            // Fine coordinate grid
            val step = 22.dp.toPx()
            var x = step
            while (x < w) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 0.8f)
                x += step
            }
            var y = step
            while (y < h) {
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 0.8f)
                y += step
            }

            // Stylized deterministic arterial road vectors (gives authentic map feel offline)
            val (roadAngle, ratioA, ratioB) = roadSeed
            rotate(degrees = roadAngle, pivot = center) {
                val roadA = Path().apply {
                    moveTo(-w * 0.25f, h * ratioA)
                    quadraticTo(w * 0.48f, h * (ratioA + 0.12f), w * 1.25f, h * (ratioA - 0.06f))
                }
                val roadB = Path().apply {
                    moveTo(w * ratioB, -h * 0.25f)
                    quadraticTo(w * (ratioB - 0.10f), h * 0.52f, w * (ratioB + 0.08f), h * 1.25f)
                }
                val roadC = Path().apply {
                    moveTo(-w * 0.15f, h * 0.78f)
                    lineTo(w * 1.15f, h * 0.64f)
                }
                drawPath(roadA, roadOuterColor, style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round))
                drawPath(roadA, roadCoreColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                drawPath(roadB, roadOuterColor, style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round))
                drawPath(roadB, roadCoreColor, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
                drawPath(roadC, roadOuterColor.copy(alpha = roadOuterColor.alpha * 0.72f), style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round))

                // Subtle intersection nodes
                val nodeR = 2.2.dp.toPx()
                val nodeColor = radarColor.copy(alpha = if (isDark) 0.42f else 0.34f)
                drawCircle(nodeColor, radius = nodeR, center = Offset(w * ratioB, h * ratioA))
                drawCircle(nodeColor.copy(alpha = nodeColor.alpha * 0.75f), radius = nodeR * 0.85f, center = Offset(w * (ratioB - 0.02f), h * 0.70f))
            }

            // Static ambient radar sweep wedge (0 FPS while idle, oriented NE)
            drawCircle(
                brush = Brush.sweepGradient(
                    0.0f to Color.Transparent,
                    0.68f to Color.Transparent,
                    0.86f to radarColor.copy(alpha = if (isDark) 0.12f else 0.08f),
                    0.96f to radarColor.copy(alpha = if (isDark) 0.24f else 0.15f),
                    1.0f to Color.Transparent,
                    center = center
                ),
                radius = maxR,
                center = center
            )

            // Dashed outer compass bezel + inner precision rings
            drawCircle(
                color = radarColor.copy(alpha = if (isDark) 0.34f else 0.28f),
                radius = maxR,
                center = center,
                style = Stroke(width = 1.2.dp.toPx(), pathEffect = dashEffect)
            )
            drawCircle(
                color = radarColor.copy(alpha = if (isDark) 0.26f else 0.20f),
                radius = maxR * 0.70f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = radarColor.copy(alpha = if (isDark) 0.38f else 0.28f),
                radius = maxR * 0.42f,
                center = center,
                style = Stroke(width = 1.1.dp.toPx())
            )

            // 12 precision compass ticks around outer bezel (N/E/S/W emphasized)
            for (i in 0 until 12) {
                val isCardinal = i % 3 == 0
                val ang = (i * 30.0) * (PI / 180.0)
                val innerR = maxR - if (isCardinal) 5.5.dp.toPx() else 3.2.dp.toPx()
                val outerR = maxR + if (isCardinal) 1.5.dp.toPx() else 0.6.dp.toPx()
                drawLine(
                    color = radarColor.copy(alpha = if (isCardinal) (if (isDark) 0.78f else 0.66f) else (if (isDark) 0.34f else 0.28f)),
                    start = Offset(center.x + (cos(ang) * innerR).toFloat(), center.y + (sin(ang) * innerR).toFloat()),
                    end = Offset(center.x + (cos(ang) * outerR).toFloat(), center.y + (sin(ang) * outerR).toFloat()),
                    strokeWidth = if (isCardinal) 1.6.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Subtle dashed crosshair with center clearance around beacon
            val gapR = if (interactive) 26.dp.toPx() else 21.dp.toPx()
            val crossColor = radarColor.copy(alpha = if (isDark) 0.24f else 0.20f)
            if (maxR > gapR + 4f) {
                drawLine(crossColor, Offset(center.x - maxR, center.y), Offset(center.x - gapR, center.y), strokeWidth = 1f, pathEffect = crosshairDash)
                drawLine(crossColor, Offset(center.x + gapR, center.y), Offset(center.x + maxR, center.y), strokeWidth = 1f, pathEffect = crosshairDash)
                drawLine(crossColor, Offset(center.x, center.y - maxR), Offset(center.x, center.y - gapR), strokeWidth = 1f, pathEffect = crosshairDash)
                drawLine(crossColor, Offset(center.x, center.y + gapR), Offset(center.x, center.y + maxR), strokeWidth = 1f, pathEffect = crosshairDash)
            }

            // Viewfinder corner L-brackets in dock mode for crisp cockpit instrument framing
            if (seamlessContainer) {
                val bPad = 5.dp.toPx()
                val bLen = 10.dp.toPx()
                val bStroke = 1.4.dp.toPx()
                val bColor = radarColor.copy(alpha = if (isDark) 0.58f else 0.48f)
                // Top-left
                drawLine(bColor, Offset(bPad, bPad), Offset(bPad + bLen, bPad), bStroke, StrokeCap.Round)
                drawLine(bColor, Offset(bPad, bPad), Offset(bPad, bPad + bLen), bStroke, StrokeCap.Round)
                // Top-right (disembunyikan bila badge akurasi tampil agar sudut tetap bersih)
                if (!showAccuracyBadge) {
                    drawLine(bColor, Offset(w - bPad, bPad), Offset(w - bPad - bLen, bPad), bStroke, StrokeCap.Round)
                    drawLine(bColor, Offset(w - bPad, bPad), Offset(w - bPad, bPad + bLen), bStroke, StrokeCap.Round)
                }
                // Bottom-left
                drawLine(bColor, Offset(bPad, h - bPad), Offset(bPad + bLen, h - bPad), bStroke, StrokeCap.Round)
                drawLine(bColor, Offset(bPad, h - bPad), Offset(bPad, h - bPad - bLen), bStroke, StrokeCap.Round)
                // Bottom-right
                drawLine(bColor, Offset(w - bPad, h - bPad), Offset(w - bPad - bLen, h - bPad), bStroke, StrokeCap.Round)
                drawLine(bColor, Offset(w - bPad, h - bPad), Offset(w - bPad, h - bPad - bLen), bStroke, StrokeCap.Round)
            }

            // One-shot expanding radar pulse only when coordinates update (0 FPS while idle)
            if (radarPhase < 0.99f) {
                val pulseR = maxR * (0.18f + radarPhase * 0.82f)
                val pulseAlpha = ((1f - radarPhase) * 0.62f).coerceIn(0f, 0.62f)
                drawCircle(
                    color = radarColor.copy(alpha = pulseAlpha),
                    radius = pulseR,
                    center = center,
                    style = Stroke(width = 1.8.dp.toPx())
                )
            }
        }

        // Top-right dynamic frosted accuracy pill
        if (showAccuracyBadge) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        horizontal = if (interactive) 10.dp else 7.dp,
                        vertical = if (interactive) 9.dp else 6.dp
                    )
                    .clip(RoundedCornerShape(999.dp))
                    .background(glassBg)
                    .border(1.dp, accuracyColor.copy(alpha = 0.68f), RoundedCornerShape(999.dp))
                    .padding(horizontal = if (interactive) 8.5.dp else 6.5.dp, vertical = if (interactive) 3.5.dp else 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(accuracyColor)
                )
                Text(
                    text = if (interactive) accuracyLabel else "±${accInt}m",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = if (interactive) 10.sp else 8.8.sp,
                    lineHeight = if (interactive) 12.sp else 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = accuracyColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Layered automotive GPS beacon pin
        val pinHaloSize = if (interactive) 56.dp else 46.dp
        val pinSize = if (interactive) 40.dp else 33.dp
        Box(
            modifier = Modifier
                .align(if (interactive && showFooterOverlay) Alignment.TopCenter else Alignment.Center)
                .then(if (interactive && showFooterOverlay) Modifier.padding(top = 38.dp) else Modifier)
                .size(pinHaloSize),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                radarColor.copy(alpha = if (isDark) 0.36f else 0.24f),
                                Color.Transparent
                            )
                        ),
                        CircleShape
                    )
            )
            Box(
                modifier = Modifier
                    .size(pinSize)
                    .clip(CircleShape)
                    .background(pinCoreBg)
                    .border(1.9.dp, radarColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = safeLabel,
                    tint = radarColor,
                    modifier = Modifier.size(if (interactive) 22.dp else 18.dp)
                )
            }
        }

        // Bottom floating glass info sheet (only shown when interactive && showFooterOverlay)
        if (interactive && showFooterOverlay) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                color = glassBg,
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, glassBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = safeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MyLocation,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = coordText,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent.copy(alpha = if (isDark) 0.24f else 0.14f))
                            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Navigation,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Navigasi",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
