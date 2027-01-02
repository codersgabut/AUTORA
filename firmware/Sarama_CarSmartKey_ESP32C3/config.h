#pragma once
#include <Arduino.h>

// ============================================================================
// 1. KONFIGURASI PRODUKSI & IDENTITAS PERANGKAT MOBIL (BIKORA CAR PRO V1.0)
// ============================================================================
#define PCB_V43_X3                  1       // Target hardware eksklusif: PCB BIKORA CAR PRO V4.3 Box X3
#define REQUIRE_SERIAL_LOCK         true
#define COMMERCIAL_LOCKED_SETUP_AP  true
#define HTTP_HMAC_REQUIRED          true    // Strict HTTP HMAC-SHA256 anti-replay untuk semua perintah kontrol
#define RF_STATIC_ALLOW_UNLOCK_START false  // true = remote apa pun selalu boleh Buka/Start, termasuk dalam mode "Wajib dengan HP"
#define FIRMWARE_VERSION            "3.0.46"
#define OTA_MAGIC_MARKER            "SARAMA_CAR_SMARTKEY_ESP32C3_V4"
#define VEHICLE_TYPE                "car"

static const char* DEVICE_NAME       = "Sarama_CarSmartKey_C3";
static const char* DEVICE_HOSTNAME   = "SaramaCarSmartKey";
static const char* SETUP_AP_PREFIX   = "Car_Setup_";
static const char* BLE_NAME_PREFIX   = "Autora_";
static const char* SETUP_AP_PASS     = "mobil1234"; // Hanya fallback jika COMMERCIAL_LOCKED_SETUP_AP=false
static const unsigned long SETUP_AP_IDLE_TIMEOUT_MS = 600000UL; // Auto-matikan Setup AP setelah 10 mnt idle

static const char* DEFAULT_STA_SSID  = "";
static const char* DEFAULT_STA_PASS  = "";
static const char* DEFAULT_SERIAL    = "";

static const uint32_t DEFAULT_RF_KUNCI     = 0;
static const uint32_t DEFAULT_RF_BUKA      = 0;
static const uint32_t DEFAULT_RF_MESIN     = 0;
static const uint32_t DEFAULT_RF_MODE_AMAN = 0;

static const uint16_t HTTP_PORT          = 80;
static const uint16_t WS_PORT            = 81;
static const uint16_t UDP_DISCOVERY_PORT = 4210;
static const uint16_t UDP_ANNOUNCE_PORT  = 4211;
static const char*    UDP_DISCOVERY_MAGIC = "SARAMA_CAR_DISCOVER_V1";

// BLE 5.0 Nordic UART GATT UUIDs (sama dengan Motor agar 1 App Bikora bisa scan keduanya!)
#define CAR_BLE_SERVICE_UUID      "6e400001-b5a3-f393-e0a9-e50e24dcca9e"
#define CAR_BLE_CMD_CHAR_UUID     "6e400002-b5a3-f393-e0a9-e50e24dcca9e"
#define CAR_BLE_STATUS_CHAR_UUID  "6e400003-b5a3-f393-e0a9-e50e24dcca9e"

// ============================================================================
// 2. PEMETAAN PIN HARDWARE PCB BIKORA CAR PRO V4.3 BOX X3 (ESP32-C3 SUPERMINI)
//    8x Relay via 74HC595 + ULN2803A, IMMO_CUT + IGN_SENSE (True Immobilizer), VBAT ADC, 0 Shared Pin
// ============================================================================
// 74HC595 Shift Register -> ULN2803A -> 8x Relay CMA51H-S-DC12V-C (15A)
static const uint8_t PIN_SR_DATA   = 2;   // GPIO2  -> 74HC595 DS   (10k pull-up, strapping HIGH)
static const uint8_t PIN_SR_CLK    = 8;   // GPIO8  -> 74HC595 SHCP (10k pull-up, strapping HIGH)
static const uint8_t PIN_SR_LATCH  = 7;   // GPIO7  -> 74HC595 STCP (10k pull-down)

// Virtual Relay Channel Bits pada 74HC595 (QA=0 .. QH=7)
static const uint8_t PIN_KONTAK    = 0;   // QA -> K1 ON / IG1 (Kabel Putih)
static const uint8_t PIN_AC        = 1;   // QB -> K2 ACC      (Kabel Biru)
static const uint8_t PIN_STARTER   = 2;   // QC -> K3 START    (Kabel Kuning)
static const uint8_t PIN_BUKA      = 3;   // QD -> K4 UNLOCK   (Central Lock)
static const uint8_t PIN_KUNCI     = 4;   // QE -> K5 LOCK     (Central Lock)
static const uint8_t PIN_BUZZER    = 5;   // QF -> K6 SIRINE   (Kabel Pink)
static const uint8_t PIN_SEIN      = 6;   // QG -> K7 SEIN     (Kabel Coklat)
static const uint8_t PIN_IG2       = 7;   // QH -> K8 IG2 / AC (Kabel Hijau)

// Opsi 1 True Immobilizer: Dedicated Gembok 2 (IMMO_CUT -) & Deteksi Jumper Paksa (IGN_SENSE)
static const uint8_t PIN_IMMO_CUT  = 20;  // GPIO20 -> Q1 AO3422 (55V) + PTC1 500mA -> Relay Eksternal NO Fuel Pump/ECU (0-glitch saat boot)
static const uint8_t PIN_IGN_SENSE = 21;  // GPIO21 <- Optocoupler U8 PC817SC Deteksi Jumper +12V IG1 (Active-LOW)

// Input & Sensor Mobil (Semua Pin Mandiri — 0 Shared ADC!)
static const uint8_t PIN_BATTERY_ADC = 0; // GPIO0 (ADC1_CH0) <- Pembagi aki 220k/33k + 100nF + BAT54S (0.05mA, identik Motor V4.0)
static const uint8_t PIN_TOMBOL      = 1; // GPIO1 (ADC1_CH1) <- Tombol Push Start/Stop (D5 + 10k)
static const uint8_t PIN_REM         = 3; // GPIO3 <- Optocoupler U4 PC817C Rem Kaki (Active-LOW)
static const uint8_t PIN_SENSOR      = 4; // GPIO4 <- Optocoupler U5 PC817C Pintu    (Active-LOW)
static const uint8_t PIN_HBK         = 5; // GPIO5 <- Optocoupler U7 PC817C Rem Tangan/Netral (Active-LOW)
static const uint8_t PIN_VIB         = 6; // GPIO6 <- Modul Sensor Getar SW-420 (HIGH saat getar)
static const uint8_t PIN_RESET_BTN   = 9; // GPIO9 <- Tombol RESET SMD (SW1 sisi atas SMD, Active-LOW)
static const uint8_t PIN_RF_RX       = 10;// GPIO10 <- Receiver RF 433MHz RX500 (Direct-Plug JP1)

static const float BATTERY_DIVIDER_RATIO       = (220.0f + 33.0f) / 33.0f; // 7.6667x (15V = 1.96V ADC, bebas clipping hingga 18V)

// ============================================================================
// 3. PARAMETER TIMING, VOLTASE AKI & PROXIMITY
static const int8_t JARAK_DEKAT_BUKA  = -68;  // Dekat: pintu terbuka ~2 m
static const int8_t JARAK_DEKAT_KUNCI = -78;
static const int8_t JARAK_JAUH_BUKA   = -75;  // Jauh: pintu terbuka ~3-4 m
static const int8_t JARAK_JAUH_KUNCI  = -85;
// ============================================================================
static const float BATTERY_DIODE_DROP_V        = 0.37f; // Jatuh tegangan D2 SS310 pada arus papan 0,03-0,25 A (kurva pabrikan: 0,33-0,40 V @25C)
static const int16_t BATTERY_OFFSET_MV_MIN     = -500;  // Batas kalibrasi tegangan aki, sama dengan motor
static const int16_t BATTERY_OFFSET_MV_MAX     = 500;
static const float BATTERY_ENGINE_RUNNING_V    = 13.40f;
static const float BATTERY_ENGINE_DELTA_V      = 0.25f;  // Kenaikan minimal di atas baseline pra-crank untuk membatalkan retry starter
static const float BATTERY_SMART_RISE_MIN_V    = 12.85f; // Lantai minimal deteksi smart charging setelah crank sag
static const float BATTERY_SMART_DELTA_V       = 0.35f;  // Kenaikan minimal di atas baseline pra-crank
static const float BATTERY_CRANK_SAG_MIN_V     = 0.50f;  // Drop minimal saat crank agar sag beban starter terkonfirmasi
static const float BATTERY_LOW_WARN_V          = 11.60f;
static const float OTA_MIN_BATTERY_V           = BATTERY_LOW_WARN_V; // Blokir OTA saat aki <11.6V (tetap izinkan USB bench <5V)
static const float BATTERY_OVERCHARGE_V        = 14.80f;

static const unsigned long DURASI_STARTER_MAX  = 2500UL;
static const unsigned long STARTER_STALL_LIMIT_MS = 1200UL; // Program tertahan saat starter berputar -> timer mandiri memutus starter
static const unsigned long SMART_CRANK_MIN_MS  = 400UL;
static const uint8_t       SMART_CRANK_CONFIRM_TICKS = 2;    // Minimal 2 pembacaan berturut-turut untuk cutoff dV
static const unsigned long SMART_CRANK_HOLD_MS       = 120UL;// Tahan kenaikan dV minimal 120ms agar bebas lonjakan sesaat
static const uint8_t       STARTER_COOLDOWN_MAX_CRANKS = 3;
static const unsigned long STARTER_COOLDOWN_WINDOW_MS  = 20000UL;
static const unsigned long STARTER_COOLDOWN_LOCK_MS    = 5000UL;
static const unsigned long DURASI_AC_JEDA_MS   = 2500UL;
static const unsigned long PULSA_PINTU_MS      = 350UL;
static const unsigned long BUKA_SETELAH_MATI_MS = 1000UL; // Jeda buka kunci otomatis sesudah mesin dimatikan
static const unsigned long REM_TANGAN_BUKA_HOLD_MS = 1000UL;   // Rem tangan harus bertahan ditarik sebelum kunci dibuka (opsional)
static const unsigned long ACC_TAHAN_MS            = 600000UL; // ACC bertahan sesudah mesin dimatikan, paling lama 10 menit (opsional)
static const float         BATTERY_ISI_LEMAH_V     = 12.50f;   // Mesin hidup tetapi tegangan di bawah ini terus = pengisian lemah (belum dikalibrasi di mobil)
static const float         BATTERY_ISI_PULIH_V     = 13.00f;
static const unsigned long ISI_LEMAH_HOLD_MS       = 180000UL;
static const unsigned long DEBOUNCE_INPUT_MS   = 45UL;
static const unsigned long DOOR_UNLOCKED_HOLD_MS = 500UL; // Sakelar pintu yang bergetar di jalan rusak tidak dianggap pintu dibuka
static const unsigned long RESET_HOLD_MS       = 5000UL;
static const unsigned long RF_HOLD_START_MS    = 2000UL;
static const unsigned long RF_FINDER_PANIC_HOLD_MS = 2800UL;     // Tahan Tombol 3 (Cari) ~2,8 detik -> Panic Alarm 30 dtk
static const unsigned long RF_PACKET_GAP_MS    = 450UL;
static const unsigned long RF_LEARN_TIMEOUT_MS = 15000UL;
static const unsigned long AUTH_LOCKOUT_MS      = 20000UL;
static const uint8_t       AUTH_MAX_FAILS       = 6;
#define REQUIRE_HANDBRAKE_REMOTE_START true  // Keselamatan OEM: Remote Start wajib Rem Tangan/Netral (PIN_HBK) aktif
static const unsigned long FINDER_BURST_GAP_MS       = 3000UL;   // Cari Mobil sama dengan Cari Motor: 3 bunyi pendek, jeda 3 dtk, diulang 3 kali
static const uint8_t       FINDER_TOTAL_BURSTS       = 3;
static const unsigned long ALARM_MAX_DURATION_MS     = 35000UL;  // Standar OEM: alarm pintu/getar auto-stop 35 dtk (tetap re-armed) agar aki tidak tekor
static const unsigned long PANIC_ALARM_MS            = 30000UL;  // Mode Panic: sirine + hazard penuh 30 detik
static const uint8_t       ALARM_VIB_MAX_CYCLES      = 3;        // Batas maks 3 siklus pemicu sensor getar per sesi kunci (pintu paksa tetap selalu bunyi)
static const unsigned long PUSH_EMERGENCY_STOP_HOLD_MS = 2000UL; // Saat rem tangan turun (melaju), matikan mesin via tombol wajib tahan 2 dtk
static const unsigned long HIJACK_WARN_MS            = 30000UL;  // Anti-Begal Tahap 1: 0..30 dtk beep peringatan di kabin
static const unsigned long HIJACK_SIREN_MS           = 60000UL;  // Anti-Begal Tahap 2: 30..60 dtk sirine + hazard penuh
static const unsigned long HIJACK_STOP_HOLD_MS       = 3000UL;   // Anti-Begal Tahap 3: rem tangan/Netral aktif >= 3 dtk (satu-satunya bukti mobil berhenti)
static const unsigned long HIJACK_DOOR_MEMORY_MS     = 120000UL; // Pelaku menutup pintu saat HP korban masih dekat -> tetap diingat 2 menit
static const unsigned long BENGKEL_AUTO_OFF_MS       = 14400000UL; // Auto-matikan Mode Bengkel/Valet setelah 4 jam idle (kontak/mesin OFF)
static const unsigned long REMOTE_START_CUTOFF_MS    = 600000UL; // Hanya fitur Panaskan: mesin mati sendiri setelah 10 menit bila tidak ada yang mengemudi
static const unsigned long REMOTE_START_MIN_MS       = 60000UL;  // Minimum 1 menit
static const unsigned long START_LUAR_BATAS_MS       = 900000UL;  // Mesin dari tombol 4 / aplikasi mati sendiri 15 menit bila tidak ada yang mengemudi
static const unsigned long START_LUAR_PERINGATAN_MS  = 60000UL;   // Bip peringatan 1 menit sebelumnya
static const unsigned long REMOTE_START_MAX_MS       = 900000UL; // Maksimum 15 menit
static const unsigned long CRANK_RETRY_WINDOW_MS       = 60000UL;   // Rem tangan turun: starter ulang via tombol hanya boleh <= 60 dtk setelah crank terakhir (mesin mungkin sudah hidup)
static const unsigned long KONTAK_IDLE_AUTO_OFF_MS      = 180000UL;  // Auto-OFF kontak IG1/ON idle 3 menit jika mesin tidak hidup (ACC-only tetap 20 menit)
static const unsigned long VIBRATION_WARNAWAY_WINDOW_MS = 10000UL;   // Jendela 10 dtk: getaran ke-1 peringatan singkat, getaran ke-2 picu sirine penuh
static const unsigned long VIBRATION_POST_QUIET_MS      = 1200UL;    // Jeda tenang 1.2 dtk setelah bunyi/relay agar SW-420 tidak self-trigger
static const unsigned long VIBRATION_IDLE_SETTLE_MS     = 350UL;     // Sensor wajib diam dulu sebelum siaga (cegah alarm terus bila trimpot terlalu peka)
static const unsigned long VIBRATION_PULSE_WINDOW_MS    = 900UL;     // Sentakan dihitung dalam jendela ini
static const uint32_t      VIBRATION_MIN_PULSE_US       = 1000UL;    // Pulsa lebih pendek dianggap derau kabel
static const unsigned long BRAKE_ALARM_DELAY_MS         = 1500UL;    // Beri waktu menekan tombol start untuk PIN Darurat sebelum alarm rem berbunyi
static const unsigned long RF_HOLD_RELEASE_MS           = 1000UL;    // Setelah aksi tahan, tombol mesin baru dianggap dilepas bila sinyal hilang selama ini
static const unsigned long VIBRATION_CYCLE_RESET_MS     = 1800000UL; // Reset batas siklus alarm getar setelah 30 menit tenang
static const unsigned long RF_WIFI_RESET_SEQ_GAP_MS     = 2200UL;    // Jeda antar klik cepat tombol mesin RF (3x klik + tahan 2 dtk -> Setup AP)
static const float         MODULE_TEMP_WARN_C           = 80.0f;     // Ambang peringatan suhu modul tinggi (warning saja, tidak memutus mesin)
static const unsigned long EMERG_PIN_HOLD_ENTER_MS      = 3000UL;    // Hybrid PIN: injak rem + tahan Push Start 3 dtk untuk masuk mode PIN
static const unsigned long EMERG_PIN_DIGIT_GAP_MS       = 1400UL;    // Jeda antar digit PIN 1..5 (kaki boleh lepas rem saat mengetuk digit)
static const unsigned long EMERG_PIN_TIMEOUT_MS         = 25000UL;   // Batal otomatis jika diam 25 dtk saat input PIN

static const int8_t BLE_PROXIMITY_UNLOCK_RSSI  = -72;
static const int8_t BLE_PROXIMITY_LOCK_RSSI    = -82;
static const uint16_t      BLE_ADV_MIN_ACTIVE  = 160;      // 100 ms
static const uint16_t      BLE_ADV_MAX_ACTIVE  = 320;      // 200 ms
static const uint16_t      BLE_ADV_MIN_ECO     = 320;      // 200 ms saat parkir diam >= 15 mnt (cepat tersambung saat mendekat)
static const uint16_t      BLE_ADV_MAX_ECO     = 480;      // 300 ms saat parkir diam >= 15 mnt
static const unsigned long BLE_ADV_ECO_IDLE_MS = 900000UL; // 15 menit parkir diam
static const uint16_t      BLE_ADV_MIN_SLEEP   = 640;      // 400 ms saat parkir panjang >= 2 jam
static const uint16_t      BLE_ADV_MAX_SLEEP   = 960;      // 600 ms saat parkir panjang >= 2 jam
static const unsigned long BLE_ADV_SLEEP_IDLE_MS = 7200000UL; // 2 jam parkir diam -> interval BLE ekstra hemat
static const uint16_t      BLE_ADV_MIN_DEEP      = 1280;      // 800 ms saat parkir panjang >= 24 jam
static const uint16_t      BLE_ADV_MAX_DEEP      = 1920;      // 1200 ms saat parkir panjang >= 24 jam
static const unsigned long BLE_ADV_DEEP_IDLE_MS  = 86400000UL; // 24 jam parkir diam -> hemat aki tahap 3 (800-1200 ms)

static const unsigned long WIFI_AUTO_OFF_IDLE_MS       = 600000UL; // 10 mnt tanpa Hotspot -> parkir radio WiFi (BLE tetap aktif)
static const unsigned long WIFI_ON_DEMAND_WINDOW_MS    = 180000UL; // Jendela 3 mnt saat WiFi dibangunkan on-demand (wifi/on)
static const unsigned long WIFI_MODEM_SLEEP_GRACE_MS   = 30000UL;
static const unsigned long BATTERY_POLL_INTERVAL_MS    = 2000UL;
static const unsigned long BATTERY_CUTOFF_HOLD_MS      = 30000UL;
static const float         BATTERY_CUTOFF_V            = 11.40f;
static const float         BATTERY_RECOVERY_V          = 12.00f;
static const float         BATTERY_ENGINE_STALL_V      = 12.40f; // Toleran smart-charging idle (12.5-13.0V) agar tidak salah deteksi stall
static const unsigned long TELEMETRY_PUSH_INTERVAL_MS  = 4000UL;
static const unsigned long EEPROM_DEBOUNCE_MS          = 4500UL;

// Guard log debug Serial agar tidak memakan flash / menulis ke UART0 saat USB CDC nonaktif (GPIO20/21 dipakai hardware)
#if defined(ARDUINO_USB_CDC_ON_BOOT) && ARDUINO_USB_CDC_ON_BOOT
  #define SARAMA_LOG(...)   Serial.print(__VA_ARGS__)
  #define SARAMA_LOGLN(...) Serial.println(__VA_ARGS__)
  #define SARAMA_LOGF(...)  Serial.printf(__VA_ARGS__)
#else
  #define SARAMA_LOG(...)   do {} while (0)
  #define SARAMA_LOGLN(...) do {} while (0)
  #define SARAMA_LOGF(...)  do {} while (0)
#endif
