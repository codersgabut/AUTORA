package id.sarama.autora.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.sarama.autora.network.HapticHelper
import id.sarama.autora.ui.theme.isCockpitDarkTheme

@Composable
internal fun SettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp)
    )
}

@Composable
internal fun SettingsIconBadge(
    icon: ImageVector,
    contentDescription: String,
    tint: Color
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
internal fun GroupedSettingsPanel(content: @Composable () -> Unit) {
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = id.sarama.autora.ui.components.LocalHasCustomBackground.current
    val containerColor = when {
        hasCustomBg && isDark -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.76f)
        hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.84f)
        isDark -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val borderColor = when {
        hasCustomBg && isDark -> Color.White.copy(alpha = 0.16f)
        hasCustomBg -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        isDark -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f)
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        tonalElevation = if (hasCustomBg) 0.dp else if (isDark) 1.dp else 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(width = 1.dp, color = borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            content()
        }
    }
}

@Composable
internal fun SettingsNavRow(
    title: String,
    subtitle: String,
    icon: ImageVector?,
    iconTint: Color,
    testTag: String,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    dimmed: Boolean = false,
    onClick: (() -> Unit)?
) {
    val context = LocalContext.current
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .alpha(if (dimmed) 0.56f else 1f)
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = onClick != null) {
                HapticHelper.vibrateTick(context, strong = false)
                onClick?.invoke()
            }
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (icon != null) {
            SettingsIconBadge(
                icon = icon,
                contentDescription = title,
                tint = if (dimmed) mutedColor else iconTint
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (dimmed) mutedColor else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (dimmed) mutedColor else subtitleColor
            )
        }
        if (onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Buka $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    checked: Boolean,
    testTag: String,
    hardwareLocked: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val handleToggle: (Boolean) -> Unit = { nextChecked ->
        if (!hardwareLocked) {
            if (testTag == "switch_haptic") {
                HapticHelper.isHapticEnabled = nextChecked
                if (nextChecked) {
                    HapticHelper.vibrateTick(context, strong = true, force = true)
                }
            } else {
                HapticHelper.vibrateTick(context, strong = false)
            }
        }
        onCheckedChange(nextChecked)
    }
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (hardwareLocked) 0.56f else 1f)
            .clip(MaterialTheme.shapes.medium)
            .clickable(
                interactionSource = interactionSource,
                indication = if (hardwareLocked) null else ripple()
            ) { handleToggle(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SettingsIconBadge(
            icon = icon,
            contentDescription = title,
            tint = if (hardwareLocked) mutedColor else iconTint
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (hardwareLocked) mutedColor else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            enabled = !hardwareLocked,
            onCheckedChange = handleToggle,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        )
    }
}

