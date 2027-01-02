#pragma once

// ============================================================================
// [KONFIGURASI PRODUKSI MASAL] - BIKORA SMARTKEY V4.0 (ESP32-C3 SuperMini)
// ============================================================================
// Kosongkan STA_SSID / STA_PASS agar unit baru otomatis masuk Mode Setup AP
// (`SmartKey_Setup_XXXX` di 192.168.4.1) & BLE 5.0 (`Bikora_XXXX`).
const char*    STA_SSID          = "";          // Bawaan kosong -> Setup AP / BLE pertama kali
const char*    STA_PASS          = "";          // Password Hotspot (0 atau 8..63 karakter)

// Kosongkan SERIAL_PREFIX agar modul otomatis membuat Serial Number unik per chip
const char*    SERIAL_PREFIX     = "";

// Kode Remote Fisik RF 433MHz (EV1527 / PT2262) — bawaan pabrik = 0
const uint32_t RF_CODE_AMAN      = 0;           // Tombol 1: LOCK / Mode Aman
const uint32_t RF_CODE_NORMAL    = 0;           // Tombol 2: UNLOCK / Mode Normal
const uint32_t RF_CODE_BEEP      = 0;           // Tombol 3: Finder Motor (3x3 Beep)
const uint32_t RF_CODE_STARTSTOP = 0;           // Tombol 4: Start / Stop Mesin (tahan 2-3 dtk)
// ============================================================================

// --- Identitas Perangkat, Keamanan, BLE 5.0, Mode Setup AP & Port ---
#define REQUIRE_SERIAL_LOCK      true
#define FIRMWARE_VERSION         "3.0.53"
#define BIKORA_OTA_MAGIC_MARKER  "BIKORA_SMARTKEY_ESP32C3_V3"
const char*    DEVICE_NAME       = "Sarama_SmartKey_C3";
const char*    DEVICE_HOSTNAME   = "SaramaSmartKeyC3";
const char*    SETUP_AP_PREFIX   = "Autora_Setup_";
const char*    BLE_NAME_PREFIX   = "Autora_";

// BLE 5.0 Nordic-style UART GATT UUIDs (untuk aplikasi Bikora Android)
#define BIKORA_BLE_SERVICE_UUID     "6e400001-b5a3-f393-e0a9-e50e24dcca9e"
#define BIKORA_BLE_CMD_CHAR_UUID    "6e400002-b5a3-f393-e0a9-e50e24dcca9e"
#define BIKORA_BLE_STATUS_CHAR_UUID "6e400003-b5a3-f393-e0a9-e50e24dcca9e"

// Saklar Produksi Massal Setup AP (true = terkunci Serial unik per unit, bukan sandi default)
#define        COMMERCIAL_LOCKED_SETUP_AP true
#define        SETUP_AP_USE_SERIAL_PASS   COMMERCIAL_LOCKED_SETUP_AP
#define        HTTP_HMAC_REQUIRED         true  // Strict HTTP HMAC-SHA256 anti-replay untuk semua perintah kontrol
#define        RF_STATIC_ALLOW_UNLOCK_START false // Anti-replay: RF 433MHz statis hanya boleh LOCK/STOP/FINDER kecuali BLE HP terautentikasi dekat
const char*    SETUP_AP_PASS     = "srmkey1234"; // Hanya fallback jika COMMERCIAL_LOCKED_SETUP_AP=false
const unsigned long SETUP_AP_IDLE_TIMEOUT_MS = 600000UL;
const uint16_t HTTP_PORT          = 80;
const uint16_t WS_PORT            = 81;
const uint16_t UDP_DISCOVERY_PORT = 4210;
const uint16_t UDP_ANNOUNCE_PORT  = 4211;
const char*    UDP_DISCOVERY_MAGIC = "BIKORA_DISCOVER_V1";

// --- Pemetaan Pin Permanen PCB Bikora V4.0-ESP32C3-X1 (Full 6-Relay HKE 15A, Box Hitam X1, 0805) ---
// Seluruh 5 jalur output berada di GPIO non-strapping (Active-HIGH langsung ke ULN2003ADR).
// CATATAN: GPIO20 (U0RXD) & GPIO21 (U0TXD) adalah pin UART0 ROM; nonaktifkan eFuse UART_PRINT_CONTROL saat produksi agar K6 BEEP bebas klik saat reset!
#define PIN_RELAY_KONTAK         5    // GPIO5  -> ULN2003 IN2/OUT2 -> K1 KONTAK (Relay HKE 15A, Active-HIGH)
#define PIN_RELAY_STARTER        6    // GPIO6  -> ULN2003 IN1+IN6  -> K2 STARTER + K3 REM paralel (2x Relay HKE 15A, Active-HIGH)
#define PIN_RELAY_STANDAR        7    // GPIO7  -> ULN2003 IN5/OUT5 -> K4 STANDAR (Relay HKE 15A, Active-HIGH)
#define PIN_RELAY_SEIN           20   // GPIO20 -> ULN2003 IN4/OUT4 -> K5 SEIN/HAZARD (Relay HKE 15A, Active-HIGH, bebas boot-glitch!)
#define PIN_RELAY_BEEP           21   // GPIO21 -> ULN2003 IN3/OUT3 -> K6 BEEP (Relay HKE 15A, Active-HIGH)
#define PIN_BEEP_ACTIVE_LOW      false

#define PIN_RF_RECEIVER          10   // GPIO10 <- JP1 RF 433MHz DATA (SRX882/RXB6 via pembagi 2k2/3k3)
#define PIN_KONTAK_FISIK         3    // GPIO3  <- OK-IN PC817SC + pull-down 10k (OFF=LOW, ON=HIGH)
#define ENABLE_KONTAK_FISIK_D2   true
#define KONTAK_FISIK_ACTIVE_LOW  false
#define PIN_VIBRATION_SENSOR     4    // GPIO4  <- U6 LMV358AIDR push-pull (SW-420 on-board: diam=LOW, getar=HIGH)
#define ENABLE_VIBRATION_SENSOR_D0  true
#define VIBRATION_SENSOR_ACTIVE_LOW false

#define PIN_STARTER_FISIK        0    // GPIO0 (ADC1_CH0, 12-bit 0..4095) <- D5 M7 + pull-up 10k ke 3V3 + 100nF
#define PIN_BATTERY_ADC          1    // GPIO1 (ADC1_CH1, 12-bit) <- Pembagi tegangan aki R17 220k / R18 33k + C12 100nF + D10 BAT54S
const float BATTERY_DIVIDER_RATIO    = (220.0f + 33.0f) / 33.0f; // 7.6667x identik 100k/15k (15V aki -> 1.96V ADC)
const float BATTERY_DIODE_DROP_V     = 0.37f;                    // Jatuh tegangan D2 SS310 pada arus papan 0,03-0,25 A (kurva pabrikan: 0,33-0,40 V @25C)
const float BATTERY_ENGINE_RUNNING_V = 13.40f;                   // Tegangan pengisian kiprok konvensional -> mesin pasti hidup
const float BATTERY_ENGINE_DELTA_V   = 0.25f;                    // Kenaikan relatif >= +0.25V dari tegangan istirahat sebelum kontak ON (mendukung kick-starter / kiprok lemah)
const float BATTERY_ENGINE_DELTA_MIN_V = 12.75f;                 // Lantai minimal deteksi delta-voltase agar bebas noise beban
const float BATTERY_ENGINE_STALL_V   = 12.50f;                   // Ambang stall anti-flicker (aman untuk smart charging idle ~12.6-13.0V)
const float BATTERY_SMART_RISE_MIN_V = 12.85f;                   // Lantai minimal deteksi smart charging setelah crank sag
const float BATTERY_SMART_DELTA_V    = 0.35f;                    // Kenaikan minimal di atas baseline pra-crank untuk deteksi smart charging
const float BATTERY_CRANK_SAG_MIN_V  = 0.50f;                    // Drop minimal saat crank agar sag beban starter terkonfirmasi
const float BATTERY_LOW_WARN_V       = 11.60f;                   // Ambang aki lemah saat parkir -> proteksi hemat aki
const float OTA_MIN_BATTERY_V        = BATTERY_LOW_WARN_V;       // Blokir OTA saat aki <11.6V (tetap izinkan USB bench <5V)
const unsigned long BATTERY_LOW_HOLD_MS = 15000UL;               // Tahan 15 dtk di bawah 11.6V agar tidak salah picu saat crank
const float BATTERY_OVERCHARGE_V     = 14.80f;                   // Ambang kiprok overcharge saat mesin hidup -> peringatan aki/ECU
const unsigned long BATTERY_OVERCHARGE_HOLD_MS = 6000UL;         // Tahan 6 dtk di atas 14.8V agar tidak salah picu lonjakan sesaat
const float BATTERY_ISI_LEMAH_V      = 12.50f;                   // Mesin hidup tetapi tegangan di bawah ini terus = kiprok/pengisian lemah
const float BATTERY_ISI_PULIH_V      = 13.00f;
const unsigned long ISI_LEMAH_HOLD_MS = 180000UL;                // 3 menit stabil rendah sebelum peringatan
const float MODULE_TEMP_WARN_C       = 80.0f;                    // Ambang peringatan suhu modul tinggi (warning saja, tidak memutus mesin)
const unsigned long SMART_CRANK_MIN_MS  = 350UL;                 // Crank minimal 350ms sebelum auto-cutoff voltase aktif
const uint8_t SMART_CRANK_CONFIRM_TICKS = 2;                     // Minimal 2 pembacaan berturut-turut untuk cutoff smart charging dV
const unsigned long SMART_CRANK_HOLD_MS = 120UL;                 // Tahan kenaikan dV minimal 120ms agar bebas lonjakan sesaat
const uint8_t STARTER_COOLDOWN_MAX_CRANKS = 3;                   // Maks 3x crank berturut dalam 20 dtk -> jeda pendinginan dinamo 5 dtk
const unsigned long STARTER_COOLDOWN_WINDOW_MS = 20000UL;
const unsigned long STARTER_COOLDOWN_LOCK_MS   = 5000UL;

// --- Parameter Timing & Keamanan Yamaha NMAX 155 / Universal (ms) ---
const unsigned long WIFI_RECONNECT_MS          = 6000UL;      // Retry responsif saat Hotspot baru menyala
const unsigned long WIFI_RECONNECT_MED_MS      = 15000UL;
const unsigned long WIFI_RECONNECT_SLOW_MS     = 30000UL;
const unsigned long WIFI_BACKOFF_MED_AFTER_MS  = 300000UL;
const unsigned long WIFI_BACKOFF_SLOW_AFTER_MS = 1200000UL;
const unsigned long WIFI_AUTO_OFF_IDLE_MS      = 600000UL;    // 10 mnt tanpa Hotspot HP -> matikan radio WiFi (BLE 5.0 tetap aktif)
const unsigned long WIFI_ON_DEMAND_WINDOW_MS   = 180000UL;    // Jendela 3 mnt saat WiFi dibangunkan on-demand (wifi/on) untuk OTA/Hotspot
const unsigned long HOTSPOT_LOSS_WARN_START_MS = 6000UL;
const unsigned long HOTSPOT_LOSS_WARN_BLINK_MS = 140UL;
const unsigned long HOTSPOT_LOSS_TIMEOUT_MS    = 10000UL;
const unsigned long IDLE_SLEEP_TIMEOUT_MS      = 43200000UL;
const unsigned long MAX_STARTER_MS             = 8000UL;
const unsigned long STARTER_STALL_LIMIT_MS     = 1200UL;      // Program tertahan saat starter berputar -> timer mandiri memutus starter
const unsigned long BYPASS_PRE_STARTER_MS      = 180UL;
const unsigned long FUEL_PUMP_DELAY_MS         = 2500UL;
const unsigned long FUEL_PUMP_MIN_MS           = 0UL;
const unsigned long FUEL_PUMP_MAX_MS           = 4000UL;
const unsigned long AUTO_CRANK_MS              = 1000UL;
const unsigned long STARTER_CRANK_MIN_MS       = 400UL;
const unsigned long STARTER_CRANK_MAX_MS       = 2500UL;
const unsigned long WARMUP_DEFAULT_MS          = 180000UL;    // Default pemanasan mesin native 3 menit (auto-cutoff aman meski HP padam)
const unsigned long WARMUP_MIN_MS              = 30000UL;     // Minimum 30 detik
const unsigned long WARMUP_MAX_MS              = 600000UL;    // Maksimum 10 menit
const unsigned long AUTO_RELOCK_IDLE_MS        = 45000UL;     // OEM Re-Arm: auto-lock kembali ke Mode Aman bila 45 dtk tidak ada kontak ON setelah Unlock
const unsigned long CRANK_UNPROVEN_REMIND_MS   = 120000UL;    // Pengingat beep berkala bila starter pernah berputar tetapi aki tidak terisi
const unsigned long IDLE_IGNITION_AUTO_OFF_MS  = 120000UL;    // OEM Auto-OFF Kontak idle 2 menit (anti-aki tekor)
const int16_t       BATTERY_OFFSET_MV_MIN      = -500;        // Kalibrasi offset tegangan aki minimum (-0.50V)
const int16_t       BATTERY_OFFSET_MV_MAX      = 500;         // Kalibrasi offset tegangan aki maksimum (+0.50V)
const int16_t       BATTERY_OFFSET_LEGACY_ADD_MV = 110;       // Kalibrasi yang disimpan saat kompensasi D2 masih 0,48 V digeser sekali agar pembacaannya tetap sama
const unsigned long BENGKEL_AUTO_OFF_MS        = 14400000UL;  // Auto-matikan Mode Bengkel/Valet setelah 4 jam idle (kontak OFF)
const unsigned long SEIN_BLINK_MS              = 450UL;       // Kedip hazard independen (450ms ON / 450ms OFF, identik Mobil)
const unsigned long SEIN_FLASH_MS              = 180UL;       // Kedip answer-back sein saat LOCK/UNLOCK/Finder/Mode Senyap
const unsigned long SEIN_GAP_MS                = 180UL;
const unsigned long MODE_AMAN_ALARM_MS         = 10000UL;
const unsigned long PANIC_ALARM_MS             = 30000UL;     // Mode Panic: sirine + hazard penuh 30 detik
const unsigned long ALARM_ON_MS                = 180UL;
const unsigned long ALARM_OFF_MS               = 140UL;
const unsigned long PHYSICAL_KEY_DEBOUNCE_MS   = 60UL;
const unsigned long VIBRATION_ARM_DELAY_MS     = 2500UL;
const unsigned long VIBRATION_POST_QUIET_MS    = 1200UL;
const unsigned long VIBRATION_IDLE_SETTLE_MS   = 350UL;
const unsigned long VIBRATION_MIN_PULSE_MS     = 15UL;
const unsigned long VIBRATION_SUSTAINED_MS     = 120UL;
const unsigned long VIBRATION_PULSE_WINDOW_MS  = 900UL;
const uint8_t       VIBRATION_REQUIRED_PULSES   = 2;
const unsigned long VIBRATION_WARNAWAY_WINDOW_MS = 10000UL;   // Jendela 10 dtk: senggolan ke-2 memicu Full Alarm 10 dtk
const unsigned long VIBRATION_ALARM_COOLDOWN_MS = 3000UL;
const uint8_t       ALARM_VIB_MAX_CYCLES        = 3;          // Standar OEM: batas maks 3 siklus sirine penuh per sesi parkir (reset 30 mnt tenang / Mode Normal)
const unsigned long VIBRATION_CYCLE_RESET_MS    = 1800000UL;  // Reset hitungan siklus setelah 30 menit tenang
const unsigned long PHYSICAL_STARTER_POLL_MS   = 35UL;
const int           STARTER_A0_PRESS_MAX       = 1400;        // ADC 12-bit (0..4095): ditekan <1400
const int           STARTER_A0_RELEASE_MIN     = 2600;        // ADC 12-bit (0..4095): dilepas >=2600
const unsigned long STARTER_CLICK_GAP_MS         = 550UL;
const unsigned long STARTER_INJECTION_DELAY_MS   = 800UL;
const unsigned long STARTER_CRANK_HOLD_MS        = 280UL;
const unsigned long STARTER_RESTART_HOLD_MS      = 950UL;
const unsigned long STARTER_STOP_HOLD_MS         = 800UL;
const unsigned long SMARTKEY_IDLE_KONTAK_MS      = 60000UL;
const int8_t        SMARTKEY_STARTER_MIN_RSSI_DBM = -78;
const unsigned long RF_DEBOUNCE_MS             = 900UL;
const unsigned long RF_LOCK_SLEEP_HOLD_MS      = 2400UL;
const unsigned long RF_LOCK_PANIC_WINDOW_MS    = 2500UL;      // Jendela 2,5 dtk untuk 2x tekan cepat Tombol 1 (LOCK) dari posisi mesin ON -> Sirine Panic Anti-Begal 10 dtk
const unsigned long RF_UNLOCK_WAKE_HOLD_MS     = 2400UL;
const unsigned long RF_FINDER_PANIC_HOLD_MS    = 2800UL;      // Tahan Tombol 3 (Cari) ~2,8 detik -> Panic Alarm 30 dtk
const unsigned long RF_STARTSTOP_HOLD_MS       = 2400UL;
const unsigned long RF_HOLD_PACKET_GAP_MS      = 900UL;
const unsigned long RF_BTN4_PRESS_GAP_MS       = 320UL;
const unsigned long RF_BTN4_SEQ_TIMEOUT_MS     = 2200UL;
const unsigned long RF_HOLD_RELEASE_MS         = 1000UL;      // Setelah aksi tahan Tombol 4, tombol baru dianggap dilepas bila sinyal hilang selama ini
const unsigned long RF_LEARN_TIMEOUT_MS        = 15000UL;
const uint8_t       RF_TOLERANCE_NORMAL        = 78;
const uint8_t       RF_TOLERANCE_LEARN         = 70;
const unsigned long BEEP_ON_MS                 = 115UL;
const unsigned long BEEP_LONG_ON_MS            = 450UL;
const unsigned long BEEP_GAP_MS                = 120UL;
const unsigned long FINDER_BURST_GAP_MS        = 3000UL;
const uint8_t       FINDER_TOTAL_BURSTS        = 3;

// --- Parameter Sistem Internal ---
const uint8_t       EEPROM_MAGIC_V4                  = 0xC7;
const uint8_t       EEPROM_MAGIC                     = 0xC8;
const unsigned long EEPROM_DEBOUNCE_MS               = 4500UL;
const unsigned long BLE_STATUS_REFRESH_ACTIVE_MS     = 3500UL;  // Ulangan status lewat Bluetooth saat kontak ON / alarm
const unsigned long BLE_STATUS_REFRESH_IDLE_MS       = 10000UL; // ... saat parkir
const unsigned long WS_TELEMETRY_PUSH_MS             = 3500UL;
const unsigned long WS_TELEMETRY_MIN_GAP_MS          = 1500UL;
const unsigned long WS_AUTH_TIMEOUT_MS               = 4000UL;
const uint8_t       AUTH_MAX_FAILS                   = 6;
const unsigned long AUTH_LOCKOUT_MS                  = 20000UL;
const int8_t        AUTO_START_RSSI_MIN              = -86;
const int8_t        AUTO_START_RSSI_MAX              = -47;
const int8_t        AUTO_START_HYSTERESIS_DBM        = 6;
const unsigned long AUTO_OFF_WARN_MS                 = 5000UL;  // Buzzer 5 dtk saat HP menjauh selagi kontak ON (mode Buka Kunci Saja)
const unsigned long AUTO_OFF_WARN_BLINK_MS           = 160UL;
const unsigned long BLE_ANTIBEGAL_WARN_START_MS      = 10000UL; // Detik 10..15 putus BLE saat kontak ON -> buzzer peringatan cepat
const unsigned long BLE_ANTIBEGAL_TIMEOUT_MS         = 15000UL; // Detik 15 putus BLE saat kontak ON -> matikan mesin & kunci Mode Aman
const unsigned long BLE_ANTIBEGAL_WARN_BLINK_MS      = 180UL;
const unsigned long WIFI_MODEM_SLEEP_GRACE_MS        = 30000UL; // Jaga WiFi.setSleep(false) 30 dtk pertama setelah tersambung
const uint16_t      BLE_ADV_MIN_ACTIVE               = 160;      // 100 ms (0.625 ms * 160)
const uint16_t      BLE_ADV_MAX_ACTIVE               = 320;      // 200 ms (0.625 ms * 320)
const uint16_t      BLE_ADV_MIN_ECO                  = 320;      // 200 ms saat parkir diam >= 15 mnt (cepat tersambung saat mendekat)
const uint16_t      BLE_ADV_MAX_ECO                  = 480;      // 300 ms saat parkir diam >= 15 mnt
const uint16_t      BLE_ADV_MIN_SLEEP                = 640;      // 400 ms saat Mode Hemat Daya (tetap responsif <1 dtk)
const uint16_t      BLE_ADV_MAX_SLEEP                = 960;      // 600 ms saat Mode Hemat Daya
const unsigned long BLE_ADV_ECO_IDLE_MS              = 900000UL; // 15 menit parkir diam -> hemat aki
const unsigned long BLE_ADV_SLEEP_IDLE_MS            = 7200000UL;  // 2 jam parkir diam -> hemat aki tahap 2 (400-600 ms)
const uint16_t      BLE_ADV_MIN_DEEP                 = 1280;       // 800 ms saat parkir panjang >= 24 jam
const uint16_t      BLE_ADV_MAX_DEEP                 = 1920;       // 1200 ms saat parkir panjang >= 24 jam
const unsigned long BLE_ADV_DEEP_IDLE_MS             = 86400000UL; // 24 jam parkir diam -> hemat aki tahap 3 (800-1200 ms)

// Guard log debug Serial agar tidak memakan flash / menulis ke UART0 saat USB CDC nonaktif (GPIO20/21 dipakai relay)
#if defined(ARDUINO_USB_CDC_ON_BOOT) && ARDUINO_USB_CDC_ON_BOOT
  #define SARAMA_LOG(...)   Serial.print(__VA_ARGS__)
  #define SARAMA_LOGLN(...) Serial.println(__VA_ARGS__)
  #define SARAMA_LOGF(...)  Serial.printf(__VA_ARGS__)
#else
  #define SARAMA_LOG(...)   do {} while (0)
  #define SARAMA_LOGLN(...) do {} while (0)
  #define SARAMA_LOGF(...)  do {} while (0)
#endif
