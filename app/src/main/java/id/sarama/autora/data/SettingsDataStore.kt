package id.sarama.autora.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.wifiMotorDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "wifi_motor_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)


enum class VehicleMode(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    AUTO("Otomatis (Kode Unit)", "Oto", "Deteksi otomatis berdasarkan kode unit perangkat: mobil atau sepeda motor"),
    MOTOR("Mode Motor", "Motor", "Tampilkan kokpit dan perintah khusus sepeda motor"),
    CAR("Mode Mobil", "Mobil", "Tampilkan kokpit dan perintah khusus mobil (ACC, Kontak, Starter, Kunci Pintu, Anti-Begal, Immobilizer)");

    companion object {
        fun fromStored(value: String?): VehicleMode =
            entries.firstOrNull { it.name == value } ?: AUTO

        fun isCarSerial(serial: String?): Boolean =
            serial?.trim()?.uppercase()?.startsWith("CAR") == true

        fun isCarCategory(category: String?): Boolean {
            val c = category?.trim()?.lowercase().orEmpty()
            return c.contains("mobil") || c.contains("car") || c.contains("suv") ||
                c.contains("mpv") || c.contains("sedan") || c.contains("pickup")
        }

        fun isCarProfile(serial: String?, category: String?): Boolean =
            isCarSerial(serial) || isCarCategory(category)

        fun resolveEffective(
            preferred: VehicleMode,
            motor: MotorEntity?,
            liveVehicleType: String = "",
            deviceSerialFallback: String = ""
        ): VehicleMode = when (preferred) {
            MOTOR -> MOTOR
            CAR -> CAR
            AUTO -> {
                val serial = motor?.serialNumber?.ifBlank { deviceSerialFallback } ?: deviceSerialFallback
                when {
                    liveVehicleType.equals("car", ignoreCase = true) -> CAR
                    isCarSerial(serial) -> CAR
                    isCarCategory(motor?.category) -> CAR
                    else -> MOTOR
                }
            }
        }
    }
}

@Immutable
data class AppSettings(
    val activeIp: String = "192.168.43.100",
    val activePort: Int = 80,
    val lastConnectedIp: String = "",
    val lastConnectedPort: Int = 80,
    val autoIpMode: Boolean = true,
    val deviceSerial: String = "",
    val vehicleMode: VehicleMode = VehicleMode.AUTO,
    val appPin: String = "",
    val appPattern: String = "",
    val preferredLockMethod: AppLockMethod = AppLockMethod.PIN,
    val requireAppPin: Boolean = false,
    val fingerprintUnlockEnabled: Boolean = false,
    val fingerprintMotorControlEnabled: Boolean = false,
    val autoLockDelay: AutoLockDelay = AutoLockDelay.SECONDS_30,
    val safeHoldButtonsEnabled: Boolean = true,
    val alarmNotificationEnabled: Boolean = true,
    val firstRunSetupCompleted: Boolean = false,
    val autoStartEnabled: Boolean = false,
    val silenceMode: Boolean = false,
    val vibrationSensorEnabled: Boolean = true,
    val hapticEnabled: Boolean = true,
    val darkTheme: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val navMenuPosition: NavMenuPosition = NavMenuPosition.BOTTOM,
    val accentTheme: AccentTheme = AccentTheme.DYNAMIC,
    val motorTheme: id.sarama.autora.ui.theme.MotorCockpitTheme = id.sarama.autora.ui.theme.MotorCockpitTheme.MOTOSPORT_CYAN,
    val carTheme: id.sarama.autora.ui.theme.CarCockpitTheme = id.sarama.autora.ui.theme.CarCockpitTheme.EXECUTIVE_CHAMPAGNE,
    val valetModeEnabled: Boolean = false,
    val keepScreenOn: Boolean = false,
    val floatingServiceRunning: Boolean = false,
    val customBackgroundPath: String = "",
    val backgroundDimLevel: Float = 0.45f,
    val lastParkingSpot: ParkingSpot? = null,
    val motorParkingSpot: ParkingSpot? = null,
    val carParkingSpot: ParkingSpot? = null,
    val lastMotorProfileId: Long = -1L,
    val lastCarProfileId: Long = -1L,
    val starterCrankMs: Int = DEFAULT_STARTER_CRANK_MS,
    val fuelPumpDelayMs: Int = DEFAULT_FUEL_PUMP_DELAY_MS,
    val lockFailedAttempts: Int = 0,
    val lockoutUntilWallMs: Long = 0L,
    val lockoutUntilElapsedMs: Long = 0L,
    val keystoreRecoveryNeeded: Boolean = false,
    val dismissedAppUpdateTag: String = "",
    val dismissedFirmwareUpdateKey: String = "",
    val vibrationSensitivityLevel: Int = 2,
    val antiBegalKeySec: Int = 0,
    val rfAllowNoPhone: Boolean = false,
    val emergencyPinSet: Boolean = false,
    val securityEventLog: List<SecurityEventEntry> = emptyList()
) {
    val hasValidSerial: Boolean
        get() = deviceSerial.length >= 6

    fun resolvedDarkTheme(systemInDark: Boolean): Boolean = themeMode.resolveIsDark(systemInDark)

    val isSerialConfigured: Boolean
        get() = hasValidSerial

    val hasAppPin: Boolean
        get() = LocalCryptoHelper.isValidStoredPin(appPin)

    val hasAppPattern: Boolean
        get() = LocalCryptoHelper.isValidStoredPattern(appPattern)

    val hasAnyAppLockCredential: Boolean
        get() = hasAppPin || hasAppPattern || fingerprintUnlockEnabled

    val effectivePrimaryLockMethod: AppLockMethod
        get() = when {
            preferredLockMethod == AppLockMethod.PATTERN && hasAppPattern -> AppLockMethod.PATTERN
            preferredLockMethod == AppLockMethod.PIN && hasAppPin -> AppLockMethod.PIN
            hasAppPattern -> AppLockMethod.PATTERN
            else -> AppLockMethod.PIN
        }

    companion object {
        const val DEFAULT_STARTER_CRANK_MS = 1000
        const val MIN_STARTER_CRANK_MS = 400
        const val MAX_STARTER_CRANK_MS = 2500
        const val DEFAULT_FUEL_PUMP_DELAY_MS = 2500
        const val MIN_FUEL_PUMP_DELAY_MS = 0
        const val MAX_FUEL_PUMP_DELAY_MS = 4000
    }
}

@Immutable
data class SecurityEventEntry(
    val timestampMs: Long,
    val vehicleLabel: String,
    val title: String,
    val severity: String = "INFO" // INFO, WARN, ALERT
) {
    fun toStoredLine(): String {
        val cleanVeh = vehicleLabel.replace("|", "/").replace("\n", " ").trim().take(24)
        val cleanTitle = title.replace("|", "/").replace("\n", " ").trim().take(120)
        val cleanSev = severity.replace("|", "").replace("\n", "").trim().take(8).ifEmpty { "INFO" }
        return "$timestampMs|$cleanVeh|$cleanSev|$cleanTitle"
    }

    companion object {
        const val MAX_ENTRIES = 20

        fun parseList(raw: String?): List<SecurityEventEntry> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.lineSequence()
                .mapNotNull { line ->
                    val parts = line.split("|", limit = 4)
                    if (parts.size < 4) return@mapNotNull null
                    val ts = parts[0].toLongOrNull() ?: return@mapNotNull null
                    SecurityEventEntry(
                        timestampMs = ts,
                        vehicleLabel = parts[1].ifBlank { "Autora" },
                        severity = parts[2].ifBlank { "INFO" },
                        title = parts[3].ifBlank { return@mapNotNull null }
                    )
                }
                .take(MAX_ENTRIES)
                .toList()
        }

        fun serializeList(items: List<SecurityEventEntry>): String =
            items.take(MAX_ENTRIES).joinToString("\n") { it.toStoredLine() }
    }
}

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val ACTIVE_IP = stringPreferencesKey("active_ip")
        val ACTIVE_PORT = intPreferencesKey("active_port")
        val LAST_CONNECTED_IP = stringPreferencesKey("last_connected_ip")
        val LAST_CONNECTED_PORT = intPreferencesKey("last_connected_port")
        val AUTO_IP_MODE = booleanPreferencesKey("auto_ip_mode")
        val DEVICE_SERIAL = stringPreferencesKey("device_serial")
        val APP_PIN = stringPreferencesKey("app_pin")
        val APP_PATTERN = stringPreferencesKey("app_pattern")
        val PREFERRED_LOCK_METHOD = stringPreferencesKey("preferred_lock_method")
        val REQUIRE_APP_PIN = booleanPreferencesKey("require_app_pin")
        val FINGERPRINT_UNLOCK = booleanPreferencesKey("fingerprint_unlock")
        val AUTO_LOCK_DELAY = stringPreferencesKey("auto_lock_delay")
        val SAFE_HOLD_BUTTONS = booleanPreferencesKey("safe_hold_buttons")
        val FINGERPRINT_MOTOR_CONTROL_ENABLED = booleanPreferencesKey("fingerprint_motor_control_enabled")
        val ALARM_NOTIFICATION = booleanPreferencesKey("alarm_notification")
        val FIRST_RUN_SETUP_COMPLETED = booleanPreferencesKey("first_run_setup_completed")
        val AUTO_START_ENABLED = booleanPreferencesKey("auto_start_enabled")
        val SILENCE_MODE = booleanPreferencesKey("silence_mode")
        val VIBRATION_SENSOR_ENABLED = booleanPreferencesKey("vibration_sensor_enabled")
        val HAPTIC_ENABLED = booleanPreferencesKey("haptic_enabled")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NAV_MENU_POSITION = stringPreferencesKey("nav_menu_position")
        val VEHICLE_MODE = stringPreferencesKey("vehicle_mode")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val MOTOR_THEME = stringPreferencesKey("motor_cockpit_theme")
        val CAR_THEME = stringPreferencesKey("car_cockpit_theme")
        val VALET_MODE_ENABLED = booleanPreferencesKey("valet_mode_enabled")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val FLOATING_RUNNING = booleanPreferencesKey("floating_running")
        val CUSTOM_BACKGROUND_PATH = stringPreferencesKey("custom_background_path")
        val BACKGROUND_DIM_LEVEL = floatPreferencesKey("background_dim_level")
        val PARKING_LAT = doublePreferencesKey("parking_lat")
        val PARKING_LNG = doublePreferencesKey("parking_lng")
        val PARKING_ACCURACY = floatPreferencesKey("parking_accuracy")
        val PARKING_SAVED_AT = longPreferencesKey("parking_saved_at")
        val PARKING_MOTOR_NAME = stringPreferencesKey("parking_motor_name")
        val PARKING_NOTE = stringPreferencesKey("parking_note")
        val CAR_PARKING_LAT = doublePreferencesKey("car_parking_lat")
        val CAR_PARKING_LNG = doublePreferencesKey("car_parking_lng")
        val CAR_PARKING_ACCURACY = floatPreferencesKey("car_parking_accuracy")
        val CAR_PARKING_SAVED_AT = longPreferencesKey("car_parking_saved_at")
        val CAR_PARKING_VEHICLE_NAME = stringPreferencesKey("car_parking_vehicle_name")
        val CAR_PARKING_NOTE = stringPreferencesKey("car_parking_note")
        val LAST_MOTOR_PROFILE_ID = longPreferencesKey("last_motor_profile_id")
        val LAST_CAR_PROFILE_ID = longPreferencesKey("last_car_profile_id")
        val STARTER_CRANK_MS = intPreferencesKey("starter_crank_ms")
        val FUEL_PUMP_DELAY_MS = intPreferencesKey("fuel_pump_delay_ms")
        val LOCK_FAILED_ATTEMPTS = intPreferencesKey("lock_failed_attempts")
        val LOCKOUT_UNTIL_WALL_MS = longPreferencesKey("lockout_until_wall_ms")
        val LOCKOUT_UNTIL_ELAPSED_MS = longPreferencesKey("lockout_until_elapsed_ms")
        val DISMISSED_APP_UPDATE_TAG = stringPreferencesKey("dismissed_app_update_tag")
        val DISMISSED_FIRMWARE_UPDATE_KEY = stringPreferencesKey("dismissed_firmware_update_key")
        val VIBRATION_SENSITIVITY_LEVEL = intPreferencesKey("vibration_sensitivity_level")
        val ANTI_BEGAL_KEY_SEC = intPreferencesKey("anti_begal_key_sec")
        val RF_ALLOW_NO_PHONE = booleanPreferencesKey("rf_allow_no_phone")
        val EMERGENCY_PIN_SET = booleanPreferencesKey("emergency_pin_set")
        val SECURITY_EVENT_LOG = stringPreferencesKey("security_event_log")
    }

    val settingsFlow: Flow<AppSettings> = context.wifiMotorDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
        val resolvedVehicleMode = VehicleMode.fromStored(prefs[Keys.VEHICLE_MODE])
        val pLat = prefs[Keys.PARKING_LAT]
        val pLng = prefs[Keys.PARKING_LNG]
        val pTime = prefs[Keys.PARKING_SAVED_AT] ?: 0L
        val motorParkingSpot = if (pLat != null && pLng != null && pTime > 0L) {
            ParkingSpot(
                latitude = pLat,
                longitude = pLng,
                accuracyMeters = prefs[Keys.PARKING_ACCURACY] ?: 0f,
                savedAtMs = pTime,
                motorName = prefs[Keys.PARKING_MOTOR_NAME] ?: "Autora",
                note = prefs[Keys.PARKING_NOTE] ?: ""
            )
        } else null

        val cLat = prefs[Keys.CAR_PARKING_LAT]
        val cLng = prefs[Keys.CAR_PARKING_LNG]
        val cTime = prefs[Keys.CAR_PARKING_SAVED_AT] ?: 0L
        val carParkingSpot = if (cLat != null && cLng != null && cTime > 0L) {
            ParkingSpot(
                latitude = cLat,
                longitude = cLng,
                accuracyMeters = prefs[Keys.CAR_PARKING_ACCURACY] ?: 0f,
                savedAtMs = cTime,
                motorName = prefs[Keys.CAR_PARKING_VEHICLE_NAME] ?: "Autora",
                note = prefs[Keys.CAR_PARKING_NOTE] ?: ""
            )
        } else null

        val parkingSpot = if (resolvedVehicleMode == VehicleMode.CAR) carParkingSpot else motorParkingSpot

        val serialDecrypt = LocalCryptoHelper.decryptAtRestDetailed(prefs[Keys.DEVICE_SERIAL] ?: "")
        val storedSerial = serialDecrypt.value
        val storedPin = prefs[Keys.APP_PIN] ?: ""
        val storedPattern = prefs[Keys.APP_PATTERN] ?: ""
        val keystoreRecoveryNeeded = serialDecrypt.failed
        val fingerprintEnabled = prefs[Keys.FINGERPRINT_UNLOCK] ?: false
        val hasPinCredential = LocalCryptoHelper.isValidStoredPin(storedPin)
        val hasPatternCredential = LocalCryptoHelper.isValidStoredPattern(storedPattern)
        AppSettings(
            activeIp = prefs[Keys.ACTIVE_IP] ?: "192.168.43.100",
            activePort = prefs[Keys.ACTIVE_PORT] ?: 80,
            lastConnectedIp = prefs[Keys.LAST_CONNECTED_IP] ?: "",
            lastConnectedPort = prefs[Keys.LAST_CONNECTED_PORT] ?: 80,
            autoIpMode = prefs[Keys.AUTO_IP_MODE] ?: true,
            deviceSerial = storedSerial,
            appPin = storedPin,
            appPattern = storedPattern,
            preferredLockMethod = AppLockMethod.fromStored(prefs[Keys.PREFERRED_LOCK_METHOD]),
            requireAppPin = prefs[Keys.REQUIRE_APP_PIN] ?: false,
            fingerprintUnlockEnabled = fingerprintEnabled,
            fingerprintMotorControlEnabled = prefs[Keys.FINGERPRINT_MOTOR_CONTROL_ENABLED] ?: false,
            autoLockDelay = AutoLockDelay.fromStored(prefs[Keys.AUTO_LOCK_DELAY]),
            safeHoldButtonsEnabled = true, // Wajib aktif otomatis di Mode Stang (OEM safety)
            alarmNotificationEnabled = true, // Wajib aktif otomatis saat kontak dipaksa ON di Mode Aman
            firstRunSetupCompleted = prefs[Keys.FIRST_RUN_SETUP_COMPLETED]
                ?: (storedSerial.length >= 6 || hasPinCredential || hasPatternCredential || fingerprintEnabled),
            autoStartEnabled = prefs[Keys.AUTO_START_ENABLED] ?: false,
            silenceMode = prefs[Keys.SILENCE_MODE] ?: false,
            vibrationSensorEnabled = prefs[Keys.VIBRATION_SENSOR_ENABLED] ?: true,
            hapticEnabled = prefs[Keys.HAPTIC_ENABLED] ?: true,
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            themeMode = prefs[Keys.THEME_MODE]?.let { AppThemeMode.fromStored(it) }
                ?: when (prefs[Keys.DARK_THEME]) {
                    true -> AppThemeMode.DARK
                    false -> AppThemeMode.LIGHT
                    null -> AppThemeMode.SYSTEM
                },
            navMenuPosition = NavMenuPosition.fromStored(prefs[Keys.NAV_MENU_POSITION]),
            vehicleMode = VehicleMode.fromStored(prefs[Keys.VEHICLE_MODE]),
            accentTheme = AccentTheme.fromStored(prefs[Keys.ACCENT_THEME]),
            motorTheme = prefs[Keys.MOTOR_THEME]?.let { id.sarama.autora.ui.theme.MotorCockpitTheme.fromStored(it) }
                ?: id.sarama.autora.ui.theme.MotorCockpitTheme.MOTOSPORT_CYAN,
            carTheme = prefs[Keys.CAR_THEME]?.let { id.sarama.autora.ui.theme.CarCockpitTheme.fromStored(it) }
                ?: id.sarama.autora.ui.theme.CarCockpitTheme.EXECUTIVE_CHAMPAGNE,
            valetModeEnabled = prefs[Keys.VALET_MODE_ENABLED] ?: false,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
            floatingServiceRunning = prefs[Keys.FLOATING_RUNNING] ?: false,
            customBackgroundPath = prefs[Keys.CUSTOM_BACKGROUND_PATH] ?: "",
            backgroundDimLevel = (prefs[Keys.BACKGROUND_DIM_LEVEL] ?: 0.45f).coerceIn(0.15f, 0.85f),
            lastParkingSpot = parkingSpot,
            motorParkingSpot = motorParkingSpot,
            carParkingSpot = carParkingSpot,
            lastMotorProfileId = prefs[Keys.LAST_MOTOR_PROFILE_ID] ?: -1L,
            lastCarProfileId = prefs[Keys.LAST_CAR_PROFILE_ID] ?: -1L,
            starterCrankMs = (prefs[Keys.STARTER_CRANK_MS] ?: AppSettings.DEFAULT_STARTER_CRANK_MS)
                .coerceIn(AppSettings.MIN_STARTER_CRANK_MS, AppSettings.MAX_STARTER_CRANK_MS),
            fuelPumpDelayMs = (prefs[Keys.FUEL_PUMP_DELAY_MS] ?: AppSettings.DEFAULT_FUEL_PUMP_DELAY_MS)
                .coerceIn(AppSettings.MIN_FUEL_PUMP_DELAY_MS, AppSettings.MAX_FUEL_PUMP_DELAY_MS),
            lockFailedAttempts = (prefs[Keys.LOCK_FAILED_ATTEMPTS] ?: 0).coerceAtLeast(0),
            lockoutUntilWallMs = (prefs[Keys.LOCKOUT_UNTIL_WALL_MS] ?: 0L).coerceAtLeast(0L),
            lockoutUntilElapsedMs = (prefs[Keys.LOCKOUT_UNTIL_ELAPSED_MS] ?: 0L).coerceAtLeast(0L),
            keystoreRecoveryNeeded = keystoreRecoveryNeeded,
            dismissedAppUpdateTag = prefs[Keys.DISMISSED_APP_UPDATE_TAG] ?: "",
            dismissedFirmwareUpdateKey = prefs[Keys.DISMISSED_FIRMWARE_UPDATE_KEY] ?: "",
            vibrationSensitivityLevel = (prefs[Keys.VIBRATION_SENSITIVITY_LEVEL] ?: 2).coerceIn(1, 3),
            antiBegalKeySec = normalizeAntiBegalKeySec(prefs[Keys.ANTI_BEGAL_KEY_SEC] ?: 0),
            rfAllowNoPhone = prefs[Keys.RF_ALLOW_NO_PHONE] ?: false,
            emergencyPinSet = prefs[Keys.EMERGENCY_PIN_SET] ?: false,
            securityEventLog = SecurityEventEntry.parseList(prefs[Keys.SECURITY_EVENT_LOG])
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun updateIpAndPort(ip: String, port: Int) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_IP] = ip.trim()
            prefs[Keys.ACTIVE_PORT] = port.coerceIn(1, 65535)
        }
    }

    suspend fun updateLastConnectedIp(ip: String, port: Int) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.LAST_CONNECTED_IP] = ip.trim()
            prefs[Keys.LAST_CONNECTED_PORT] = port.coerceIn(1, 65535)
        }
    }

    suspend fun updateAutoIpMode(enabled: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.AUTO_IP_MODE] = enabled
        }
    }

    suspend fun updateDeviceSerial(serial: String) {
        val clean = serial.trim()
        val encrypted = LocalCryptoHelper.encryptAtRest(clean)
        if (clean.isNotEmpty() && encrypted.isEmpty()) return
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.DEVICE_SERIAL] = encrypted
        }
    }

    suspend fun updateMotorConnectionSettings(
        ip: String,
        port: Int,
        serial: String,
        autoIpMode: Boolean? = null
    ) {
        val cleanSerial = serial.trim()
        val encryptedSerial = LocalCryptoHelper.encryptAtRest(cleanSerial)
        context.wifiMotorDataStore.edit { prefs ->
            if (autoIpMode != null) {
                prefs[Keys.AUTO_IP_MODE] = autoIpMode
            }
            prefs[Keys.ACTIVE_IP] = ip.trim()
            prefs[Keys.ACTIVE_PORT] = port.coerceIn(1, 65535)
            if (cleanSerial.isEmpty() || encryptedSerial.isNotEmpty()) {
                prefs[Keys.DEVICE_SERIAL] = encryptedSerial
            }
        }
    }

    suspend fun updateAppPin(pin: String, requireOnLaunch: Boolean) {
        val storedPin = LocalCryptoHelper.hashPinIfNeeded(pin)
        val hasPin = LocalCryptoHelper.isValidStoredPin(storedPin)
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.APP_PIN] = storedPin
            val hasPattern = LocalCryptoHelper.isValidStoredPattern(prefs[Keys.APP_PATTERN] ?: "")
            val hasFingerprint = prefs[Keys.FINGERPRINT_UNLOCK] ?: false
            if (hasPin) {
                prefs[Keys.REQUIRE_APP_PIN] = requireOnLaunch
                if (!hasPattern) {
                    prefs[Keys.PREFERRED_LOCK_METHOD] = AppLockMethod.PIN.name
                }
            } else {
                prefs[Keys.REQUIRE_APP_PIN] = if (hasPattern || hasFingerprint) (prefs[Keys.REQUIRE_APP_PIN] ?: false) else false
                if (hasPattern) {
                    prefs[Keys.PREFERRED_LOCK_METHOD] = AppLockMethod.PATTERN.name
                }
            }
        }
    }

    suspend fun updateAppPattern(pattern: String, requireOnLaunch: Boolean) {
        val storedPattern = LocalCryptoHelper.hashPatternIfNeeded(pattern)
        val validPattern = LocalCryptoHelper.isValidStoredPattern(storedPattern)
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.APP_PATTERN] = storedPattern
            val hasPin = LocalCryptoHelper.isValidStoredPin(prefs[Keys.APP_PIN] ?: "")
            val hasFingerprint = prefs[Keys.FINGERPRINT_UNLOCK] ?: false
            if (validPattern) {
                prefs[Keys.REQUIRE_APP_PIN] = requireOnLaunch
                prefs[Keys.PREFERRED_LOCK_METHOD] = AppLockMethod.PATTERN.name
            } else {
                prefs[Keys.REQUIRE_APP_PIN] = if (hasPin || hasFingerprint) (prefs[Keys.REQUIRE_APP_PIN] ?: false) else false
                if (hasPin) {
                    prefs[Keys.PREFERRED_LOCK_METHOD] = AppLockMethod.PIN.name
                }
            }
        }
    }

    suspend fun updateRequireAppPin(enabled: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.REQUIRE_APP_PIN] = enabled
        }
    }

    suspend fun updateFingerprintUnlock(enabled: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.FINGERPRINT_UNLOCK] = enabled
            if (!enabled) {
                val hasPin = LocalCryptoHelper.isValidStoredPin(prefs[Keys.APP_PIN] ?: "")
                val hasPattern = LocalCryptoHelper.isValidStoredPattern(prefs[Keys.APP_PATTERN] ?: "")
                if (!hasPin && !hasPattern) {
                    prefs[Keys.REQUIRE_APP_PIN] = false
                }
            }
        }
    }

    suspend fun updateAutoLockDelay(delay: AutoLockDelay) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.AUTO_LOCK_DELAY] = delay.name
        }
    }

    suspend fun updateSafeHoldButtons(enabled: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.SAFE_HOLD_BUTTONS] = enabled
        }
    }

    suspend fun updateAlarmNotificationEnabled(enabled: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.ALARM_NOTIFICATION] = enabled
        }
    }

    suspend fun updateFingerprintMotorControlEnabled(enabled: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.FINGERPRINT_MOTOR_CONTROL_ENABLED] = enabled
        }
    }

    suspend fun updateFirstRunSetupCompleted(completed: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.FIRST_RUN_SETUP_COMPLETED] = completed
        }
    }

    suspend fun updateAutoStart(enabled: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.AUTO_START_ENABLED] = enabled
        }
    }

    suspend fun updateSilenceMode(enabled: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.SILENCE_MODE] = enabled
        }
    }

    suspend fun updateVibrationSensorEnabled(enabled: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.VIBRATION_SENSOR_ENABLED] = enabled
        }
    }

    suspend fun updateHaptic(enabled: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.HAPTIC_ENABLED] = enabled
        }
    }

    suspend fun updateThemeMode(mode: AppThemeMode) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
            when (mode) {
                AppThemeMode.DARK -> prefs[Keys.DARK_THEME] = true
                AppThemeMode.LIGHT -> prefs[Keys.DARK_THEME] = false
                AppThemeMode.SYSTEM -> Unit
            }
        }
    }

    suspend fun updateNavMenuPosition(position: NavMenuPosition) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.NAV_MENU_POSITION] = position.name
        }
    }


    suspend fun updateVehicleMode(mode: VehicleMode) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.VEHICLE_MODE] = mode.name
        }
    }

    suspend fun updateLastVehicleProfileId(isCar: Boolean, vehicleId: Long) {
        if (vehicleId <= 0L) return
        context.wifiMotorDataStore.edit { prefs ->
            if (isCar) {
                prefs[Keys.LAST_CAR_PROFILE_ID] = vehicleId
            } else {
                prefs[Keys.LAST_MOTOR_PROFILE_ID] = vehicleId
            }
        }
    }

    suspend fun updateMotorTheme(theme: id.sarama.autora.ui.theme.MotorCockpitTheme) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.MOTOR_THEME] = theme.name
            prefs[Keys.ACCENT_THEME] = AccentTheme.DYNAMIC.name
        }
    }

    suspend fun updateCarTheme(theme: id.sarama.autora.ui.theme.CarCockpitTheme) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.CAR_THEME] = theme.name
            prefs[Keys.ACCENT_THEME] = AccentTheme.DYNAMIC.name
        }
    }

    suspend fun updateValetModeEnabled(enabled: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.VALET_MODE_ENABLED] = enabled
        }
    }

    suspend fun updateKeepScreenOn(enabled: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.KEEP_SCREEN_ON] = enabled
        }
    }

    suspend fun updateFloatingServiceRunning(running: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.FLOATING_RUNNING] = running
        }
    }

    suspend fun updateCustomBackgroundPath(path: String) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_BACKGROUND_PATH] = path.trim()
        }
    }

    suspend fun updateBackgroundDimLevel(level: Float) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_DIM_LEVEL] = level.coerceIn(0.15f, 0.85f)
        }
    }

    suspend fun saveParkingSpot(spot: ParkingSpot, isCarMode: Boolean? = null) {
        context.wifiMotorDataStore.edit { prefs ->
            val useCar = isCarMode ?: (VehicleMode.fromStored(prefs[Keys.VEHICLE_MODE]) == VehicleMode.CAR)
            if (useCar) {
                prefs[Keys.CAR_PARKING_LAT] = spot.latitude
                prefs[Keys.CAR_PARKING_LNG] = spot.longitude
                prefs[Keys.CAR_PARKING_ACCURACY] = spot.accuracyMeters
                prefs[Keys.CAR_PARKING_SAVED_AT] = spot.savedAtMs
                prefs[Keys.CAR_PARKING_VEHICLE_NAME] = spot.motorName
                prefs[Keys.CAR_PARKING_NOTE] = spot.note.trim()
            } else {
                prefs[Keys.PARKING_LAT] = spot.latitude
                prefs[Keys.PARKING_LNG] = spot.longitude
                prefs[Keys.PARKING_ACCURACY] = spot.accuracyMeters
                prefs[Keys.PARKING_SAVED_AT] = spot.savedAtMs
                prefs[Keys.PARKING_MOTOR_NAME] = spot.motorName
                prefs[Keys.PARKING_NOTE] = spot.note.trim()
            }
        }
    }

    suspend fun updateParkingNote(note: String, isCarMode: Boolean? = null) {
        context.wifiMotorDataStore.edit { prefs ->
            val useCar = isCarMode ?: (VehicleMode.fromStored(prefs[Keys.VEHICLE_MODE]) == VehicleMode.CAR)
            if (useCar) {
                prefs[Keys.CAR_PARKING_NOTE] = note.trim()
            } else {
                prefs[Keys.PARKING_NOTE] = note.trim()
            }
        }
    }

    suspend fun clearParkingSpot(isCarMode: Boolean? = null) {
        context.wifiMotorDataStore.edit { prefs ->
            val useCar = isCarMode ?: (VehicleMode.fromStored(prefs[Keys.VEHICLE_MODE]) == VehicleMode.CAR)
            if (useCar) {
                prefs.remove(Keys.CAR_PARKING_LAT)
                prefs.remove(Keys.CAR_PARKING_LNG)
                prefs.remove(Keys.CAR_PARKING_ACCURACY)
                prefs.remove(Keys.CAR_PARKING_SAVED_AT)
                prefs.remove(Keys.CAR_PARKING_VEHICLE_NAME)
                prefs.remove(Keys.CAR_PARKING_NOTE)
            } else {
                prefs.remove(Keys.PARKING_LAT)
                prefs.remove(Keys.PARKING_LNG)
                prefs.remove(Keys.PARKING_ACCURACY)
                prefs.remove(Keys.PARKING_SAVED_AT)
                prefs.remove(Keys.PARKING_MOTOR_NAME)
                prefs.remove(Keys.PARKING_NOTE)
            }
        }
    }

    suspend fun updateStarterCalibration(crankMs: Int, pumpDelayMs: Int) {
        val safeCrank = crankMs.coerceIn(AppSettings.MIN_STARTER_CRANK_MS, AppSettings.MAX_STARTER_CRANK_MS)
        val safePump = pumpDelayMs.coerceIn(AppSettings.MIN_FUEL_PUMP_DELAY_MS, AppSettings.MAX_FUEL_PUMP_DELAY_MS)
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.STARTER_CRANK_MS] = safeCrank
            prefs[Keys.FUEL_PUMP_DELAY_MS] = safePump
        }
    }

    suspend fun updateAppLockoutState(
        failedAttempts: Int,
        lockoutUntilWallMs: Long,
        lockoutUntilElapsedMs: Long = 0L
    ) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.LOCK_FAILED_ATTEMPTS] = failedAttempts.coerceAtLeast(0)
            prefs[Keys.LOCKOUT_UNTIL_WALL_MS] = lockoutUntilWallMs.coerceAtLeast(0L)
            prefs[Keys.LOCKOUT_UNTIL_ELAPSED_MS] = lockoutUntilElapsedMs.coerceAtLeast(0L)
        }
    }

    suspend fun updateDismissedAppUpdateTag(tag: String) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.DISMISSED_APP_UPDATE_TAG] = tag.trim()
        }
    }

    suspend fun updateDismissedFirmwareUpdateKey(key: String) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.DISMISSED_FIRMWARE_UPDATE_KEY] = key.trim()
        }
    }

    suspend fun updateVibrationSensitivityLevel(level: Int) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.VIBRATION_SENSITIVITY_LEVEL] = level.coerceIn(1, 3)
        }
    }

    suspend fun updateAntiBegalKeySec(sec: Int) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.ANTI_BEGAL_KEY_SEC] = normalizeAntiBegalKeySec(sec)
        }
    }

    suspend fun updateRfAllowNoPhone(allow: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.RF_ALLOW_NO_PHONE] = allow
        }
    }

    suspend fun updateEmergencyPinSet(enabled: Boolean) {
        context.wifiMotorDataStore.edit { prefs ->
            prefs[Keys.EMERGENCY_PIN_SET] = enabled
        }
    }

    companion object {
        fun normalizeAntiBegalKeySec(sec: Int): Int = when {
            sec <= 0 -> 0
            sec <= 12 -> 10
            sec <= 17 -> 15
            else -> 20
        }
    }

    suspend fun appendSecurityEvent(
        vehicleLabel: String,
        title: String,
        severity: String = "INFO",
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        context.wifiMotorDataStore.edit { prefs ->
            val current = SecurityEventEntry.parseList(prefs[Keys.SECURITY_EVENT_LOG])
            val newest = current.firstOrNull()
            // Anti-duplikasi cepat dalam 8 detik untuk kejadian identik
            if (newest != null &&
                newest.title == cleanTitle &&
                newest.vehicleLabel == vehicleLabel &&
                (timestampMs - newest.timestampMs) in 0L..8_000L
            ) {
                return@edit
            }
            val updated = listOf(
                SecurityEventEntry(
                    timestampMs = timestampMs,
                    vehicleLabel = vehicleLabel.ifBlank { "Autora" },
                    title = cleanTitle,
                    severity = severity
                )
            ) + current
            prefs[Keys.SECURITY_EVENT_LOG] = SecurityEventEntry.serializeList(updated)
        }
    }

    /** Riwayat tegangan starter per kendaraan, dan apakah panggilan ini menambah angka baru. */
    suspend fun recordCrankVolts(vehicleKey: String, volts: Float): Pair<List<Float>, Boolean> {
        val key = stringPreferencesKey("crank_history_$vehicleKey")
        var history = emptyList<Float>()
        var added = false
        context.wifiMotorDataStore.edit { prefs ->
            val old = prefs[key]?.split(',')?.mapNotNull { it.toFloatOrNull() }.orEmpty()
            history = ModuleHealth.addCrank(old, volts)
            added = history != old
            if (added) prefs[key] = history.joinToString(",")
        }
        return history to added
    }

    /** Simpan kondisi modul terakhir, kembalikan kondisi sebelumnya. */
    suspend fun swapModuleSeen(vehicleKey: String, seen: ModuleHealth.Seen): ModuleHealth.Seen? {
        val key = stringPreferencesKey("module_seen_$vehicleKey")
        var previous: ModuleHealth.Seen? = null
        context.wifiMotorDataStore.edit { prefs ->
            previous = prefs[key]?.split('|')?.let { parts ->
                parts.getOrNull(0)?.toIntOrNull()?.let { ModuleHealth.Seen(it, parts.getOrNull(1) == "1") }
            }
            prefs[key] = "${seen.bootCount}|${if (seen.locked) 1 else 0}"
        }
        return previous
    }

    /** Baca baseline tegangan aki saat kendaraan terakhir diparkir & dikunci. */
    suspend fun readParkedRestVoltage(vehicleKey: String): ModuleHealth.ParkedVoltage? {
        val key = stringPreferencesKey("parked_volt_$vehicleKey")
        val raw = context.wifiMotorDataStore.data.first()[key] ?: return null
        val parts = raw.split('|')
        val volts = parts.getOrNull(0)?.toFloatOrNull() ?: return null
        val ts = parts.getOrNull(1)?.toLongOrNull() ?: return null
        return ModuleHealth.ParkedVoltage(volts = volts, timestampMs = ts)
    }

    /** Simpan baseline tegangan aki saat kendaraan diparkir & dikunci. */
    suspend fun saveParkedRestVoltage(vehicleKey: String, parked: ModuleHealth.ParkedVoltage) {
        val key = stringPreferencesKey("parked_volt_$vehicleKey")
        context.wifiMotorDataStore.edit { prefs ->
            prefs[key] = "${parked.volts}|${parked.timestampMs}"
        }
    }

    /** Baca status ringkas terakhir kendaraan untuk ditampilkan saat offline. */
    suspend fun readLastVehicleSnapshot(vehicleKey: String): ModuleHealth.LastVehicleSnapshot? {
        val key = stringPreferencesKey("last_snapshot_$vehicleKey")
        val raw = context.wifiMotorDataStore.data.first()[key] ?: return null
        val parts = raw.split('|')
        val locked = when (parts.getOrNull(0)) {
            "1" -> true
            "0" -> false
            else -> return null
        }
        val volts = parts.getOrNull(1)?.takeIf { it.isNotBlank() }?.toFloatOrNull()
        val ts = parts.getOrNull(2)?.toLongOrNull() ?: return null
        return ModuleHealth.LastVehicleSnapshot(locked = locked, batteryVolts = volts, timestampMs = ts)
    }

    /** Simpan status ringkas terakhir kendaraan untuk ditampilkan saat offline. */
    suspend fun saveLastVehicleSnapshot(vehicleKey: String, snapshot: ModuleHealth.LastVehicleSnapshot) {
        val key = stringPreferencesKey("last_snapshot_$vehicleKey")
        context.wifiMotorDataStore.edit { prefs ->
            val voltPart = snapshot.batteryVolts?.takeIf { it > 5.0f }?.toString().orEmpty()
            prefs[key] = "${if (snapshot.locked) 1 else 0}|$voltPart|${snapshot.timestampMs}"
        }
    }

    suspend fun clearSecurityEventLog() {
        context.wifiMotorDataStore.edit { prefs ->
            prefs.remove(Keys.SECURITY_EVENT_LOG)
        }
    }

    /**
     * Re-encrypts any legacy or fallback plaintext deviceSerial stored in DataStore
     * once Android Keystore is available, preventing permanent plaintext persistence.
     */
    suspend fun reEncryptPlaintextSerialIfNeeded() {
        context.wifiMotorDataStore.edit { prefs ->
            val raw = prefs[Keys.DEVICE_SERIAL]?.trim().orEmpty()
            if (raw.isNotEmpty() && !LocalCryptoHelper.isEncryptedAtRest(raw)) {
                val encrypted = LocalCryptoHelper.encryptAtRest(raw)
                if (LocalCryptoHelper.isEncryptedAtRest(encrypted)) {
                    prefs[Keys.DEVICE_SERIAL] = encrypted
                }
            }
        }
    }
}

