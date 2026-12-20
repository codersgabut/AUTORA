package com.sarama.autora.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sarama.autora.network.ModuleTelemetryParser
import com.sarama.autora.viewmodel.FirmwareCapabilities
import java.util.Locale

/**
 * Isolated diagnostics card section shown strictly for ESP32-C3 Motor & Car variants
 * (never shown for ESP8266 Motor).
 */
@Composable
internal fun SettingsSecurityDiagnosticsSection(
    capabilities: FirmwareCapabilities,
    moduleTempHigh: Boolean,
    moduleTempC: Float?,
    lastAlarmReason: String?
) {
    val showTempWarning = capabilities.hasTempSensor && moduleTempHigh
    val lastAlarmLabel = if (capabilities.hasLastAlarmReason) {
        ModuleTelemetryParser.formatLastAlarmReason(lastAlarmReason)
    } else {
        null
    }
    if (!showTempWarning && lastAlarmLabel == null) return

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showTempWarning) {
            val tempText = moduleTempC?.let {
                String.format(Locale.US, " (%.0f°C)", it)
            }.orEmpty()
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Peringatan Suhu Modul Tinggi$tempText — hanya peringatan, mesin & starter tetap normal.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        if (lastAlarmLabel != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Kejadian terakhir: $lastAlarmLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
