package id.sarama.autora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.sarama.autora.ui.components.SecureScreenEffect

@Composable
internal fun EmergencyPinDialog(
    isAlreadySet: Boolean,
    isModuleConnected: Boolean,
    isCar: Boolean = false,
    onConfirmPin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    SecureScreenEffect(enabled = true)
    var pinDigits by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Password,
                contentDescription = if (isCar) "PIN Darurat Tombol Start" else "PIN Darurat Tombol Starter",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = when {
                    isCar && isAlreadySet -> "Ubah PIN Darurat Tombol Start"
                    isCar -> "Atur PIN Darurat Tombol Start"
                    isAlreadySet -> "Ubah PIN Darurat Tombol Starter"
                    else -> "Atur PIN Darurat Tombol Starter"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isCar) {
                        "Pilih 4 digit angka (1–5). Untuk membuka darurat saat Mode Aman: injak rem + tahan Tombol Start 3 detik, lalu lepas rem & ketuk 4 digit PIN Anda."
                    } else {
                        "Pilih 4 digit angka (1–5) yang mudah diingat. PIN disimpan aman di memori perangkat dan tidak ditampilkan ulang."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // 4 visual digit slots
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emerg_pin_slots"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (idx in 0 until 4) {
                        val ch = pinDigits.getOrNull(idx)
                        val isActiveSlot = idx == pinDigits.length
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (ch != null) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .border(
                                    width = if (isActiveSlot) 2.dp else 1.dp,
                                    color = if (isActiveSlot) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ch?.toString() ?: "–",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (ch != null) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // 5 tactile keypad buttons restricted strictly to digits 1..5
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (digit in 1..5) {
                        FilledTonalButton(
                            onClick = {
                                if (pinDigits.length < 4) {
                                    pinDigits += digit.toString()
                                }
                            },
                            enabled = pinDigits.length < 4,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("emerg_pin_digit_$digit")
                        ) {
                            Text(
                                text = digit.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Reset & Backspace actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { pinDigits = "" },
                        enabled = pinDigits.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("emerg_pin_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = "Ulangi PIN",
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = " Ulang",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (pinDigits.isNotEmpty()) {
                                pinDigits = pinDigits.dropLast(1)
                            }
                        },
                        enabled = pinDigits.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("emerg_pin_backspace_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Hapus 1 digit",
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = " Hapus",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Compact emergency usage instruction card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Cara pakai darurat (Mode Aman & kontak OFF):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = if (isCar) {
                                "1. Injak pedal rem, lalu tahan Tombol Start 3 detik (1× bunyi panjang).\n" +
                                    "2. Lepas rem, ketuk angka 1–5 sesuai tiap digit PIN (jeda ~1,4 detik antar digit, 1× bunyi tiap digit diterima).\n" +
                                    "3. Jika cocok (2× bunyi), mobil terbuka untuk 1 perjalanan. Salah 3× terkunci 5 menit, lalu makin lama."
                            } else {
                                "1. Tahan tombol starter 4 detik (1× bunyi panjang).\n" +
                                    "2. Ketuk angka 1–5 sesuai tiap digit PIN (jeda ~1,4 detik antar digit, 1× bunyi tiap digit diterima).\n" +
                                    "3. Jika cocok (2× bunyi), motor terbuka untuk 1 perjalanan. Salah 3× terkunci 5 menit, lalu makin lama."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmPin(pinDigits) },
                enabled = isModuleConnected && pinDigits.length == 4,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("emerg_pin_save_button")
            ) {
                Text("Simpan PIN")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("emerg_pin_cancel_button")
            ) {
                Text("Batal")
            }
        }
    )
}
