package com.sarama.motor.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarama.motor.ui.theme.StatusDanger
import com.sarama.motor.ui.theme.StatusDangerLight
import com.sarama.motor.ui.theme.StatusOnline
import com.sarama.motor.ui.theme.StatusOnlineLight
import com.sarama.motor.ui.theme.isCockpitDarkTheme

val SaramaCarFilledIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SaramaCarFilled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.NonZero
        ) {
            // Material DirectionsCar filled vector path (24x24)
            moveTo(18.92f, 6.01f)
            curveTo(18.72f, 5.42f, 18.16f, 5f, 17.5f, 5f)
            horizontalLineTo(6.5f)
            curveTo(5.84f, 5f, 5.29f, 5.42f, 5.08f, 6.01f)
            lineTo(3f, 12f)
            verticalLineTo(20f)
            curveTo(3f, 20.55f, 3.45f, 21f, 4f, 21f)
            horizontalLineTo(5f)
            curveTo(5.55f, 21f, 6f, 20.55f, 6f, 20f)
            verticalLineTo(19f)
            horizontalLineTo(18f)
            verticalLineTo(20f)
            curveTo(18f, 20.55f, 18.45f, 21f, 19f, 21f)
            horizontalLineTo(20f)
            curveTo(20.55f, 21f, 21f, 20.55f, 21f, 20f)
            verticalLineTo(12f)
            lineTo(18.92f, 6.01f)
            close()
            moveTo(6.5f, 16f)
            curveTo(5.67f, 16f, 5f, 15.33f, 5f, 14.5f)
            reflectiveCurveTo(5.67f, 13f, 6.5f, 13f)
            reflectiveCurveTo(8f, 13.67f, 8f, 14.5f)
            reflectiveCurveTo(7.33f, 16f, 6.5f, 16f)
            close()
            moveTo(17.5f, 16f)
            curveTo(16.67f, 16f, 16f, 15.33f, 16f, 14.5f)
            reflectiveCurveTo(16.67f, 13f, 17.5f, 13f)
            reflectiveCurveTo(19f, 13.67f, 19f, 14.5f)
            reflectiveCurveTo(18.33f, 16f, 17.5f, 16f)
            close()
            moveTo(5f, 11f)
            lineTo(6.5f, 6.5f)
            horizontalLineTo(17.5f)
            lineTo(19f, 11f)
            horizontalLineTo(5f)
            close()
        }
    }.build()
}

val SaramaCarOutlinedIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SaramaCarOutlined",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.NonZero
        ) {
            moveTo(18.92f, 6.01f)
            curveTo(18.72f, 5.42f, 18.16f, 5f, 17.5f, 5f)
            horizontalLineTo(6.5f)
            curveTo(5.84f, 5f, 5.29f, 5.42f, 5.08f, 6.01f)
            lineTo(3f, 12f)
            verticalLineTo(20f)
            curveTo(3f, 20.55f, 3.45f, 21f, 4f, 21f)
            horizontalLineTo(5f)
            curveTo(5.55f, 21f, 6f, 20.55f, 6f, 20f)
            verticalLineTo(19f)
            horizontalLineTo(18f)
            verticalLineTo(20f)
            curveTo(18f, 20.55f, 18.45f, 21f, 19f, 21f)
            horizontalLineTo(20f)
            curveTo(20.55f, 21f, 21f, 20.55f, 21f, 20f)
            verticalLineTo(12f)
            lineTo(18.92f, 6.01f)
            close()
            moveTo(6.85f, 7f)
            horizontalLineTo(17.14f)
            lineTo(18.22f, 10.11f)
            horizontalLineTo(5.77f)
            lineTo(6.85f, 7f)
            close()
            moveTo(19f, 17f)
            horizontalLineTo(5f)
            verticalLineTo(12f)
            horizontalLineTo(19f)
            verticalLineTo(17f)
            close()
            moveTo(7.5f, 16f)
            curveTo(8.33f, 16f, 9f, 15.33f, 9f, 14.5f)
            reflectiveCurveTo(8.33f, 13f, 7.5f, 13f)
            reflectiveCurveTo(6f, 13.67f, 6f, 14.5f)
            reflectiveCurveTo(6.67f, 16f, 7.5f, 16f)
            close()
            moveTo(16.5f, 16f)
            curveTo(17.33f, 16f, 18f, 15.33f, 18f, 14.5f)
            reflectiveCurveTo(17.33f, 13f, 16.5f, 13f)
            reflectiveCurveTo(15f, 13.67f, 15f, 14.5f)
            reflectiveCurveTo(15.67f, 16f, 16.5f, 16f)
            close()
        }
    }.build()
}

/**
 * Shared vehicle-context helpers & unified design-system primitives
 * used across every screen, tab, sheet, and dialog in Sarama SmartKey.
 */
object SaramaDesignTokens {
    val CardRadius = 24.dp
    val SubCardRadius = 18.dp
    val ChipRadius = 14.dp
    val CardShape: Shape = RoundedCornerShape(CardRadius)
    val SubCardShape: Shape = RoundedCornerShape(SubCardRadius)
    val ChipShape: Shape = RoundedCornerShape(ChipRadius)

    fun isCarCategory(category: String): Boolean {
        val norm = category.trim().lowercase()
        return norm.contains("mobil") || norm.contains("car") || norm.contains("suv") || norm.contains("mpv")
    }

    fun vehicleNoun(isCarMode: Boolean): String = if (isCarMode) "Mobil" else "Motor"

    fun vehicleNounLower(isCarMode: Boolean): String = if (isCarMode) "mobil" else "motor"

    fun brandTitle(isCarMode: Boolean): String =
        if (isCarMode) "AUTORA PRO • MOBIL" else "BIKORA SMARTKEY"

    fun filledVehicleIcon(isCarMode: Boolean): ImageVector =
        if (isCarMode) SaramaCarFilledIcon else Icons.Filled.TwoWheeler

    fun outlinedVehicleIcon(isCarMode: Boolean): ImageVector =
        if (isCarMode) SaramaCarOutlinedIcon else Icons.Outlined.TwoWheeler
}

/**
 * Unified day/night adaptive card container with subtle hairline border
 * so every menu screen matches the flagship cockpit visual language.
 */
val LocalHasCustomBackground = androidx.compose.runtime.compositionLocalOf { false }

@Composable
fun SaramaSurfaceCard(
    modifier: Modifier = Modifier,
    shape: Shape = SaramaDesignTokens.CardShape,
    highlighted: Boolean = false,
    highlightAccent: Color? = null,
    transparentInLightMode: Boolean = false,
    contentPadding: Dp = 16.dp,
    contentSpacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = LocalHasCustomBackground.current
    val useTransparentLight = !isDark && transparentInLightMode
    val resolvedAccent = highlightAccent ?: MaterialTheme.colorScheme.primary
    val containerColor = when {
        useTransparentLight -> Color.Transparent
        highlighted && highlightAccent != null && isDark -> highlightAccent.copy(alpha = if (hasCustomBg) 0.14f else 0.11f)
        highlighted && highlightAccent != null -> highlightAccent.copy(alpha = 0.08f)
        highlighted && isDark -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (hasCustomBg) 0.42f else 0.36f)
        hasCustomBg && isDark -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.76f)
        hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.84f)
        isDark -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val borderStroke = if (useTransparentLight) {
        null
    } else {
        val borderColor = when {
            highlighted -> resolvedAccent.copy(alpha = if (isDark) 0.50f else 0.55f)
            hasCustomBg && isDark -> Color.White.copy(alpha = 0.16f)
            hasCustomBg -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            isDark -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f)
        }
        BorderStroke(if (highlighted && !isDark) 1.5.dp else 1.dp, borderColor)
    }

    Surface(
        shape = shape,
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = if (hasCustomBg) 0.dp else if (isDark) 1.dp else 0.dp,
        shadowElevation = 0.dp,
        border = borderStroke,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(contentSpacing),
            content = content
        )
    }
}

/**
 * Unified uppercase section label with optional count pill.
 */
@Composable
fun SaramaSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    countBadge: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(
                letterSpacing = 0.95.sp,
                fontSize = 11.sp
            ),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (!countBadge.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                shape = CircleShape
            ) {
                Text(
                    text = countBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/**
 * Compact vehicle-mode & connection telemetry pill displayed in page headers.
 */
@Composable
fun SaramaVehicleContextBadge(
    isCarMode: Boolean,
    isConnected: Boolean? = null,
    modifier: Modifier = Modifier
) {
    val isDark = isCockpitDarkTheme()
    val statusColor = when (isConnected) {
        true -> if (isDark) StatusOnline else StatusOnlineLight
        false -> if (isDark) StatusDanger else StatusDangerLight
        null -> MaterialTheme.colorScheme.primary
    }
    val containerColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Surface(
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, statusColor.copy(alpha = if (isDark) 0.42f else 0.36f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (isConnected != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
            }
            Icon(
                imageVector = SaramaDesignTokens.filledVehicleIcon(isCarMode),
                contentDescription = SaramaDesignTokens.vehicleNoun(isCarMode),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (isCarMode) "MOBIL" else "MOTOR",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    letterSpacing = 0.6.sp
                ),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
