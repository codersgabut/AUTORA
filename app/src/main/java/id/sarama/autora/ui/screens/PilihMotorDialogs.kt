package id.sarama.autora.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import id.sarama.autora.ui.components.SaramaDesignTokens
import id.sarama.autora.ui.theme.JetBrainsMonoFamily
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import id.sarama.autora.data.LocalPhotoHelper
import id.sarama.autora.data.MotorEntity
import id.sarama.autora.data.rememberBundledDrawableBitmap
import id.sarama.autora.data.rememberMotorPhotoBitmap
import id.sarama.autora.network.NetworkValidator
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun MotorEditorDialog(
    initialMotor: MotorEntity?,
    defaultSerial: String,
    onDismiss: () -> Unit,
    onSave: (MotorEntity) -> Unit,
    onSuppressNextBackgroundLock: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tokens = id.sarama.autora.ui.theme.LocalCockpitDesignTokens.current
    val categories = listOf("Matic", "Maxi Matic", "Sport", "Bebek", "Listrik", "Mobil", "SUV / MPV")
    val motorKey = initialMotor?.id
    var name by remember(motorKey) { mutableStateOf(initialMotor?.name ?: "") }
    var brandModel by remember(motorKey) { mutableStateOf(initialMotor?.brandModel ?: "") }
    var plate by remember(motorKey) { mutableStateOf(initialMotor?.plateNumber ?: "") }
    var category by remember(motorKey) {
        mutableStateOf(initialMotor?.category ?: if (tokens.isCarMode) "Mobil" else "Matic")
    }
    var ipAddress by remember(motorKey) {
        mutableStateOf(
            initialMotor?.ipAddress?.trim()?.takeIf { NetworkValidator.isPrivateLanIp(it) }
                ?: "192.168.43.100"
        )
    }
    var port by remember(motorKey) {
        mutableStateOf(
            (initialMotor?.port?.takeIf { NetworkValidator.isValidPort(it) } ?: 80).toString()
        )
    }
    var serialNumber by remember(motorKey) { mutableStateOf("") }
    var showSerial by remember(motorKey) { mutableStateOf(false) }
    var isManualTransmission by remember(motorKey) { mutableStateOf(initialMotor?.isManualTransmission ?: false) }
    var lastOilChangeDate by remember(motorKey) { mutableStateOf(initialMotor?.lastOilChangeDate ?: "") }
    var oilIntervalMonths by remember(motorKey) {
        mutableStateOf(
            initialMotor?.oilIntervalMonths
                ?: if (id.sarama.autora.ui.components.SaramaDesignTokens.isCarCategory(initialMotor?.category ?: if (tokens.isCarMode) "Mobil" else "Matic")) 6 else 2
        )
    }
    var stnkDueDate by remember(motorKey) { mutableStateOf(initialMotor?.stnkDueDate ?: "") }
    var serviceNotes by remember(motorKey) { mutableStateOf(initialMotor?.serviceNotes ?: "") }
    val originalPhotoPath = remember(motorKey) { initialMotor?.photoPath ?: "" }
    var photoPath by remember(motorKey) { mutableStateOf(originalPhotoPath) }
    var isSavingPhoto by remember { mutableStateOf(false) }
    var validationError by remember(motorKey) { mutableStateOf<String?>(null) }
    val handleDismiss: () -> Unit = {
        if (photoPath.isNotBlank() && photoPath != originalPhotoPath) {
            LocalPhotoHelper.deletePhotoFile(photoPath)
        }
        onDismiss()
    }

    val isCarSelected = id.sarama.autora.ui.components.SaramaDesignTokens.isCarCategory(category)
    val defaultHeroRes = if (isCarSelected) {
        id.sarama.autora.ui.theme.heroDrawableForCarTheme(tokens.carTheme, darkTheme = tokens.isDark)
    } else {
        id.sarama.autora.ui.theme.heroDrawableForMotorTheme(tokens.motorTheme, darkTheme = tokens.isDark)
    }
    val previewBitmap by rememberMotorPhotoBitmap(
        photoPath = photoPath,
        maxDimension = 480
    )
    val defaultPreviewBitmap by rememberBundledDrawableBitmap(
        resId = defaultHeroRes,
        maxDimension = 480,
        enabled = previewBitmap == null
    )
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isSavingPhoto = true
            scope.launch {
                val replacePrevious = if (photoPath.isNotBlank() && photoPath != originalPhotoPath) photoPath else ""
                val savedPath = LocalPhotoHelper.savePickedPhotoToInternal(
                    context = context,
                    uri = uri,
                    previousPath = replacePrevious
                )
                if (savedPath != null) {
                    photoPath = savedPath
                }
                isSavingPhoto = false
            }
        }
    }

    val savedSerialOriginal = remember(initialMotor?.id, defaultSerial) {
        initialMotor?.serialNumber?.takeIf { it.isNotBlank() } ?: defaultSerial
    }
    val hasLockedSerial = savedSerialOriginal.trim().length >= 6
    val vehicleWord = if (isCarSelected) "mobil" else "motor"
    val serialHelper = when {
        serialNumber.isBlank() && hasLockedSerial ->
            "Kode aktif (${NetworkValidator.maskSerialNumber(savedSerialOriginal)}) terkunci demi keamanan. Kosongkan jika tetap."
        serialNumber.isBlank() ->
            "8–20 karakter (min. 6 untuk unit lama), wajib cocok dengan perangkat $vehicleWord"
        serialNumber.trim().length < 6 ->
            "Kode kurang dari 6 karakter (${serialNumber.trim().length}/6)"
        else ->
            "Valid • Kode Perangkat baru siap disimpan untuk $vehicleWord ini"
    }

    ModalBottomSheet(
        onDismissRequest = handleDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (initialMotor == null) "Tambah Profil Kendaraan" else "Ubah Profil Kendaraan",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                val cleanPlatePreview = plate.trim().uppercase()
                if (cleanPlatePreview.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (tokens.isDark) androidx.compose.ui.graphics.Color(0xFF090D14) else androidx.compose.ui.graphics.Color.White,
                        border = BorderStroke(
                            1.dp,
                            if (tokens.isDark) androidx.compose.ui.graphics.Color(0xFF475569) else androidx.compose.ui.graphics.Color(0xFF0F172A)
                        )
                    ) {
                        Text(
                            text = cleanPlatePreview,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                letterSpacing = 0.7.sp
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (tokens.isDark) androidx.compose.ui.graphics.Color(0xFFF8FAFC) else androidx.compose.ui.graphics.Color(0xFF0F172A),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Zero-Permission Photo Picker Preview & Controls
                Surface(
                    shape = SaramaDesignTokens.SubCardShape,
                    color = if (tokens.isDark) androidx.compose.ui.graphics.Color(0xFF0B0D12) else androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(124.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val displayPreview = previewBitmap ?: defaultPreviewBitmap
                        if (displayPreview != null) {
                            Image(
                                bitmap = displayPreview,
                                contentDescription = if (previewBitmap != null) "Pratinjau foto kendaraan" else "Ilustrasi kendaraan bawaan",
                                contentScale = if (previewBitmap != null) ContentScale.Crop else ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (isSavingPhoto) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            onSuppressNextBackgroundLock()
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isSavingPhoto,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_pick_motor_photo")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = "Pilih foto kendaraan dari galeri",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pilih Foto", style = MaterialTheme.typography.labelMedium)
                    }
                    if (photoPath.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                if (photoPath != originalPhotoPath) {
                                    LocalPhotoHelper.deletePhotoFile(photoPath)
                                }
                                photoPath = ""
                            },
                            modifier = Modifier.testTag("btn_reset_motor_photo")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RestartAlt,
                                contentDescription = "Reset foto bawaan",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Bawaan", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Profil") },
                    placeholder = { Text(if (isCarSelected) "Contoh: Avanza Harian" else "Contoh: Vario Harian") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_motor_name")
                )
                OutlinedTextField(
                    value = brandModel,
                    onValueChange = { brandModel = it },
                    label = { Text("Merek & Tipe") },
                    placeholder = { Text(if (isCarSelected) "Toyota Avanza / Honda HRV" else "Honda Vario 160") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = plate,
                    onValueChange = { plate = it },
                    label = { Text("Nomor Polisi (Opsional)") },
                    placeholder = { Text("B 1234 XYZ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Kategori",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }


                OutlinedTextField(
                    value = serialNumber,
                    onValueChange = { next ->
                        serialNumber = next.filter { ch -> ch.isLetterOrDigit() }.uppercase().take(20)
                    },
                    label = {
                        Text(if (hasLockedSerial) "Ganti Kode Perangkat (Opsional)" else "Kode Perangkat (Per Kendaraan)")
                    },
                    placeholder = {
                        Text(
                            if (hasLockedSerial) {
                                "Terkunci (${NetworkValidator.maskSerialNumber(savedSerialOriginal)})"
                            } else {
                                "8–20 karakter (min. 6 untuk unit lama)"
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val pasted = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
                                        ?.coerceToText(context)?.toString().orEmpty()
                                        .filter { ch -> ch.isLetterOrDigit() }.uppercase().take(20)
                                    if (pasted.isNotEmpty()) serialNumber = pasted
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_paste_motor_serial")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentPaste,
                                    contentDescription = "Tempel Kode Perangkat"
                                )
                            }
                            IconButton(
                                onClick = { showSerial = !showSerial },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_toggle_motor_serial_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showSerial) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showSerial) "Sembunyikan Kode Perangkat" else "Tampilkan Kode Perangkat"
                                )
                            }
                        }
                    },
                    visualTransformation = if (showSerial) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    supportingText = { Text(serialHelper) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        capitalization = KeyboardCapitalization.Characters
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_motor_serial")
                )

                // Per-Vehicle Installed Hardware Capabilities (Custom Cockpit)
                if (isCarSelected) {
                    Text(
                        text = "Fitur Aktif di Mobil (Autora - Mobil)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Kunci Sentral (Buka/Kunci Pintu), Pengaman Rem, Sensor Pintu, ACC / Audio, Kedip Sein Otomatis, dan Sirene Mobil aktif otomatis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }

                // Pilihan Transmisi Universal (Matic / Manual)
                Text(
                    text = "Transmisi Kendaraan",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isManualTransmission,
                        onClick = { isManualTransmission = false },
                        leadingIcon = if (!isManualTransmission) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = {
                            Text(
                                text = "Matic / Otomatis",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("chip_trans_matic")
                    )
                    FilterChip(
                        selected = isManualTransmission,
                        onClick = { isManualTransmission = true },
                        leadingIcon = if (isManualTransmission) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = {
                            Text(
                                text = "Manual (Gigi)",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("chip_trans_manual")
                    )
                }
                if (isManualTransmission) {
                    Text(
                        text = "Pengaman aktif: konfirmasi gigi Netral sebelum Start Jarak Jauh / Pemanasan Mesin.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "Pengingat Perawatan (Opsional)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                val openDatePicker: (String, (String) -> Unit) -> Unit = { currentIso, onPicked ->
                    val parsed = id.sarama.autora.data.VehicleMaintenancePolicy.parseIsoDate(currentIso)
                    val cal = java.util.Calendar.getInstance()
                    val initY = parsed?.first ?: cal.get(java.util.Calendar.YEAR)
                    val initM = (parsed?.second ?: (cal.get(java.util.Calendar.MONTH) + 1)) - 1
                    val initD = parsed?.third ?: cal.get(java.util.Calendar.DAY_OF_MONTH)
                    android.app.DatePickerDialog(
                        context,
                        { _, year, month0, dayOfMonth ->
                            onPicked(
                                id.sarama.autora.data.VehicleMaintenancePolicy.formatIsoDate(
                                    year, month0 + 1, dayOfMonth
                                )
                            )
                        },
                        initY,
                        initM,
                        initD
                    ).show()
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { openDatePicker(lastOilChangeDate) { lastOilChangeDate = it } },
                        shape = SaramaDesignTokens.ControlShape,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("btn_pick_oil_date")
                    ) {
                        val oilText = id.sarama.autora.data.VehicleMaintenancePolicy.formatDisplayDate(lastOilChangeDate)
                        Text(
                            text = if (oilText != null) "Oli: $oilText" else "Ganti Oli Terakhir",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                    TextButton(
                        onClick = { lastOilChangeDate = id.sarama.autora.data.VehicleMaintenancePolicy.todayIso() },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Hari Ini", style = MaterialTheme.typography.labelSmall)
                    }
                    if (lastOilChangeDate.isNotBlank()) {
                        TextButton(
                            onClick = { lastOilChangeDate = "" },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Hapus", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 2, 3, 6).forEach { months ->
                        FilterChip(
                            selected = oilIntervalMonths == months,
                            onClick = { oilIntervalMonths = months },
                            label = {
                                Text(
                                    text = "$months Bln",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { openDatePicker(stnkDueDate) { stnkDueDate = it } },
                        shape = SaramaDesignTokens.ControlShape,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("btn_pick_stnk_date")
                    ) {
                        val stnkText = id.sarama.autora.data.VehicleMaintenancePolicy.formatDisplayDate(stnkDueDate)
                        Text(
                            text = if (stnkText != null) "STNK: $stnkText" else "Jatuh Tempo Pajak STNK",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                    if (stnkDueDate.isNotBlank()) {
                        TextButton(
                            onClick = { stnkDueDate = "" },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Hapus", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                OutlinedTextField(
                    value = serviceNotes,
                    onValueChange = { serviceNotes = it.take(80) },
                    label = { Text("Catatan Servis (Opsional)") },
                    placeholder = { Text("Contoh: Oli 10W-40 + filter oli") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_service_notes")
                )

                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = handleDismiss,
                    shape = SaramaDesignTokens.ControlShape,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = {
                        val cleanName = name.trim()
                        val cleanIp = ipAddress.trim()
                        val parsedPort = port.trim().toIntOrNull()
                        val cleanSerial = serialNumber.trim()
                        val err = when {
                            cleanName.isEmpty() -> "Nama profil kendaraan wajib diisi."
                            !NetworkValidator.isPrivateLanIp(cleanIp) ->
                                "Alamat koneksi jaringan lokal tidak valid."
                            parsedPort == null || !NetworkValidator.isValidPort(parsedPort) ->
                                "Nomor jalur koneksi tidak valid."
                            cleanSerial.isNotEmpty() && cleanSerial.length < 6 ->
                                "Kode Perangkat minimal 8 karakter (min. 6 untuk unit lama), atau kosongkan untuk memakai kode utama."
                            else -> null
                        }
                        if (err != null) {
                            validationError = err
                            return@Button
                        }
                        validationError = null
                        val saved = (initialMotor ?: MotorEntity(
                            name = cleanName,
                            brandModel = brandModel.trim(),
                            plateNumber = plate.trim(),
                            category = category
                        )).copy(
                            name = cleanName,
                            brandModel = brandModel.trim().ifEmpty { category },
                            plateNumber = plate.trim(),
                            category = category,
                            ipAddress = cleanIp,
                            port = parsedPort ?: 80,
                            serialNumber = if (cleanSerial.isEmpty() && hasLockedSerial) {
                                initialMotor?.serialNumber?.takeIf { it.isNotBlank() } ?: savedSerialOriginal
                            } else {
                                cleanSerial
                            },
                            photoPath = photoPath,
                            isManualTransmission = isManualTransmission,
                            lastOilChangeDate = lastOilChangeDate.trim(),
                            oilIntervalMonths = oilIntervalMonths.coerceIn(1, 24),
                            stnkDueDate = stnkDueDate.trim(),
                            serviceNotes = serviceNotes.trim(),
                            hasAlarmModule = false,
                            hasAutoStartModule = true
                        )
                        onSave(saved)
                    },
                    shape = SaramaDesignTokens.ControlShape,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("btn_save_motor_dialog")
                ) {
                    Text("Simpan")
                }
            }
        }
    }
}
