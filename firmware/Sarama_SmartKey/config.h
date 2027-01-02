#pragma once

// ============================================================================
// [KONFIGURASI PRODUKSI MASAL] - SATU FIRMWARE UNTUK SEMUA UNIT
// ============================================================================
// Kosongkan STA_SSID / STA_PASS agar unit baru otomatis masuk Mode Setup AP
// (`SmartKey_Setup_XXXX` di 192.168.4.1) dan pengguna mengatur Hotspot lewat aplikasi.
// Jika diisi selain "", unit langsung memakai kredensial ini sebagai bawaan.
const char*    STA_SSID          = "";          // Bawaan kosong -> Setup AP pertama kali
const char*    STA_PASS          = "";          // Password Hotspot (0 atau 8..63 karakter)

// Kosongkan SERIAL_PREFIX agar modul otomatis membuat Serial Number unik per chip
// (disimpan permanen di EEPROM, atau dapat diatur manual via `serial set <SN>`).
const char*    SERIAL_PREFIX     = "";

// Kode Remote Fisik RF 433MHz (EV1527 / PT2262)
// Bawaan pabrik = 0 agar tidak ada dua modul berbagi kode remote yang sama.
// Pairing dilakukan saat QC via Serial (`rf learn 1..4`) atau oleh pembeli lewat Aplikasi/Web.
const uint32_t RF_CODE_AMAN      = 0;           // Tombol 1: LOCK / Mode Aman
const uint32_t RF_CODE_NORMAL    = 0;           // Tombol 2: UNLOCK / Mode Normal
const uint32_t RF_CODE_BEEP      = 0;           // Tombol 3: Finder Motor (3x3 Beep)
const uint32_t RF_CODE_STARTSTOP = 0;           // Tombol 4: Start / Stop Mesin (tahan 2-3 dtk)
// ============================================================================

// --- Identitas Perangkat, Keamanan, Mode Setup AP & Port (Permanen) ---
#define REQUIRE_SERIAL_LOCK      true
#define FIRMWARE_VERSION         "3.1.20"
#define BIKORA_OTA_MAGIC_MARKER  "BIKORA_SMARTKEY_ESP8266_V2"
const char*    DEVICE_NAME       = "Sarama_SmartKey";
const char*    DEVICE_HOSTNAME   = "SaramaSmartKey";
const char*    SETUP_AP_PREFIX   = "Autora_Setup_";
// Saklar Produksi Massal Setup AP (1 baris untuk semua aturan Setup AP):
// - false: Mode Praktis / Mandiri (belum cetak stiker Serial unik per boks -> sandi "srmkey1234" & auto-isi Serial)
// - true : Mode Retail Terkunci (wajib cetak stiker/kartu Serial unik -> sandi = Serial unit & /setup/info tidak kirim plaintext)
#define        COMMERCIAL_LOCKED_SETUP_AP true
#define        SETUP_AP_USE_SERIAL_PASS   COMMERCIAL_LOCKED_SETUP_AP
#define        RF_STATIC_ALLOW_UNLOCK_START false // Anti-replay: Buka/Start dari remote wajib HP pemilik, PIN, atau izin "Tanpa HP"
#define        HTTP_HMAC_REQUIRED         true  // Strict HTTP HMAC-SHA256 anti-replay untuk semua perintah kontrol
const char*    SETUP_AP_PASS     = "srmkey1234"; // Sandi cadangan WPA2 minimal 8 karakter bila COMMERCIAL_LOCKED_SETUP_AP = false
const unsigned long SETUP_AP_IDLE_TIMEOUT_MS = 600000UL; // 10 menit tanpa aktivitas di Setup AP -> keluar otomatis demi keamanan
const uint16_t HTTP_PORT          = 80;
const uint16_t WS_PORT            = 81;
const uint16_t UDP_DISCOVERY_PORT = 4210;
const uint16_t UDP_ANNOUNCE_PORT  = 4211;
const char*    UDP_DISCOVERY_MAGIC = "BIKORA_DISCOVER_V1";

// --- Pemetaan Pin Permanen PCB Sarama Controller (2025_V3.0) ---
#define PIN_RELAY_KONTAK         D6   // GPIO12 -> IC2 IN2/OUT2 -> Relay KONTAK (Active-HIGH)
#define PIN_RELAY_STARTER        D5   // GPIO14 -> IC2 IN1/OUT1 -> Relay STARTER + REM paralel (Active-HIGH)
#define PIN_RELAY_STANDAR        D7   // GPIO13 -> IC2 IN5/OUT5 -> Relay STANDAR (Active-HIGH, bypass standar samping saat kontrol App/RF)
#define PIN_VIBRATION_SENSOR     D0   // GPIO16 -> Sensor Getar HW-072 (DO Output) tanpa ubah PCB (D0 NC di V3.0, pakai INPUT_PULLDOWN_16)
#define ENABLE_VIBRATION_SENSOR_D0  true  // Set false jika sensor getar HW-072 belum dipasang atau ingin dinonaktifkan sementara
#define VIBRATION_SENSOR_ACTIVE_LOW false // HW-072 (SW-420 + LM393): diam = LOW (LED DO padam), bergetar = HIGH (LED DO menyala)
#define PIN_RELAY_AUX_UNUSED     D3   // GPIO0  -> IC2 IN4/OUT4 (tidak dipakai; selalu LOW saat boot agar relay K5 pada PCB V3.0/V3.1 tidak mengambang)
#define PIN_RELAY_BEEP           D4   // GPIO2  -> OK-BEEP (Katoda Pin 2, Anoda Pin 1 ke 3V3 via 102B 1k) -> IC2 IN3/OUT3 -> Relay BEEP (Active-LOW: HIGH=Diam, LOW=Bunyi)

#define PIN_RF_RECEIVER          D1   // GPIO5  -> Data Receiver RF 433MHz (Header JP1 Pin 3)
#define PIN_KONTAK_FISIK         D2   // GPIO4  -> OK-IN + resistor pull-down 103A (10k ke GND, diam = LOW)
#define ENABLE_KONTAK_FISIK_D2   true // Aktif agar kunci kontak fisik (OK-IN) menghidupkan kelistrikan di Mode Normal & memicu alarm di Mode Aman
#define KONTAK_FISIK_ACTIVE_LOW  false // PCB V3.0: diam/kunci OFF = LOW (pull-down 103A), kunci ON = HIGH via OK-IN
#define PIN_STARTER_FISIK        A0   // ADC    -> D1 + 103B (10k pull-up ELCO+) -> Tombol Starter Fisik kabel kuning (Diam >900, Ditekan <350)

// --- Parameter Timing & Keamanan Yamaha NMAX 155 (ms) ---
const unsigned long WIFI_RECONNECT_MS          = 9000UL;      // Biarkan 1x scan + WPA2 + DHCP tuntas tanpa dipotong paksa (0..5 mnt)
const unsigned long WIFI_RECONNECT_MED_MS      = 12000UL;     // Interval retry sedang (5..20 mnt terputus)
const unsigned long WIFI_RECONNECT_SLOW_MS     = 15000UL;     // Interval retry parkir lama (>20 mnt)
const unsigned long WIFI_BACKOFF_MED_AFTER_MS  = 300000UL;    // Mulai backoff sedang setelah 5 menit parkir terputus
const unsigned long WIFI_BACKOFF_SLOW_AFTER_MS = 1200000UL;   // Mulai backoff lambat setelah 20 menit parkir terputus
const unsigned long HOTSPOT_LOSS_WARN_START_MS = 6000UL;      // Detik ke-6..10 saat kontak ON -> buzzer peringatan cepat
const unsigned long HOTSPOT_LOSS_WARN_BLINK_MS = 140UL;       // Kedip cepat (140ms ON / 140ms OFF) 4 detik terakhir sebelum auto-lock
const unsigned long HOTSPOT_LOSS_TIMEOUT_MS    = 10000UL;     // Minimal 10 dtk hotspot putus -> kunci / anti-begal (mengikuti setelan anti-begal bila lebih lama)
const unsigned long TRIP_RECONNECT_GRACE_MS    = 30000UL;     // Setelah modul restart di jalan, HP diberi waktu ekstra untuk tersambung lagi
const unsigned long IDLE_SLEEP_TIMEOUT_MS      = 43200000UL;  // 12 jam idle -> kunci Mode Aman & radio hanya mengintip hotspot tiap 1 menit
const unsigned long WIFI_PS_DEEP_SLEEP_MS      = 60000UL;     // Selang mengintip hotspot setelah 12 jam (HP pemilik tetap tersambung sendiri dalam ~1 menit)
const unsigned long WAKE_RESLEEP_MS            = 600000UL;    // Dibangunkan kunci/tombol starter tanpa HP selama 10 menit -> kembali ke Mode Hemat
const unsigned long WIFI_PS_START_AFTER_MS     = 1800000UL;   // Mulai siklus Smart Short-Probe setelah 30 menit parkir tanpa Hotspot (parkir sebentar tetap instan)
const unsigned long WIFI_PS_MED_AFTER_MS       = 3600000UL;   // Interval tidur sedang (12 dtk) setelah 1 jam terputus
const unsigned long WIFI_PS_LONG_AFTER_MS      = 7200000UL;   // Interval tidur panjang (18 dtk, duty cycle ~10%) setelah 2 jam terputus
const unsigned long WIFI_PS_WAKE_WINDOW_MS     = 18000UL;     // Jendela koneksi penuh 18 dtk saat SSID Hotspot terdeteksi agar WPA2 + DHCP tuntas stabil
const unsigned long AUTO_RELOCK_IDLE_MS        = 45000UL;     // OEM Re-Arm: auto-lock kembali ke Mode Aman bila 45 dtk tidak ada kontak ON setelah Unlock
const unsigned long IDLE_IGNITION_AUTO_OFF_MS  = 120000UL;    // OEM Auto-OFF Kontak idle 2 menit (anti-aki tekor)
const unsigned long BENGKEL_AUTO_OFF_MS        = 14400000UL;  // Auto-matikan Mode Bengkel/Valet setelah 4 jam idle (kontak OFF)
const unsigned long MAX_STARTER_MS             = 8000UL;      // Pengaman darurat cut-off maksimal starter (8 dtk jika WiFi putus saat tombol ditekan)
const unsigned long STARTER_STALL_LIMIT_MS     = 1200UL;      // Program tertahan jaringan selama starter berputar -> timer perangkat keras memutus starter
const unsigned long START_RETRY_MIN_MS         = 5000UL;      // START dari aplikasi boleh diulang 5..30 dtk setelah starter berhenti (mesin gagal hidup)
const unsigned long START_RETRY_MAX_MS         = 30000UL;
const unsigned long ENGINE_STILL_REMIND_MS     = 600000UL;    // Kontak ON 10 menit tanpa getaran mesin -> 3x beep pengingat (anti-aki tekor)
const unsigned long BYPASS_PRE_STARTER_MS      = 180UL;       // Jeda bypass Rem+Standar sebelum Starter crank
const unsigned long FUEL_PUMP_DELAY_MS         = 2500UL;      // Default jeda 2,5 detik pompa bensin injeksi (dapat dikalibrasi 0..4000ms di EEPROM)
const unsigned long FUEL_PUMP_MIN_MS           = 0UL;         // 0 ms untuk motor karburator (tanpa pompa bensin elektrik)
const unsigned long FUEL_PUMP_MAX_MS           = 4000UL;      // Batas atas jeda pompa bensin
const unsigned long AUTO_CRANK_MS              = 1000UL;      // Default durasi crank otomatis 1,0 dtk (dapat dikalibrasi 400..2500ms di EEPROM)
const unsigned long STARTER_CRANK_MIN_MS       = 400UL;       // Batas minimum durasi crank otomatis (Honda ACG / starter ringan)
const unsigned long STARTER_CRANK_MAX_MS       = 2500UL;      // Batas aman maksimum durasi crank otomatis (anti overheat dinamo)
const uint8_t       STARTER_COOLDOWN_MAX_CRANKS = 3;          // Maks 3x crank berturut dalam 20 dtk -> jeda pendinginan dinamo 5 dtk
const unsigned long STARTER_COOLDOWN_WINDOW_MS = 20000UL;
const unsigned long STARTER_COOLDOWN_LOCK_MS   = 5000UL;
const unsigned long WARMUP_DEFAULT_MS          = 180000UL;    // Default pemanasan mesin native 3 menit (auto-cutoff aman meski HP padam)
const unsigned long WARMUP_MIN_MS              = 30000UL;     // Minimum 30 detik
const unsigned long WARMUP_MAX_MS              = 600000UL;    // Maksimum 10 menit
const unsigned long MODE_AMAN_ALARM_MS         = 10000UL;     // Durasi sirine saat kontak D2 dipaksa ON di Mode Aman
const unsigned long ALARM_ON_MS                = 180UL;       // Durasi ON sirine alarm Mode Aman (SFM-27 Active 95dB + Relay)
const unsigned long ALARM_OFF_MS               = 140UL;       // Durasi OFF sirine alarm Mode Aman agar ketukan tajam & kontak relay dingin
const unsigned long PHYSICAL_KEY_DEBOUNCE_MS   = 60UL;        // Debounce kunci kontak fisik D2
const unsigned long VIBRATION_ARM_DELAY_MS     = 2500UL;      // Jeda 2,5 dtk setelah masuk Mode Aman agar beep/klik relay/turun dari motor tidak memicu alarm
const unsigned long VIBRATION_POST_QUIET_MS    = 1200UL;      // Jeda 1,2 dtk setelah buzzer/sirine berhenti agar getaran suara buzzer tidak memicu ulang alarm
const unsigned long VIBRATION_IDLE_SETTLE_MS   = 350UL;       // Pin D0 wajib stabil diam (LOW) minimal 350ms sebelum sensor aktif (cegah alarm nonstop saat trimpot terlalu sensitif)
const unsigned long VIBRATION_MIN_PULSE_MS     = 15UL;        // Abaikan noise/glitch EMI WiFi singkat (<15ms)
const unsigned long VIBRATION_SUSTAINED_MS     = 120UL;       // Getaran terus-menerus >=120ms langsung dianggap benturan nyata
const unsigned long VIBRATION_PULSE_WINDOW_MS  = 900UL;       // Jendela hitung 2x pulsa getar nyata dalam 900ms
const uint8_t       VIBRATION_REQUIRED_PULSES   = 2;           // Minimal 2 pulsa getar nyata sebelum membunyikan sirine (anti angin/senggolan halus)
const unsigned long VIBRATION_WARNAWAY_WINDOW_MS = 10000UL;    // Jendela 10 dtk: senggolan ke-2 memicu Full Alarm 10 dtk
const unsigned long VIBRATION_ALARM_COOLDOWN_MS = 3000UL;      // Jeda aman 3 dtk setelah siklus alarm 10 dtk selesai sebelum siap deteksi ulang
const uint8_t       ALARM_VIB_MAX_CYCLES        = 3;           // Standar OEM: batas maks 3 siklus sirine penuh per sesi parkir (reset 30 mnt tenang / Mode Normal)
const unsigned long VIBRATION_CYCLE_RESET_MS    = 1800000UL;   // Reset hitungan siklus setelah 30 menit tenang
const unsigned long PHYSICAL_STARTER_POLL_MS   = 35UL;        // Interval baca A0 responsif untuk multi-klik tombol starter
const int           STARTER_A0_PRESS_MAX       = 350;         // Ambang tekan tombol starter A0
const int           STARTER_A0_RELEASE_MIN     = 650;         // Ambang lepas tombol starter A0
const unsigned long STARTER_CLICK_GAP_MS         = 550UL;       // Jeda maksimum antar-ketukan multi-klik starter (550 ms)
const unsigned long STARTER_INJECTION_DELAY_MS   = 800UL;       // Jeda aman pompa injeksi setelah kontak ON sebelum boleh starter
const unsigned long STARTER_CRANK_HOLD_MS        = 280UL;       // Tahan >=280ms saat Kontak ON (belum hidup) untuk memutar dinamo; ketukan singkat tidak memutar dinamo
const unsigned long STARTER_RESTART_HOLD_MS      = 950UL;       // Jika mesin sudah hidup, ketukan cepat 1x/2x/3x 100% tidak memutar dinamo (tahan >=950ms hanya untuk starter ulang darurat)
const unsigned long STARTER_STOP_HOLD_MS         = 800UL;       // Saat mesin hidup, matikan lewat 2x ketuk lalu tahan >=800ms (cegah tertekan tak sengaja saat melaju)
const unsigned long SMARTKEY_IDLE_KONTAK_MS      = 60000UL;     // Auto-OFF kontak & kunci kembali ke Mode Aman jika 1 menit tanpa perintah starter setelah 3x klik
const int8_t        SMARTKEY_STARTER_MIN_RSSI_DBM = -78;        // Batas kedekatan sinyal HP (~1-4 m) agar 3x klik starter stang di Mode Aman tidak bisa dipakai saat HP jauh (15-20 m)
const unsigned long RF_DEBOUNCE_MS             = 500UL;       // Anti-dobel tekan sinyal remote 433MHz (Tombol 1, 2, 3) — responsif tanpa pantulan
const unsigned long RF_LOCK_SLEEP_HOLD_MS      = 2400UL;      // Tahan Tombol 1 (LOCK) ~2,4 detik saat Kontak OFF -> Kunci Mode Aman + Masuk Mode Hemat Daya (WiFi OFF)
const unsigned long RF_LOCK_PANIC_WINDOW_MS    = 2500UL;      // Jendela 2,5 dtk untuk 2x tekan cepat Tombol 1 (LOCK) dari posisi mesin ON -> Sirine Panic Anti-Begal 10 dtk
const unsigned long RF_UNLOCK_WAKE_HOLD_MS     = 2400UL;      // Tahan Tombol 2 (UNLOCK) ~2,4 detik -> Buka Mode Normal + Bangunkan WiFi dari Mode Hemat Daya (WiFi ON)
const unsigned long RF_FINDER_PANIC_HOLD_MS    = 2800UL;      // Tahan Tombol 3 (Cari) ~2,8 detik -> Panic Alarm 30 dtk
const unsigned long PANIC_ALARM_MS             = 30000UL;     // Mode Panic: sirine penuh 30 detik (ESP8266 tanpa relay sein)
const unsigned long RF_STARTSTOP_HOLD_MS       = 2400UL;      // Tombol 4 wajib ditahan ~2,4 detik (2-3 dtk): 1x tahan = Start/Stop, 3x cepat + 1x tahan = Reset WiFi Setup AP
const unsigned long RF_HOLD_PACKET_GAP_MS      = 900UL;       // Batas jeda antar paket RF 433MHz saat tombol ditahan (tahan 1-2 paket drop di jarak jauh)
const unsigned long RF_BTN4_PRESS_GAP_MS       = 320UL;       // Batas lepas tombol antar pencetan cepat Tombol 4
const unsigned long RF_BTN4_SEQ_TIMEOUT_MS     = 2200UL;      // Batas jeda maksimal antar pencetan kombinasi Tombol 4 (3x cepat + 1x panjang)
const unsigned long RF_HOLD_RELEASE_MS         = 1000UL;      // Setelah aksi tahan Tombol 4, tombol baru dianggap dilepas bila sinyal hilang selama ini
const unsigned long RF_LEARN_TIMEOUT_MS        = 15000UL;     // Auto-batal mode rekam RF setelah 15 detik bila tidak ada sinyal tombol remote
const uint8_t       RF_TOLERANCE_NORMAL        = 78;          // Toleransi pulsa RF harian lebih peka untuk remote jarak jauh
const uint8_t       RF_TOLERANCE_LEARN         = 70;          // Toleransi lebih ketat saat mode rekam agar bebas noise RF acak
const unsigned long BEEP_ON_MS                 = 115UL;       // Beep pendek 115ms (resonansi penuh SFM-27 Active + tarik relay bersih)
const unsigned long BEEP_LONG_ON_MS            = 450UL;       // Beep panjang 450ms (Hotspot terputus & keluar Mode Hemat Daya)
const unsigned long BEEP_GAP_MS                = 120UL;       // Jeda antar beep 120ms agar kontak relay lepas sempurna & gema SFM-27 tidak menyatu
const unsigned long FINDER_BURST_GAP_MS        = 3000UL;      // Jeda 3 detik antar siklus 3 beep pendek Finder Motor
const uint8_t       FINDER_TOTAL_BURSTS        = 3;           // 3 siklus Finder Motor (3 beep pendek, jeda 3 dtk, 3x berturut-turut)

// --- Parameter Sistem Internal ---
const uint8_t       EEPROM_MAGIC_V4                  = 0xC7;
const uint8_t       EEPROM_MAGIC                     = 0xC8;
const unsigned long EEPROM_DEBOUNCE_MS               = 4500UL;
const unsigned long WS_TELEMETRY_PUSH_MS             = 3500UL;
const unsigned long WS_TELEMETRY_MIN_GAP_MS          = 1500UL;
const unsigned long WS_AUTH_TIMEOUT_MS               = 4000UL;
const uint8_t       AUTH_MAX_FAILS                   = 6;
const unsigned long AUTH_LOCKOUT_MS                  = 20000UL;
const int8_t        AUTO_START_RSSI_MIN              = -86;     // Batas terjauh untuk jarak keyless lebih lebar (~3 m+ di balik bodi)
const int8_t        AUTO_START_RSSI_MAX              = -47;     // Batas terdekat (~0,6 m ON / ~1,2 m OFF)
const int8_t        AUTO_START_HYSTERESIS_DBM        = 6;       // Jarak histeresis Auto-OFF (threshold - 6 dBm)
const unsigned long AUTO_OFF_WARN_MS                 = 5000UL;  // Buzzer 5 dtk saat HP menjauh selagi kontak ON (mode Buka Kunci Saja)
const unsigned long AUTO_OFF_WARN_BLINK_MS           = 160UL;
