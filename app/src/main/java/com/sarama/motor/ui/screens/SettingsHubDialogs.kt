package com.sarama.motor.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.sarama.motor.network.HapticHelper
import com.sarama.motor.ui.theme.isCockpitDarkTheme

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
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (isDark) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = if (isDark) 1.dp else 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.34f else 0.52f)
        ),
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
    icon: ImageVector,
    iconTint: Color,
    testTag: String,
    badgeText: String? = null,
    badgeColor: Color = iconTint,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.medium)
            .clickable(
                onClick = {
                    HapticHelper.vibrateTick(context, strong = false)
                    onClick()
                }
            )
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SettingsIconBadge(
            icon = icon,
            contentDescription = title,
            tint = iconTint
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!badgeText.isNullOrBlank()) {
            Surface(
                color = badgeColor.copy(alpha = 0.15f),
                shape = CircleShape
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Buka $title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
            tint = iconTint
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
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

@Composable
internal fun VoiceSettingsDialog(
    initialStartCmd: String,
    initialStartReply: String,
    initialStopCmd: String,
    initialStopReply: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var voiceStartCmd by remember { mutableStateOf(initialStartCmd) }
    var voiceStartReply by remember { mutableStateOf(initialStartReply) }
    var voiceStopCmd by remember { mutableStateOf(initialStopCmd) }
    var voiceStopReply by remember { mutableStateOf(initialStopReply) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val cleanStartCmd = voiceStartCmd.trim()
    val cleanStopCmd = voiceStopCmd.trim()
    val canSave = cleanStartCmd.isNotEmpty() && cleanStopCmd.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Perintah & Balasan Suara") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = voiceStartCmd,
                    onValueChange = {
                        voiceStartCmd = it
                        validationError = null
                    },
                    label = { Text("Perintah Hidupkan Motor") },
                    placeholder = { Text("Contoh: hidupkan motor") },
                    isError = validationError != null && cleanStartCmd.isEmpty(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_voice_start_cmd")
                )
                OutlinedTextField(
                    value = voiceStartReply,
                    onValueChange = { voiceStartReply = it },
                    label = { Text("Balasan Saat Hidup") },
                    placeholder = { Text("Contoh: Siap, mesin dinyalakan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = voiceStopCmd,
                    onValueChange = {
                        voiceStopCmd = it
                        validationError = null
                    },
                    label = { Text("Perintah Matikan Motor") },
                    placeholder = { Text("Contoh: matikan motor") },
                    isError = validationError != null && cleanStopCmd.isEmpty(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_voice_stop_cmd")
                )
                OutlinedTextField(
                    value = voiceStopReply,
                    onValueChange = { voiceStopReply = it },
                    label = { Text("Balasan Saat Mati") },
                    placeholder = { Text("Contoh: Mesin dimatikan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!canSave) {
                        validationError = "Perintah hidupkan dan matikan motor tidak boleh kosong."
                        return@Button
                    }
                    onSave(
                        cleanStartCmd,
                        cleanStopCmd,
                        voiceStartReply.trim().ifBlank { initialStartReply },
                        voiceStopReply.trim().ifBlank { initialStopReply }
                    )
                },
                enabled = canSave,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_save_voice_settings")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Batal")
            }
        }
    )
}

