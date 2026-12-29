package id.sarama.autora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import id.sarama.autora.network.HapticHelper
import kotlinx.coroutines.launch

/** Satu pilihan di lembar setelan. [description] kosong bila judulnya sudah cukup jelas. */
internal data class SettingsOption<T>(
    val value: T,
    val title: String,
    val description: String = "",
    val testTag: String
)

/**
 * Lembar dari bawah layar untuk satu setelan. [content] menerima `close`: menutup lembar dulu, baru menjalankan aksinya,
 * supaya verifikasi pemilik dan pesan hasil tidak tertutup lembar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSheet(
    title: String,
    description: String,
    lockedNote: String?,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.(close: (() -> Unit) -> Unit) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val close: (() -> Unit) -> Unit = { action ->
        if (!closing) {
            closing = true
            scope.launch {
                try {
                    sheetState.hide()
                } finally {
                    onDismiss()
                    action()
                }
            }
        }
    }
    // Lembar berada di atas layar kunci aplikasi, jadi harus sudah tertutup saat aplikasi dibuka lagi
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { onDismiss() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            if (description.isNotBlank()) SheetText(description)
            if (lockedNote != null) SheetText(lockedNote, MaterialTheme.colorScheme.error)
            content(close)
        }
    }
}

@Composable
internal fun SheetText(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = color)
}

/**
 * Daftar pilihan. [selected] null berarti tidak ada pilihan yang sedang berlaku, misalnya lama peminjaman.
 * Mengetuk pilihan yang sudah berlaku hanya menutup lembar.
 */
@Composable
internal fun <T> SettingsOptionList(
    options: List<SettingsOption<T>>,
    selected: T?,
    enabled: Boolean,
    close: (() -> Unit) -> Unit,
    onSelect: (T) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { option ->
            val isSelected = option.value == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .alpha(if (enabled) 1f else 0.56f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
                    )
                    .selectable(selected = isSelected, enabled = enabled, role = Role.RadioButton) {
                        HapticHelper.vibrateTick(context, strong = false)
                        close { if (!isSelected) onSelect(option.value) }
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag(option.testTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val textColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = option.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor
                    )
                    if (option.description.isNotBlank()) {
                        Text(
                            text = option.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSelected) textColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

/** Baris setelan yang hanya menampilkan nilai saat ini. Isinya muncul di lembar setelah baris diketuk. */
@Composable
internal fun SettingsSheetRow(
    title: String,
    value: String,
    icon: ImageVector?,
    iconTint: Color,
    testTag: String,
    description: String = "",
    lockedNote: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    content: @Composable ColumnScope.(close: (() -> Unit) -> Unit) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    SettingsNavRow(
        title = title,
        subtitle = value,
        icon = icon,
        iconTint = iconTint,
        testTag = testTag,
        subtitleColor = valueColor,
        dimmed = lockedNote != null,
        onClick = { open = true }
    )
    if (open) {
        SettingsSheet(
            title = title,
            description = description,
            lockedNote = lockedNote,
            onDismiss = { open = false },
            content = content
        )
    }
}

/** Baris setelan dengan satu pilihan dari beberapa. [note] tampil di bawah pilihan, [warning] di atasnya. */
@Composable
internal fun <T> SettingsOptionRow(
    title: String,
    value: String,
    icon: ImageVector?,
    iconTint: Color,
    testTag: String,
    options: List<SettingsOption<T>>,
    selected: T?,
    description: String = "",
    warning: String? = null,
    note: String? = null,
    lockedNote: String? = null,
    onSelect: (T) -> Unit
) {
    SettingsSheetRow(
        title = title,
        value = value,
        icon = icon,
        iconTint = iconTint,
        testTag = testTag,
        description = description,
        lockedNote = lockedNote
    ) { close ->
        if (warning != null) SheetText(warning, MaterialTheme.colorScheme.error)
        SettingsOptionList(options, selected, enabled = lockedNote == null, close = close, onSelect = onSelect)
        if (note != null) SheetText(note)
    }
}

/** Alasan pilihan belum bisa diubah, atau null bila kendaraan terhubung. */
internal fun vehicleLockedNote(isCar: Boolean, connected: Boolean): String? =
    if (connected) null else "Hubungkan ${if (isCar) "mobil" else "motor"} untuk mengubah setelan ini."
