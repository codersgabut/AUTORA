package com.sarama.autora.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.sarama.autora.ui.theme.JetBrainsMonoFamily
import com.sarama.autora.ui.theme.isCockpitDarkTheme
import java.util.Locale

/**
 * Kartu lokasi parkir ringan berbasis Compose (tanpa WebView / tanpa kebutuhan internet).
 * - Menampilkan koordinat GPS, label kendaraan, dan akurasi secara instan meski sedang terhubung
 *   ke Wi-Fi AP modul (tanpa akses internet).
 * - Ketuk kartu untuk membuka rute di Google Maps (atau aksi kustom `onTapMap`).
 */
@Composable
fun ParkingInteractiveMapView(
    latitude: Double,
    longitude: Double,
    accuracyMeters: Float,
    label: String,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    mapHeight: Dp = 195.dp,
    onTapMap: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isDark = isCockpitDarkTheme()
    val safeLabel = remember(label) {
        label.trim().ifBlank { "Lokasi Parkir" }.take(32)
    }
    val coordText = remember(latitude, longitude) {
        String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
    }
    val accuracyText = remember(accuracyMeters) {
        val acc = accuracyMeters.coerceIn(1f, 999f).toInt()
        "Akurasi ±${acc}m"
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

    val containerShape = RoundedCornerShape(if (interactive) 18.dp else 14.dp)
    val accent = MaterialTheme.colorScheme.primary
    val bgTop = if (isDark) Color(0xFF0D1826) else Color(0xFFEAF3FB)
    val bgBottom = if (isDark) Color(0xFF09111B) else Color(0xFFF6FAFF)
    val gridColor = if (isDark) Color(0x1864B5F6) else Color(0x201E3A5F)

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
            .clip(containerShape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .border(
                width = 1.dp,
                color = accent.copy(alpha = if (isDark) 0.32f else 0.25f),
                shape = containerShape
            )
            .clickable(onClick = onTapMap ?: openInMaps)
    ) {
        // Subtle offline radar-grid backdrop (0% network, 0MB WebView overhead)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 28.dp.toPx()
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
            val center = Offset(size.width * 0.5f, size.height * 0.44f)
            val maxR = size.minDimension * 0.40f
            drawCircle(
                color = accent.copy(alpha = if (isDark) 0.14f else 0.12f),
                radius = maxR,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )
            drawCircle(
                color = accent.copy(alpha = if (isDark) 0.24f else 0.20f),
                radius = maxR * 0.52f,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        // Center GPS pin badge
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (interactive) 42.dp else 32.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (isDark) 0.22f else 0.16f))
                    .border(1.5.dp, accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = safeLabel,
                    tint = accent,
                    modifier = Modifier.size(if (interactive) 22.dp else 18.dp)
                )
            }
            Text(
                text = safeLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (interactive) {
                Text(
                    text = coordText,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Bottom metadata bar: accuracy pill + Google Maps cue
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.86f else 0.92f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MyLocation,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = accuracyText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Surface(
                color = accent.copy(alpha = if (isDark) 0.22f else 0.14f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (interactive) "Buka Google Maps" else "Lihat Lokasi",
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
