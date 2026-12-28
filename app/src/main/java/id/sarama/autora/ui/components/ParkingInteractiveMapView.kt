package id.sarama.autora.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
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
        val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)")
        val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
        try {
            context.startActivity(mapIntent)
        } catch (_: Exception) {
            val webUri = Uri.parse("https://maps.google.com/?q=$latitude,$longitude")
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
            } catch (_: Exception) {
                Toast.makeText(context, "Aplikasi peta tidak tersedia", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "parking_radar_pulse")
    val radarPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "parking_radar_phase"
    )

    val containerShape = RoundedCornerShape(if (interactive) 20.dp else 14.dp)
    val accent = MaterialTheme.colorScheme.primary
    val bgTop = if (isDark) Color(0xFF0C1725) else Color(0xFFEAF3FB)
    val bgBottom = if (isDark) Color(0xFF070F18) else Color(0xFFF6FAFF)
    val gridColor = radarAccentOverride?.copy(alpha = if (isDark) 0.11f else 0.12f)
        ?: if (isDark) Color(0x1464B5F6) else Color(0x1A1E3A5F)
    val glassBg = if (isDark) Color(0xCC0B1420) else Color(0xE6FFFFFF)
    val glassBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF1E3A5F).copy(alpha = 0.14f)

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
                    Modifier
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
        // Offline radar-grid backdrop + live expanding radar ripple around pin
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 24.dp.toPx()
            var x = step
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = step
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
            val center = Offset(
                size.width * 0.5f,
                size.height * when {
                    interactive -> 0.34f
                    seamlessContainer -> 0.50f
                    else -> 0.42f
                }
            )
            val maxR = size.minDimension * if (seamlessContainer) 0.48f else 0.42f

            // Static concentric reference rings
            drawCircle(
                color = radarColor.copy(alpha = if (isDark) 0.16f else 0.12f),
                radius = maxR,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = radarColor.copy(alpha = if (isDark) 0.24f else 0.18f),
                radius = maxR * 0.72f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = radarColor.copy(alpha = if (isDark) 0.34f else 0.24f),
                radius = maxR * 0.44f,
                center = center,
                style = Stroke(width = 1.1.dp.toPx())
            )

            // Animated expanding radar pulse
            val pulseR = maxR * (0.18f + radarPhase * 0.82f)
            val pulseAlpha = ((1f - radarPhase) * 0.55f).coerceIn(0f, 0.55f)
            drawCircle(
                color = radarColor.copy(alpha = pulseAlpha),
                radius = pulseR,
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
            )
        }

        // Top-right dynamic accuracy pill (hidden when SmartParkingCard below already displays accuracy)
        if (showFooterOverlay) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        horizontal = if (interactive) 10.dp else 4.dp,
                        vertical = if (interactive) 9.dp else 4.dp
                    )
                    .clip(RoundedCornerShape(999.dp))
                    .background(glassBg)
                    .border(1.dp, accuracyColor.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                    .padding(horizontal = if (interactive) 8.dp else 7.dp, vertical = if (interactive) 3.5.dp else 2.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(5.5.dp)
                        .clip(CircleShape)
                        .background(accuracyColor)
                )
                Text(
                    text = if (interactive) accuracyLabel else "±${accInt}m",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accuracyColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Center GPS pin
        Box(
            modifier = Modifier
                .align(if (interactive && showFooterOverlay) Alignment.TopCenter else Alignment.Center)
                .then(if (interactive && showFooterOverlay) Modifier.padding(top = 44.dp) else Modifier)
                .size(if (interactive) 44.dp else 38.dp)
                .clip(CircleShape)
                .background(radarColor.copy(alpha = if (isDark) 0.24f else 0.16f))
                .border(1.8.dp, radarColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = safeLabel,
                tint = radarColor,
                modifier = Modifier.size(if (interactive) 23.dp else 21.dp)
            )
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
