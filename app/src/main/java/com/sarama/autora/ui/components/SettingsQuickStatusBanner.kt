package com.sarama.autora.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarama.autora.data.MenuLayoutStyle
import com.sarama.autora.ui.theme.StatusOnline
import com.sarama.autora.ui.theme.StatusOnlineLight
import com.sarama.autora.ui.theme.StatusWarning
import com.sarama.autora.ui.theme.StatusWarningLight
import com.sarama.autora.ui.theme.isCockpitDarkTheme

/**
 * Kartu Ringkasan Status Cepat + tombol 1-ketuk Panduan & Tentang
 * di bagian atas layar Setelan.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsQuickStatusBanner(
    isModuleConnected: Boolean,
    isSerialConfigured: Boolean,
    hasSecurityLock: Boolean,
    menuLayoutStyle: MenuLayoutStyle,
    onOpenGuide: () -> Unit
) {
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = LocalHasCustomBackground.current
    val onlineColor = if (isDark) StatusOnline else StatusOnlineLight
    val warnColor = if (isDark) StatusWarning else StatusWarningLight
    val bgColor = if (hasCustomBg) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.56f else 0.72f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.92f else 0.96f)
    }
    val borderColor = if (hasCustomBg) {
        if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(20.dp)
            )
            .testTag("card_settings_quick_status")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusChipPill(
                    icon = Icons.Filled.Radar,
                    text = if (isModuleConnected) "Terhubung" else "Terputus",
                    tint = if (isModuleConnected) onlineColor else warnColor
                )
                StatusChipPill(
                    icon = Icons.Filled.Shield,
                    text = if (hasSecurityLock) "Kunci ON" else "Tanpa Kunci",
                    tint = if (hasSecurityLock) onlineColor else warnColor
                )
                StatusChipPill(
                    icon = Icons.Filled.Speed,
                    text = if (isSerialConfigured) "Kode Aktif" else "Kode Kosong",
                    tint = if (isSerialConfigured) onlineColor else warnColor
                )
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onOpenGuide)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("btn_settings_open_guide"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = "Buka Panduan",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Panduan",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun StatusChipPill(
    icon: ImageVector,
    text: String,
    tint: Color
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            fontWeight = FontWeight.SemiBold,
            color = tint,
            maxLines = 1,
            softWrap = false
        )
    }
}
