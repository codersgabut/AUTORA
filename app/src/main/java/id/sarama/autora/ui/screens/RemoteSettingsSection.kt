package id.sarama.autora.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.sarama.autora.network.LendingStatus
import id.sarama.autora.network.RemoteAccess
import id.sarama.autora.network.RfLearnOutcome
import id.sarama.autora.ui.components.SecureScreenEffect
import id.sarama.autora.ui.theme.StatusOnline
import id.sarama.autora.ui.theme.StatusOnlineLight
import id.sarama.autora.ui.theme.StatusWarning
import id.sarama.autora.ui.theme.StatusWarningLight
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import id.sarama.autora.viewmodel.RfPairingUiState
import kotlinx.coroutines.delay

/** Remote pertama dan kedua dari tiap jenis. Nomornya sama dengan yang dipakai modul (rfclear/1, rolling/hapus/2). */
internal const val REMOTE_MAIN = 1
internal const val REMOTE_SPARE = 2

private const val BUTTON_COUNT = 4
private const val LEARN_SECONDS = 15
private const val NEXT_BUTTON_DELAY_MS = 1200L
private const val ROLLING_START_WAIT_MS = 5000L

internal fun remoteName(remote: Int): String = if (remote == REMOTE_MAIN) "Utama" else "Cadangan"

/** Nomor rekam di modul: 1..4 untuk Utama, 5..8 untuk Cadangan. */
internal fun learnSlot(remote: Int, button: Int): Int = (remote - 1) * BUTTON_COUNT + button

internal fun basicButtonCount(mask: Int, remote: Int): Int = Integer.bitCount((mask shr ((remote - 1) * BUTTON_COUNT)) and 0xF)

/**
 * Antrean tombol setelah satu tombol tersimpan. Bila pengguna menekan tombol yang sama untuk dua fungsi, modul memindahkan
 * kodenya ke fungsi terakhir, jadi fungsi yang kehilangan kode dimasukkan lagi ke antrean.
 */
internal fun nextRemoteQueue(queue: List<Int>, savedBefore: Set<Int>, isRegistered: (Int) -> Boolean): List<Int> {
    val rest = queue.drop(1)
    return rest + savedBefore.filter { it != queue.firstOrNull() && it !in rest && !isRegistered(it) }.sorted()
}

/** Jenis remote yang sedang dibuka di menu. Hanya satu yang terbuka supaya menunya tetap pendek. */
internal enum class RemoteType { BASIC, ROLLING }

/** Ringkasan satu baris saat menu tertutup. [main] null = firmware lama yang belum melaporkan remotenya. */
internal fun remoteSummary(connected: Boolean, main: Boolean?, spare: Boolean, access: RemoteAccess?): String {
    if (!connected) return "Hubungkan kendaraan dulu"
    val remotes = when {
        main == null -> "Ketuk untuk melihat"
        main && spare -> "Utama + Cadangan"
        main -> "Utama terdaftar"
        spare -> "Cadangan terdaftar"
        else -> return "Belum ada. Ketuk untuk menambah"
    }
    return remotes + when (access) {
        RemoteAccess.ALWAYS -> " · boleh tanpa ponsel"
        RemoteAccess.TEMPORARY -> " · sementara tanpa ponsel"
        RemoteAccess.PHONE_REQUIRED -> " · wajib dengan ponsel"
        null -> ""
    }
}

private data class RemoteButton(val number: Int, val name: String, val usage: String)

private fun remoteButtons(isCar: Boolean): List<RemoteButton> = if (isCar) {
    listOf(
        RemoteButton(1, "Kunci", "Tekan sekali: mengunci pintu dan menyalakan alarm."),
        RemoteButton(2, "Buka", "Tekan sekali: membuka pintu."),
        RemoteButton(3, "Cari Mobil", "Tekan sekali: berbunyi dan lampu sein berkedip."),
        RemoteButton(4, "Mesin", "Tahan 2–3 detik: hidupkan atau matikan. Rem tangan harus aktif.")
    )
} else {
    listOf(
        RemoteButton(1, "Kunci", "Tekan sekali: mengunci. Tekan 2× cepat saat mesin hidup: sirene."),
        RemoteButton(2, "Buka", "Tekan sekali: membuka kunci."),
        RemoteButton(3, "Cari Motor", "Tekan sekali: berbunyi supaya mudah ditemukan."),
        RemoteButton(4, "Mesin", "Tahan 2–3 detik: hidupkan atau matikan.")
    )
}

@Composable
private fun okTint(): Color = if (isCockpitDarkTheme()) StatusOnline else StatusOnlineLight

@Composable
private fun warnTint(): Color = if (isCockpitDarkTheme()) StatusWarning else StatusWarningLight

/** Satu jenis remote di menu: tertutup hanya satu baris, isinya baru muncul setelah diketuk. */
@Composable
internal fun RemoteTypeSection(
    title: String,
    summary: String,
    hint: String,
    warning: String?,
    icon: ImageVector,
    iconTint: Color,
    expanded: Boolean,
    dimmed: Boolean = false,
    testTag: String,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .alpha(if (dimmed) 0.56f else 1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggle)
                .padding(vertical = 4.dp)
                .testTag(testTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsIconBadge(
                icon = icon,
                contentDescription = title,
                tint = if (dimmed) mutedColor else iconTint
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (dimmed) mutedColor else MaterialTheme.colorScheme.onSurface
                )
                Text(text = summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (warning != null) {
                    Text(text = warning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (expanded) "Tutup $title" else "Buka $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                content()
            }
        }
    }
}

/** Satu remote (Utama atau Cadangan). Tombol dan fungsinya baru terlihat setelah diketuk. */
@Composable
private fun RemoteRow(remote: Int, status: String, registered: Boolean, enabled: Boolean, testTag: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = remoteName(remote),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = if (registered) okTint() else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = if (registered) "Lihat" else "+ Tambah",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

private fun basicStatus(count: Int?): String = when (count) {
    null -> "Ketuk untuk melihat tombolnya"
    0 -> "Belum ada"
    BUTTON_COUNT -> "✓ Terdaftar, 4 tombol siap"
    else -> "✓ Terdaftar $count dari 4 tombol"
}

/** Remote kode tetap seperti Sonoff. Firmware lama hanya mengenal satu remote dan tidak punya izin sendiri. */
@Composable
internal fun BasicRemoteContent(
    isModuleConnected: Boolean,
    emergencyPinSet: Boolean,
    lending: LendingStatus?,
    access: RemoteAccess,
    rollingNeedsPhone: Boolean,
    onOpenRemote: (Int) -> Unit,
    onAllowWithoutPhone: () -> Unit,
    onRequirePhone: () -> Unit
) {
    val twoRemotes = lending?.supportsTwoBasicRemotes == true
    val mask = lending?.basicMask
    val mainCount = mask?.let { basicButtonCount(it, REMOTE_MAIN) }
    val spareCount = mask?.let { basicButtonCount(it, REMOTE_SPARE) } ?: 0
    RemoteRow(
        remote = REMOTE_MAIN,
        status = if (isModuleConnected) basicStatus(mainCount) else "Hubungkan kendaraan dulu",
        registered = mainCount != 0,
        enabled = isModuleConnected,
        testTag = "remote_basic_main",
        onClick = { onOpenRemote(REMOTE_MAIN) }
    )
    if (!twoRemotes) return
    RemoteRow(
        remote = REMOTE_SPARE,
        status = if (spareCount == 0 && mainCount == 0) "Daftarkan remote Utama dulu" else basicStatus(spareCount),
        registered = spareCount != 0,
        enabled = isModuleConnected && (spareCount != 0 || mainCount != 0),
        testTag = "remote_basic_spare",
        onClick = { onOpenRemote(REMOTE_SPARE) }
    )
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    val allowed = access != RemoteAccess.PHONE_REQUIRED
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Boleh tanpa ponsel",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = when {
                    !emergencyPinSet -> "Saat ini boleh, karena PIN Darurat belum dibuat."
                    access == RemoteAccess.TEMPORARY ->
                        "Boleh sementara, sisa ${formatRemainingMinutes(lending.rfNoPhoneMin)}."
                    allowed -> "Remote ini bisa membuka dan menghidupkan walau ponsel Anda tidak ada."
                    rollingNeedsPhone -> "Buka dan Mesin hanya bekerja saat ponsel Anda dekat. Menyalakan ini juga mengizinkan Remote Terenkripsi tanpa ponsel."
                    else -> "Buka dan Mesin hanya bekerja saat ponsel Anda dekat. Kunci dan Cari selalu bekerja."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = allowed,
            enabled = isModuleConnected,
            onCheckedChange = { if (it) onAllowWithoutPhone() else onRequirePhone() },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("remote_basic_without_phone")
        )
    }
}

/** Remote rolling code (HCS300/HCS301), maksimal dua. */
@Composable
internal fun RollingRemoteContent(
    isModuleConnected: Boolean,
    lending: LendingStatus,
    onOpenRemote: (Int) -> Unit,
    onEraseAll: () -> Unit
) {
    val hasMain = lending.isRollingRegistered(REMOTE_MAIN)
    for (remote in listOf(REMOTE_MAIN, REMOTE_SPARE)) {
        val registered = lending.isRollingRegistered(remote)
        RemoteRow(
            remote = remote,
            status = when {
                !isModuleConnected -> "Hubungkan kendaraan dulu"
                registered -> "✓ Terdaftar, 4 tombol siap"
                remote == REMOTE_SPARE && !hasMain -> "Daftarkan remote Utama dulu"
                else -> "Belum ada"
            },
            registered = registered,
            enabled = isModuleConnected && (registered || remote == REMOTE_MAIN || hasMain),
            testTag = "remote_rolling_${if (remote == REMOTE_MAIN) "main" else "spare"}",
            onClick = { onOpenRemote(remote) }
        )
    }
    // Firmware lama hanya bisa menghapus semuanya sekaligus
    if (lending.rollMask == null && lending.rollCount > 0) {
        OutlinedButton(
            onClick = onEraseAll,
            enabled = isModuleConnected,
            modifier = Modifier.fillMaxWidth().testTag("rolling_erase")
        ) { Text("Hapus semua remote terenkripsi") }
    }
}

/** Sebelum mendaftarkan remote biasa: tanpa PIN Darurat, remote yang disalin bisa membuka kendaraan kapan saja. */
@Composable
internal fun BasicRemotePinDialog(isCar: Boolean, onCreatePin: () -> Unit, onLater: () -> Unit, onDismiss: () -> Unit) {
    val vehicle = if (isCar) "mobil" else "motor"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat PIN Darurat dulu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sinyal remote biasa bisa disalin orang lain. Dengan PIN Darurat, remote ini hanya bisa membuka $vehicle saat ponsel Anda dekat.")
                Text("Bila ponsel mati, Anda tetap bisa masuk dengan PIN.")
                Text("Tanpa PIN, siapa pun yang menyalin remote bisa membuka dan menghidupkan $vehicle Anda.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = onCreatePin, modifier = Modifier.testTag("remote_create_pin")) { Text("Buat PIN Darurat") }
        },
        dismissButton = {
            TextButton(onClick = onLater, modifier = Modifier.testTag("remote_pin_later")) { Text("Nanti saja") }
        }
    )
}

/** Yang harus dibereskan dulu sebelum remote bisa didaftarkan atau dihapus. null = siap. */
internal fun remotePrerequisite(isCar: Boolean, connected: Boolean, locked: Boolean, ignitionOn: Boolean): String? = when {
    !connected -> "Hubungkan ${if (isCar) "mobil" else "motor"} dulu."
    locked -> "Buka kunci ${if (isCar) "mobil" else "motor"} dulu (Mode Normal)."
    ignitionOn -> "Matikan mesin dan kontak dulu."
    else -> null
}

@Composable
private fun NoticeCard(tint: Color, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = tint.copy(alpha = 0.13f), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}

@Composable
private fun NoticeText(text: String, bold: Boolean = false) {
    Text(
        text = text,
        style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
        fontWeight = if (bold) FontWeight.Bold else null,
        color = MaterialTheme.colorScheme.onSurface
    )
}

/** [onChange] null = tombol ini tidak bisa diganti sendiri-sendiri (rolling code, atau sedang merekam). */
@Composable
private fun ButtonRow(button: RemoteButton, registered: Boolean, waiting: Boolean, onChange: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = when {
                    waiting -> "➤ ${button.name}"
                    registered -> "✓ ${button.name}"
                    else -> button.name
                },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    waiting -> warnTint()
                    registered -> okTint()
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
            Text(text = button.usage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onChange != null) {
            TextButton(onClick = onChange, modifier = Modifier.testTag("remote_button_${button.number}")) {
                Text(if (registered) "Ganti" else "Rekam")
            }
        }
    }
}

@Composable
private fun RemoteOffWarning() {
    Text(
        text = "Remote Fisik sedang dimatikan. Nyalakan di Setelan → Perangkat → Remote supaya remote bekerja.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error
    )
}

@Composable
private fun DeleteRemoteButton(label: String, enabled: Boolean, onDelete: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    if (!confirm) {
        TextButton(
            onClick = { confirm = true },
            enabled = enabled,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().testTag("remote_delete")
        ) { Text(label) }
        return
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { confirm = false }, modifier = Modifier.weight(1f)) { Text("Batal") }
        Button(
            onClick = {
                confirm = false
                onDelete()
            },
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            ),
            modifier = Modifier.weight(1f).testTag("remote_delete_confirm")
        ) { Text("Ya, hapus") }
    }
}

/** Empat tombol satu remote biasa: dipandu satu per satu, atau diganti satu saja. */
@Composable
internal fun BasicRemoteDialog(
    remote: Int,
    isCar: Boolean,
    isModuleConnected: Boolean,
    locked: Boolean,
    ignitionOn: Boolean,
    supportsTwoRemotes: Boolean,
    openToAnyone: Boolean,
    rfState: RfPairingUiState,
    onRefreshState: (Boolean) -> Unit,
    onStartLearnSlot: (Int) -> Unit,
    onCancelLearn: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val snap = rfState.snapshot
    val buttons = remember(isCar) { remoteButtons(isCar) }
    val prerequisite = remotePrerequisite(isCar, isModuleConnected, locked || snap.modeAman, ignitionOn || snap.kontakOn)
    fun registered(button: Int) = snap.codeOf(learnSlot(remote, button)) > 0L

    var queue by remember(remote) { mutableStateOf(emptyList<Int>()) }
    var saved by remember(remote) { mutableStateOf(emptySet<Int>()) }
    var advancing by remember(remote) { mutableStateOf(false) }
    var handledOutcome by remember(remote) { mutableIntStateOf(rfState.outcomeId) }
    val current = queue.firstOrNull()?.let { number -> buttons.first { it.number == number } }
    val learning = snap.learningSlot in 1..BUTTON_COUNT * 2

    LaunchedEffect(isModuleConnected) {
        if (!isModuleConnected) return@LaunchedEffect
        onRefreshState(false)
        while (true) {
            delay(850L)
            onRefreshState(true)
        }
    }

    LaunchedEffect(rfState.outcomeId) {
        if (rfState.outcomeId == handledOutcome) return@LaunchedEffect
        handledOutcome = rfState.outcomeId
        val button = queue.firstOrNull() ?: return@LaunchedEffect
        if (rfState.outcome != RfLearnOutcome.SAVED) return@LaunchedEffect
        val next = nextRemoteQueue(queue, saved, ::registered)
        saved = saved + button
        queue = next
        if (next.isNotEmpty()) {
            advancing = true
            delay(NEXT_BUTTON_DELAY_MS) // Beri waktu melepas tombol dan membaca tombol berikutnya
            advancing = false
            queue.firstOrNull()?.let { onStartLearnSlot(learnSlot(remote, it)) }
        }
    }

    fun start(numbers: List<Int>) {
        saved = emptySet()
        advancing = false
        queue = numbers
        onStartLearnSlot(learnSlot(remote, numbers.first()))
    }

    fun stop() {
        // Modul bisa sudah mulai merekam walau jawabannya belum sampai ke HP
        val starting = queue.isNotEmpty() && !advancing && rfState.outcome == null
        queue = emptyList()
        advancing = false
        if (learning || starting) onCancelLearn()
    }

    val registeredCount = buttons.count { registered(it.number) }
    AlertDialog(
        onDismissRequest = {
            stop()
            onDismiss()
        },
        title = { Text(if (supportsTwoRemotes) "Remote Biasa · ${remoteName(remote)}" else "Remote Biasa") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    prerequisite != null -> NoticeCard(warnTint()) { NoticeText(prerequisite, bold = true) }
                    current != null && learning -> NoticeCard(warnTint()) {
                        NoticeText("Tekan ${if (supportsTwoRemotes) "2 kali " else ""}tombol di remote untuk: ${current.name}", bold = true)
                        if (supportsTwoRemotes) NoticeText("Tekan, lepas, lalu tekan lagi tombol yang sama.")
                        NoticeText("Bebas tombol yang mana, asal belum dipakai untuk fungsi lain.")
                        LinearProgressIndicator(
                            progress = { (snap.learnRemainingSec / LEARN_SECONDS.toFloat()).coerceIn(0f, 1f) },
                            color = warnTint(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (queue.size > 1) {
                                TextButton(
                                    onClick = {
                                        queue = queue.drop(1)
                                        onStartLearnSlot(learnSlot(remote, queue.first()))
                                    },
                                    modifier = Modifier.testTag("remote_skip")
                                ) { Text("Lewati") }
                            }
                            TextButton(onClick = ::stop, modifier = Modifier.testTag("remote_stop")) { Text("Berhenti") }
                        }
                    }
                    current != null && advancing -> NoticeCard(okTint()) {
                        NoticeText("✓ Tersimpan. Lepas tombolnya.", bold = true)
                        NoticeText("Berikutnya: ${current.name}")
                    }
                    current != null && (rfState.outcome != null || rfState.isError) -> NoticeCard(MaterialTheme.colorScheme.error) {
                        NoticeText("${current.name} belum tersimpan", bold = true)
                        NoticeText(rfState.statusMessage ?: "Coba lagi.")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onStartLearnSlot(learnSlot(remote, current.number)) },
                                modifier = Modifier.testTag("remote_retry")
                            ) { Text("Coba lagi") }
                            TextButton(onClick = ::stop) { Text("Berhenti") }
                        }
                    }
                    current != null -> NoticeCard(warnTint()) { NoticeText("Menyiapkan…", bold = true) }
                    saved.isNotEmpty() -> NoticeCard(okTint()) {
                        NoticeText("✓ Selesai. $registeredCount dari 4 tombol terdaftar.", bold = true)
                        NoticeText("Coba tekan tombol Cari untuk memastikan remote bekerja.")
                    }
                    rfState.isError && rfState.statusMessage != null ->
                        NoticeCard(MaterialTheme.colorScheme.error) { NoticeText(rfState.statusMessage) }
                    registeredCount == 0 -> NoticeCard(MaterialTheme.colorScheme.primary) {
                        NoticeText("Pegang remotenya dekat kendaraan. Anda akan dipandu untuk 4 tombol, satu per satu.")
                    }
                }
                if (prerequisite == null && queue.isEmpty() && registeredCount < BUTTON_COUNT) {
                    FilledTonalButton(
                        onClick = { start(buttons.map { it.number }.filterNot(::registered)) },
                        enabled = !rfState.isLoading,
                        modifier = Modifier.fillMaxWidth().testTag("remote_register_all")
                    ) { Text(if (registeredCount == 0) "Mulai daftarkan" else "Lengkapi tombol yang belum") }
                }
                buttons.forEach { button ->
                    ButtonRow(
                        button = button,
                        registered = registered(button.number),
                        waiting = current?.number == button.number,
                        onChange = if (prerequisite == null && queue.isEmpty()) ({ start(listOf(button.number)) }) else null
                    )
                }
                if (isModuleConnected && !snap.remoteOn) RemoteOffWarning()
                if (openToAnyone) {
                    Text(
                        text = "PIN Darurat belum dibuat, jadi remote ini bisa membuka kendaraan tanpa ponsel Anda. Buat PIN di Setelan → Keamanan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (registeredCount > 0 && queue.isEmpty()) {
                    DeleteRemoteButton("Hapus remote ini", enabled = prerequisite == null) {
                        saved = emptySet()
                        onDelete()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    stop()
                    onDismiss()
                },
                modifier = Modifier.testTag("remote_close")
            ) { Text("Tutup") }
        }
    )
}

private enum class RollingStep { ENTER_KEY, STARTING, LEARNING, DONE, FAILED, REJECTED }

/** Satu remote rolling code: masukkan kunci dari kartu, lalu tekan 4 tombol sesuai urutan yang diminta modul. */
@Composable
internal fun RollingRemoteDialog(
    remote: Int,
    isCar: Boolean,
    isModuleConnected: Boolean,
    locked: Boolean,
    ignitionOn: Boolean,
    remoteOn: Boolean,
    lending: LendingStatus,
    onStart: (key: String) -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    SecureScreenEffect(enabled = true)
    val buttons = remember(isCar) { remoteButtons(isCar) }
    val registered = lending.isRollingRegistered(remote)
    val prerequisite = remotePrerequisite(isCar, isModuleConnected, locked, ignitionOn)
    var key by remember(remote) { mutableStateOf("") }
    var step by remember(remote) {
        mutableStateOf(
            when {
                lending.rollLearn > 0 -> RollingStep.LEARNING
                registered -> RollingStep.DONE
                else -> RollingStep.ENTER_KEY
            }
        )
    }
    val waitingFor = if (step == RollingStep.LEARNING) lending.rollLearn else 0

    LaunchedEffect(lending.rollLearn, registered) {
        when {
            lending.rollLearn > 0 -> step = RollingStep.LEARNING
            step == RollingStep.LEARNING || step == RollingStep.STARTING -> when {
                registered -> step = RollingStep.DONE
                step == RollingStep.LEARNING -> step = RollingStep.FAILED
            }
        }
    }
    LaunchedEffect(step) {
        if (step == RollingStep.STARTING) {
            delay(ROLLING_START_WAIT_MS)
            step = RollingStep.REJECTED
        }
    }

    fun close() {
        if (step == RollingStep.LEARNING || step == RollingStep.STARTING) onCancel()
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = ::close,
        title = { Text("Remote Terenkripsi · ${remoteName(remote)}") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (step) {
                    RollingStep.LEARNING -> NoticeCard(warnTint()) {
                        NoticeText("Tekan tombol di remote untuk: ${buttons.getOrNull(waitingFor - 1)?.name ?: "…"}", bold = true)
                        NoticeText("Tekan sekali, lalu lepas.")
                    }
                    RollingStep.STARTING -> NoticeCard(warnTint()) { NoticeText("Menyiapkan…", bold = true) }
                    RollingStep.DONE -> NoticeCard(okTint()) {
                        NoticeText("✓ Remote terdaftar", bold = true)
                        NoticeText("Coba tekan tombol Cari untuk memastikan remote bekerja.")
                    }
                    RollingStep.FAILED -> NoticeCard(MaterialTheme.colorScheme.error) {
                        NoticeText("Remote belum terdaftar", bold = true)
                        NoticeText("Periksa lagi 16 karakter di kartu, lalu ulangi. Tiap tombol harus ditekan dalam 45 detik.")
                        if (remote == REMOTE_SPARE) NoticeText("Pastikan ini bukan remote Utama: satu remote hanya bisa didaftarkan sekali.")
                    }
                    RollingStep.REJECTED -> NoticeCard(MaterialTheme.colorScheme.error) {
                        NoticeText("Kendaraan menolak kunci ini", bold = true)
                        NoticeText("Periksa lagi 16 karakter di kartu, lalu ulangi.")
                    }
                    RollingStep.ENTER_KEY -> Unit
                }
                if (prerequisite != null && step != RollingStep.DONE) {
                    NoticeCard(warnTint()) { NoticeText(prerequisite, bold = true) }
                }
                if (step == RollingStep.ENTER_KEY || step == RollingStep.FAILED || step == RollingStep.REJECTED) {
                    Text("Ketik kunci dari kartu remote. Setelah itu Anda diminta menekan 4 tombol, satu per satu.")
                    OutlinedTextField(
                        value = key,
                        onValueChange = { input ->
                            key = input.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(16)
                        },
                        label = { Text("Kunci remote (${key.length}/16)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("rolling_key_field")
                    )
                    Button(
                        onClick = {
                            step = RollingStep.STARTING
                            onStart(key)
                        },
                        enabled = prerequisite == null && key.length == 16,
                        modifier = Modifier.fillMaxWidth().testTag("rolling_key_save")
                    ) { Text("Mulai daftarkan") }
                }
                buttons.forEach { button ->
                    ButtonRow(
                        button = button,
                        registered = step == RollingStep.DONE || button.number < waitingFor,
                        waiting = button.number == waitingFor,
                        onChange = null
                    )
                }
                if (isModuleConnected && !remoteOn) RemoteOffWarning()
                if (registered && step == RollingStep.DONE && lending.rollMask != null) {
                    DeleteRemoteButton("Hapus remote ini", enabled = isModuleConnected) {
                        onDelete()
                        onDismiss()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = ::close, modifier = Modifier.testTag("rolling_close")) {
                Text(if (step == RollingStep.LEARNING || step == RollingStep.STARTING) "Batalkan" else "Tutup")
            }
        }
    )
}
