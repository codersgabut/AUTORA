#pragma once

// ============================================================================
// KEYLESS MOTOR (berkas bersama: harus identik di ESP32-C3 dan ESP8266)
// ============================================================================
// Satu tempat untuk semua keputusan jarak. Bluetooth dan Wi-Fi hanya memasok sinyal; keputusannya di sini.
//
// Mode "Buka & Hidupkan Mesin" (keylessStart = true):
//   Mendekat (~3 m) : langsung membuka kunci dan menyalakan mesin di semua kondisi (baik terkunci otomatis maupun
//                     dikunci manual), kecuali bila kunci kontak baru dipaksa orang saat terkunci (autoStartTampered).
//                     Jeda pompa bensin tetap mengikuti setelan (cfg.fuelPumpDelayMs).
//   Menjauh         : langsung mematikan kontak & mengunci bila mesin mati; bila mesin mungkin hidup, langsung
//                     melepas bypass standar samping (tanpa tunggu buzzer 5 dtk dan tanpa syarat Uji Standar Samping).
//                     Saat standar samping ke bawah, mesin langsung mati seketika lalu kontak dimatikan & dikunci
//                     setelah konfirmasi tegangan singkat (ESP32-C3). Saat standar samping naik (melaju), mesin tetap aman hidup.
//
// Mode "Buka Kunci Saja" (keylessStart = false):
//   Mendekat : membuka kunci tanpa menyalakan mesin.
//   Menjauh  : mesin mati -> kunci otomatis. Kontak ON -> buzzer 5 dtk, lalu hanya melepas bypass yang sudah teruji.
static const unsigned long KEYLESS_CEK_MS            = 250UL;     // Cek 4x/detik agar respons mendekat/menjauh instan
static const uint8_t       KEYLESS_PENUH_DEKAT_TIK   = 1;         // Mode penuh: langsung buka & nyala pada tik pertama <= ~3 m (0..250 ms)
static const uint8_t       KEYLESS_PENUH_JAUH_TIK    = 4;         // Mode penuh: 1,0 dtk jauh/putus = langsung mati & kunci
static const unsigned long KEYLESS_PENUH_PERGI_MIN_MS = 1500UL;   // Jeda anti ping-pong singkat 1,5 dtk (bukan 30 dtk / 5 mnt)
static const unsigned long KEYLESS_PENUH_COOLDOWN_MS = 5000UL;    // Bila standar naik (mesin tetap hidup), cek ulang tiap 5 dtk
static const uint8_t       KEYLESS_BUKA_DEKAT_TIK    = 4;         // Mode buka saja: 1,0 dtk stabil dekat
static const uint8_t       KEYLESS_BUKA_JAUH_TIK     = 12;        // Mode buka saja: 3,0 dtk jauh/putus
static const uint8_t       KEYLESS_TENANG_TIK        = 120;       // Dekat 30 dtk: peringatan menjauh mode buka saja boleh bunyi lagi
static const uint8_t       KEYLESS_PERINGATAN_MAKS   = 3;         // Sinyal yang naik turun di jalan tidak membuat buzzer berulang terus
static const unsigned long KEYLESS_BUKA_PERGI_MIN_MS = 10000UL;   // Mode buka saja: jeda pergi minimal 10 dtk
static const unsigned long KEYLESS_PERGI_LAMA_MS     = 120000UL;  // Mode buka saja: tadi terbuka tetapi tidak dipakai (2 mnt)
static const unsigned long BYPASS_STANDAR_MAKS_MS    = 180000UL;  // Setelah mesin menyala 3 menit, standar samping kembali seperti pabrik
static const unsigned long UJI_TURUN_MAKS_MS         = 2500UL;    // Tegangan harus turun secepat ini setelah bypass dilepas
static const unsigned long UJI_TAHAN_PASANG_MS       = 6000UL;    // Uji pemasangan manual: tahan 6 dtk
static const unsigned long UJI_TAHAN_PERGI_MS        = 1200UL;    // Saat pemilik menjauh: konfirmasi cepat 1,2 dtk lalu matikan kontak & kunci
static const unsigned long UJI_REDA_MS               = 4000UL;    // Getaran sisa saat mesin berhenti tidak dihitung (khusus uji pasang)
static const float         UJI_BEDA_V                = 0.35f;
static const float         UJI_MATI_V                = 13.15f;

enum JarakHp : uint8_t { JARAK_JAUH, JARAK_ANTARA, JARAK_DEKAT };
enum UjiMesin : uint8_t { UJI_TIDAK, UJI_PERGI, UJI_PASANG, UJI_WARMUP };

static bool          klSambungan            = false; // Ada sambungan HP pemilik saat ini
static bool          klDekatTerakhir        = false; // Jarak terakhir berada di zona dekat/antara (bukan sekadar masih terhubung jauh)
static bool          klPernahTerlihat       = false; // HP pernah berada di dekat motor sejak keadaan kunci/kontak terakhir berubah
static bool          klBaruDekat            = false; // State baru dibuka/dihidupkan oleh Keyless sendiri saat pemilik dekat
static bool          klSempatPutus          = false;
static bool          klEngineLeftSent       = false; // Kejadian engine_left sudah dikirim pada kepergian ini (cegah spam saat melaju)
static uint8_t       klJauhTik              = 0;
static uint8_t       klDekatTik             = 0;
static uint8_t       klPeringatan           = 0;
static unsigned long klJauhSejakMs          = 0;
static unsigned long klDekatSejakMs         = 0;
static unsigned long klGetarMs              = 0;     // Getaran terakhir pada sensor (0 = belum pernah)
static UjiMesin      klUji                  = UJI_TIDAK;
static unsigned long klUjiMulaiMs           = 0;
static unsigned long klUjiTurunMs           = 0;
#if defined(ESP32)
static float         klUjiVoltAwal          = 0.0f;
#endif
static bool          klUjiAwalHidup         = false;
static unsigned long klPenuhCooldownUntilMs = 0;

static inline unsigned long klBukanNol(unsigned long ms) { return ms == 0 ? 1UL : ms; }

static void klKejadian(const char* nama) {
  lastAutoEvent = nama;
  autoEventSeq++;
  setStateSource("auto");
}

// ---------- Sinyal HP ----------
static JarakHp klBacaJarak() {
  bool dekat = false, antara = false;
  klSambungan = false;
#if defined(ESP32)
  if (bleClientConnected && bleClientAuthed) {
    const int hyst     = keylessStart ? 6 : 10;
    const int bukaDbm  = constrain((int)cfg.rssiThreshold - 2, -88, -48); // Default -72 -> -74 dBm (~3 m)
    const int kunciDbm = constrain(bukaDbm - hyst, -96, -54);             // Default mode penuh: -80 dBm
    klSambungan = true;
    if (bleRssiSamples == 0) antara = true;
    else if (bleRssiAvg >= (float)bukaDbm) dekat = true;
    else if (bleRssiAvg > (float)kunciDbm) antara = true;
  }
#endif
  if (WiFi.status() == WL_CONNECTED && (hasAuthenticatedWsClient() || wifiSessionVerified)) {
    klSambungan = true;
    const int raw = WiFi.RSSI();
    if (raw >= 0 || raw < -100) {
      antara = true;
    } else {
      if (!autoRssiInit) {
        autoRssiFiltered = (float)raw;
        autoRssiInit = true;
      } else if (keylessStart && (float)raw > autoRssiFiltered) {
        // Mode penuh mendekat: langsung ikuti sinyal yang menguat tanpa terseret nilai jauh
        autoRssiFiltered = (float)raw;
      } else { // Rata-rata responsif: perubahan hingga +/- 18 dBm langsung diikuti 55% per cek (250 ms)
        const float beda = constrain((float)raw - autoRssiFiltered, -18.0f, 18.0f);
        autoRssiFiltered += beda * 0.55f;
      }
      const int wifiHyst = keylessStart ? 6 : (int)AUTO_START_HYSTERESIS_DBM;
      if (autoRssiFiltered >= (float)cfg.rssiThreshold) {
        if (hasAuthenticatedWsClient()) dekat = true; else antara = true;
      } else if (autoRssiFiltered >= (float)((int)cfg.rssiThreshold - wifiHyst)) {
        antara = true;
      }
    }
  } else {
    autoRssiInit = false;
  }
  return dekat ? JARAK_DEKAT : antara ? JARAK_ANTARA : JARAK_JAUH;
}

// ---------- Kunci dan buka ----------
// Mengunci tanpa perintah pemilik. Motor yang tadinya dikunci manual lalu dibuka oleh jarak tetap berstatus manual.
void kunciOtomatis(bool withBeep) {
  const bool sudah = cfg.modeAman && !kontakOn;
  const AsalKunci asal = (sudah || terbukaOlehJarak) ? asalKunci : KUNCI_OTOMATIS;
  const bool tunggu = sudah ? tungguPergiLama : terbukaOlehJarak;
  if (!sudah) autoStartTampered = false;
  applyModeAman(withBeep);
  asalKunci = asal;
  tungguPergiLama = tunggu;
}

static void klKunciKarenaPergi(unsigned long now) {
  kunciOtomatis(true);
  hpPergi = true;
  hpPergiMs = klBukanNol(klJauhSejakMs != 0 ? klJauhSejakMs : now);
  klSempatPutus = false;
}

static void klBukaKarenaDekat() {
  const AsalKunci asal = asalKunci;
  const bool nyalakan = keylessStart && !autoStartTampered;
#if defined(ESP32)
  if (sleepModeActive) { // Mode Hemat: Bluetooth cukup, radio Wi-Fi tetap mati
    sleepModeActive = false;
    if (WiFi.getMode() == WIFI_OFF) wifiRadioParkedOff = true;
  }
#endif
  if (cfg.modeAman || alarmTriggered) {
    actionModeNormal();
  }
  klBaruDekat = true;
  asalKunci = asal;
  terbukaOlehJarak = true;
  if (nyalakan) { // Buka & Hidupkan Mesin: langsung menyalakan mesin di semua kondisi (kecuali pasca tamper kunci T); jeda pompa tetap sesuai cfg.fuelPumpDelayMs
    klKejadian("auto_on");
    actionLangsungHidup();
  }
}

// ---------- Bypass standar samping dan uji mesin mati ----------
static inline void klLepasBypass() { setRelay(PIN_RELAY_STANDAR, false); }

static inline bool klSedangMenyala() { return starterOn || starterPreDelayActive || dsPhase != DS_IDLE; }

static void klBypassLoop(unsigned long now) {
  static unsigned long sejakMs = 0;
  if (!bypassStandarOn || !kontakOn || physicalKeyOwnsKontak || warmupActive || bengkelModeActive || klUji != UJI_TIDAK ||
      klSedangMenyala() || !motorMungkinDikendarai()) {
    sejakMs = 0;
  } else if (sejakMs == 0) {
    sejakMs = klBukanNol(now);
  } else if (elapsedSince(now, sejakMs) >= BYPASS_STANDAR_MAKS_MS) {
    sejakMs = 0;
    klLepasBypass();
  }
}

static void klUjiSelesai(bool mesinMati, unsigned long now) {
  const UjiMesin jenis = klUji;
  klUji = UJI_TIDAK;
  klUjiTurunMs = 0;
  klUjiAwalHidup = false;
  if (jenis == UJI_PASANG) {
    standarTeruji = mesinMati;
    standarUji = mesinMati ? STANDAR_LULUS : STANDAR_GAGAL;
    persistKeylessStart();
    klKejadian(mesinMati ? "stand_ok" : "stand_fail");
    if (mesinMati) {
      actionKontakOff(true);
      forceBeepCount(2);
    } else {
      forceLongBeepCount(1);
    }
    broadcastWsStatus();
  } else if (jenis == UJI_WARMUP) {
    if (mesinMati) {
      actionKontakOff(true);
      forceBeepCount(2);
    } else {
      // Standar samping naik (motor sedang dipakai) — jangan matikan mesin di jalan
      broadcastWsStatus();
    }
  } else if (mesinMati) {
    klPenuhCooldownUntilMs = 0;
    klEngineLeftSent = false;
    klKejadian("auto_off");
    klKunciKarenaPergi(now);
  } else { // Mesin masih hidup (standar samping naik / sedang melaju): kontak dibiarkan ON, tidak spam engine_left berulang
    if (keylessStart) {
      klPenuhCooldownUntilMs = klBukanNol(now + KEYLESS_PENUH_COOLDOWN_MS);
    }
    if (!klEngineLeftSent) {
      klEngineLeftSent = true;
      klKejadian("engine_left");
      broadcastWsStatus();
    }
  }
}

static void klUjiMulai(UjiMesin jenis, unsigned long now) {
  klUji = jenis;
  klUjiMulaiMs = now;
  klUjiTurunMs = 0;
#if defined(ESP32)
  klUjiVoltAwal = readBatteryVoltageV();
  klUjiAwalHidup = (klUjiVoltAwal >= 13.20f) ||
                   (kontakPreCrankBaseV > 9.0f && klUjiVoltAwal >= kontakPreCrankBaseV + 0.35f);
  klLepasBypass();
  if (jenis == UJI_PASANG) {
    if (klUjiVoltAwal < BATTERY_ENGINE_RUNNING_V) klUjiSelesai(false, now);
    return;
  }
  if (klUjiVoltAwal <= 5.0f) {
    klUjiSelesai(false, now);
  } else if (!klUjiAwalHidup) {
    const bool tidakSedangMengisi = !engineRunningDetectedByVolt ||
                                    (enginePeakRunningV >= BATTERY_ENGINE_RUNNING_V &&
                                     klUjiVoltAwal <= enginePeakRunningV - 0.50f);
    if (klUjiVoltAwal < UJI_MATI_V && tidakSedangMengisi) {
      // Mesin sudah mati (mis. bypass lepas sejak menit ke-3 atau mesin sempat padam): konfirmasi singkat lalu matikan kontak & kunci
      klUjiTurunMs = klBukanNol(now);
    } else {
      klUjiSelesai(false, now);
    }
  }
#else
  klLepasBypass(); // Tanpa sensor tegangan modul tidak tahu mesin mati atau tidak; standar samping turun langsung mematikan mesin
  if (jenis == UJI_PASANG) {
    klUji = UJI_TIDAK;
    standarUji = STANDAR_TUNGGU_JAWABAN;
  } else {
    klUjiSelesai(false, now);
  }
#endif
}

static void klUjiLoop(unsigned long now) {
  if (klUji == UJI_TIDAK) return;
  if (!kontakOn || physicalKeyOwnsKontak || klSedangMenyala() || theftLockPending) { // Pemilik mengambil alih
    if (klUji == UJI_PASANG) standarUji = standarTeruji ? STANDAR_LULUS : STANDAR_BELUM;
    klUji = UJI_TIDAK;
    klUjiTurunMs = 0;
    klUjiAwalHidup = false;
    return;
  }
#if defined(ESP32)
  static unsigned long cekMs = 0;
  if (elapsedSince(now, cekMs) < 200UL) return;
  cekMs = now;
  const float v = readBatteryVoltageV();
  const bool rendah = (klUji == UJI_PASANG || klUjiAwalHidup)
    ? (v > 5.0f && v < UJI_MATI_V && v <= klUjiVoltAwal - UJI_BEDA_V)
    : (v > 5.0f && v < UJI_MATI_V && v <= klUjiVoltAwal + 0.25f);
  if (klUjiTurunMs == 0) {
    if (rendah) klUjiTurunMs = klBukanNol(now);
    else if (elapsedSince(now, klUjiMulaiMs) >= UJI_TURUN_MAKS_MS) klUjiSelesai(false, now);
    return;
  }
  const unsigned long lama = elapsedSince(now, klUjiTurunMs);
  if (klUji == UJI_PASANG) {
    const bool bergetar = lama > UJI_REDA_MS && klGetarMs != 0 && elapsedSince(now, klGetarMs) < lama - UJI_REDA_MS;
    if (!rendah || bergetar) klUjiSelesai(false, now);
    else if (lama >= UJI_TAHAN_PASANG_MS) klUjiSelesai(true, now);
  } else {
    // Saat menjauh / warmup habis: jangan batalkan karena getaran (switch standar sudah dilepas); cukup pastikan tegangan tetap rendah
    if (!rendah) klUjiSelesai(false, now);
    else if (lama >= UJI_TAHAN_PERGI_MS) klUjiSelesai(true, now);
  }
#else
  (void)now;
#endif
}

// Uji pemasangan: mesin hidup, standar samping turun. Lulus bila mesin mati begitu bypass dilepas.
bool actionUjiStandar() {
  if (!kontakOn || cfg.modeAman || physicalKeyOwnsKontak || warmupActive || alarmTriggered || theftLockPending || klSedangMenyala() ||
      klUji != UJI_TIDAK || !motorMungkinDikendarai()) return false;
#if defined(ESP32)
  if (readBatteryVoltageV() < BATTERY_ENGINE_RUNNING_V) return false;
#endif
  cancelAutoOffWarning();
  standarUji = STANDAR_BERJALAN;
  klUjiMulai(UJI_PASANG, millis());
  broadcastWsStatus();
  return true;
}

// Jawaban pemilik setelah uji, hanya untuk modul tanpa sensor tegangan
bool actionJawabUjiStandar(bool mesinMati) {
  if (standarUji != STANDAR_TUNGGU_JAWABAN) return false;
  klUji = UJI_PASANG;
  klUjiSelesai(mesinMati, millis());
  return true;
}

// Selama peringatan dan tegangan terbukti turun saat pemilik menjauh, sirine anti-begal menunggu hasilnya (1,2 dtk)
// Tanpa penurunan tegangan (standar naik / motor dibawa lari), sirine anti-begal tidak pernah tertahan.
bool keylessSedangMemutus() { return autoOffWarnActive || (klUji == UJI_PERGI && klUjiTurunMs != 0); }

// ---------- Peringatan 5 detik (khusus mode "Buka Kunci Saja" & warmup) ----------
static bool klBolehMematikan() {
  if (keylessStart) {
    // Mode "Buka & Hidupkan Mesin": jauh langsung matikan (saat standar turun) di semua kondisi kecuali
    // kunci fisik, bengkel, pinjam, pemanasan aktif, atau starter aktif.
    return cfg.autoStartOn && kontakOn && !cfg.modeAman && !alarmTriggered && !theftLockPending &&
           !physicalKeyOwnsKontak && !bengkelModeActive && !loanActive() && !warmupActive &&
           klUji == UJI_TIDAK && !klSedangMenyala();
  }
  return cfg.autoStartOn && kontakOn && !cfg.modeAman && !alarmTriggered && !theftLockPending && !physicalKeyOwnsKontak &&
         !rfTripExempt() && !bengkelModeActive && !loanActive() && !warmupActive && !guestTrip && !emergencyPinTripActive &&
         klUji == UJI_TIDAK && !klSedangMenyala();
}

static inline bool klBuzzerBebas() {
#if defined(ESP32)
  if (bleAntiBegalWarnActive) return false;
#endif
  return beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() && !hotspotCountdownWarnActive && !keyAntiBegalWarnActive && !warmupWarnActive;
}

void cancelWarmupWarn() {
  if (!warmupWarnActive) return;
  warmupWarnActive      = false;
  warmupWarnPulse       = false;
  warmupWarnStartedMs   = 0;
  warmupWarnLastBlinkMs = 0;
  if (klBuzzerBebas() && !autoOffWarnActive) setRelay(PIN_RELAY_BEEP, false);
}

static void klWarmupWarnLoop(unsigned long now) {
  if (!warmupWarnActive) return;
  if (!kontakOn || physicalKeyOwnsKontak || theftLockPending || bengkelModeActive) {
    cancelWarmupWarn();
    return;
  }
  if (elapsedSince(now, warmupWarnStartedMs) < AUTO_OFF_WARN_MS) {
    if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() && !hotspotCountdownWarnActive &&
        !keyAntiBegalWarnActive && !autoOffWarnActive &&
        elapsedSince(now, warmupWarnLastBlinkMs) >= AUTO_OFF_WARN_BLINK_MS) {
      warmupWarnLastBlinkMs = now;
      warmupWarnPulse = !warmupWarnPulse;
      setRelay(PIN_RELAY_BEEP, warmupWarnPulse);
    }
    return;
  }
  cancelWarmupWarn();
  if (!motorMungkinDikendarai()) { // Mesin berhenti sendiri selama buzzer
    actionKontakOff(true);
    forceBeepCount(2);
    return;
  }
  klLepasBypass(); // Standar samping bekerja sendiri seperti pabrik; kontak tetap ON karena motor mungkin sedang melaju
  broadcastWsStatus();
}

// Waktu pemanasan habis. Kontak hanya diputus bila mesin terbukti mati, sama seperti saat pemilik menjauh:
// lulus uji pemasangan atau mode penuh -> bypass langsung dilepas (ESP32-C3 lalu memeriksa tegangan), selain itu -> buzzer 5 dtk dulu.
void warmupHabis(unsigned long now) {
  if (!kontakOn || physicalKeyOwnsKontak) {
    broadcastWsStatus();
  } else if (!motorMungkinDikendarai()) {
    actionKontakOff(true);
    forceBeepCount(2);
  } else if ((standarTeruji || keylessStart) && bypassStandarOn) {
    klUjiMulai(UJI_WARMUP, now);
    broadcastWsStatus();
  } else {
    if (klBuzzerBebas() && !autoOffWarnActive) setRelay(PIN_RELAY_BEEP, true);
    warmupWarnActive      = true;
    warmupWarnStartedMs   = klBukanNol(now);
    warmupWarnLastBlinkMs = now;
    warmupWarnPulse       = true;
    broadcastWsStatus();
  }
}

void cancelAutoOffWarning() {
  if (!autoOffWarnActive) return;
  autoOffWarnActive      = false;
  autoOffWarnPulse       = false;
  autoOffWarnStartedMs   = 0;
  autoOffWarnLastBlinkMs = 0;
  if (klBuzzerBebas()) setRelay(PIN_RELAY_BEEP, false);
}

static void klMulaiPeringatan(unsigned long now) {
  klPeringatan++;
  autoOffWarnActive      = true;
  autoOffWarnStartedMs   = klBukanNol(now);
  autoOffWarnLastBlinkMs = now;
  autoOffWarnPulse       = true;
  if (klBuzzerBebas()) setRelay(PIN_RELAY_BEEP, true);
  klKejadian("leave_warn"); // Dikirim selagi HP masih tersambung
  broadcastWsStatus();
}

static void klPeringatanLoop(unsigned long now) {
  if (!autoOffWarnActive) return;
  if (!klBolehMematikan() || keylessStart) {
    cancelAutoOffWarning();
    return;
  }
  if (elapsedSince(now, autoOffWarnStartedMs) < AUTO_OFF_WARN_MS) {
    if (klBuzzerBebas() && elapsedSince(now, autoOffWarnLastBlinkMs) >= AUTO_OFF_WARN_BLINK_MS) {
      autoOffWarnLastBlinkMs = now;
      autoOffWarnPulse = !autoOffWarnPulse;
      setRelay(PIN_RELAY_BEEP, autoOffWarnPulse);
    }
    return;
  }
  cancelAutoOffWarning();
  klPeringatan = KEYLESS_PERINGATAN_MAKS;
  const bool bergetar = klGetarMs != 0 && elapsedSince(now, klGetarMs) < AUTO_OFF_WARN_MS;
  if (!motorMungkinDikendarai() && !bergetar) {
    klKejadian("auto_off");
    klKunciKarenaPergi(now);
  } else if (standarTeruji && bypassStandarOn) {
    klUjiMulai(UJI_PERGI, now);
  } else { // Belum lulus uji pemasangan, atau bypass sudah lepas sejak tadi: standar samping bekerja sendiri
    klKejadian("engine_left");
    broadcastWsStatus();
  }
}

// ---------- Keputusan utama ----------
void updateKeyless(unsigned long now) {
  if (ENABLE_VIBRATION_SENSOR_D0 && digitalRead(PIN_VIBRATION_SENSOR) == (VIBRATION_SENSOR_ACTIVE_LOW ? LOW : HIGH)) klGetarMs = klBukanNol(now);
  klBypassLoop(now);
  klUjiLoop(now);
  klWarmupWarnLoop(now);
  if (kontakOn) keylessLupakan(); // Sudah dipakai: riwayat kunci sebelumnya selesai

  static uint8_t keadaanLama = 0xFF;
  const uint8_t keadaan = (uint8_t)((kontakOn ? 1 : 0) | (cfg.modeAman ? 2 : 0));
  if (keadaan != keadaanLama) {
    keadaanLama = keadaan;
    klPernahTerlihat = klBaruDekat || klDekatTerakhir;
    klBaruDekat = false;
    klEngineLeftSent = false;
    klPeringatan = 0;
    klJauhTik = 0;
    klPenuhCooldownUntilMs = 0;
  }
  if (!cfg.autoStartOn || bengkelModeActive || inSetupApMode) {
    cancelAutoOffWarning();
    klJauhTik = klDekatTik = 0;
    klJauhSejakMs = 0;
    klPenuhCooldownUntilMs = 0;
    klEngineLeftSent = false;
    hpPergi = false;
    return;
  }
  klPeringatanLoop(now);

  if (elapsedSince(now, lastAutoCheckMs) < KEYLESS_CEK_MS) return;
  lastAutoCheckMs = now;
  const JarakHp jarak = klBacaJarak();
  klDekatTerakhir = (jarak != JARAK_JAUH);
  if (jarak == JARAK_JAUH) {
    if (klJauhSejakMs == 0) klJauhSejakMs = klBukanNol(now);
    if (klJauhTik < 255) klJauhTik++;
    klDekatTik = 0;
  } else {
    klJauhSejakMs = 0;
    klJauhTik = 0;
    klPernahTerlihat = true;
    klPenuhCooldownUntilMs = 0;
    klEngineLeftSent = false;
    cancelAutoOffWarning();
    if (jarak == JARAK_ANTARA) {
      klDekatTik = 0;
    } else {
      if (klDekatTik == 0) klDekatSejakMs = now;
      if (klDekatTik < 255) klDekatTik++;
    }
  }
  const uint8_t dekTikButuh      = keylessStart ? KEYLESS_PENUH_DEKAT_TIK : KEYLESS_BUKA_DEKAT_TIK;
  const uint8_t jauhTikButuh     = keylessStart ? KEYLESS_PENUH_JAUH_TIK  : KEYLESS_BUKA_JAUH_TIK;
  const unsigned long pergiMinMs = keylessStart ? KEYLESS_PENUH_PERGI_MIN_MS : KEYLESS_BUKA_PERGI_MIN_MS;
  const bool menjauh = klJauhTik >= jauhTikButuh;

  if (kontakOn) {
    if (keylessStart) {
      if (jarak == JARAK_DEKAT && klUji == UJI_PERGI) {
        klUji = UJI_TIDAK;
        klUjiTurunMs = 0;
        klUjiAwalHidup = false;
      }
      const bool cooldownSelesai = (klPenuhCooldownUntilMs == 0) || ((long)(now - klPenuhCooldownUntilMs) >= 0);
      if (menjauh && klPernahTerlihat && cooldownSelesai && klBolehMematikan()) {
        cancelAutoOffWarning();
        if (!motorMungkinDikendarai()) {
          klKejadian("auto_off");
          klKunciKarenaPergi(now);
        } else {
          // Bila engine_left sudah pernah dikirim (standar naik / sedang melaju), hanya masuk ulang bila
          // bypass masih aktif atau tegangan sudah turun (pengendara sudah berhenti & menurunkan standar).
          bool perluCekUlang = !klEngineLeftSent || bypassStandarOn;
#if defined(ESP32)
          if (!perluCekUlang) {
            const float v = readBatteryVoltageV();
            perluCekUlang = (v > 5.0f && v < UJI_MATI_V);
          }
#endif
          if (perluCekUlang) {
            // Langsung lepas bypass standar samping tanpa tunggu buzzer 5 dtk dan tanpa wajib Uji Standar Samping
            klUjiMulai(UJI_PERGI, now);
          }
        }
      }
      return;
    }
    if (klDekatTik >= KEYLESS_TENANG_TIK) klPeringatan = 0;
    if (menjauh && klPernahTerlihat && !autoOffWarnActive && klPeringatan < KEYLESS_PERINGATAN_MAKS && klBolehMematikan()) klMulaiPeringatan(now);
    return;
  }

  klEngineLeftSent = false;
  if (!cfg.modeAman) {
    if (menjauh && klPernahTerlihat && !alarmTriggered && !klSedangMenyala()) {
      klKunciKarenaPergi(now);
      return;
    }
    if (keylessStart && hpPergi && klDekatTik >= dekTikButuh && elapsedSince(now, hpPergiMs) >= pergiMinMs &&
        !alarmTriggered && !robberyLock && !theftLockPending && !klSedangMenyala() && !physicalKeyStable && !readPhysicalKontakOn()) {
      klBukaKarenaDekat();
    }
    return;
  }

  // Terkunci: tunggu pemilik pergi singkat (mode penuh: 1,5 dtk), lalu langsung buka & nyalakan saat kembali <= ~3 m
  if (menjauh && !hpPergi) {
    hpPergi = true;
    hpPergiMs = klJauhSejakMs;
    klSempatPutus = false;
  }
  if (hpPergi && menjauh && !klSambungan) klSempatPutus = true;
  if (!hpPergi || klDekatTik < dekTikButuh) return;
  if (!keylessStart) {
    const unsigned long lamaPergi = elapsedSince(klDekatSejakMs, hpPergiMs);
    if (tungguPergiLama && !(lamaPergi >= KEYLESS_PERGI_LAMA_MS || (klSempatPutus && lamaPergi >= pergiMinMs))) {
      hpPergi = false; // Belum pergi cukup lama: hitung ulang dari kepergian berikutnya
      return;
    }
  }
  if (elapsedSince(now, hpPergiMs) < pergiMinMs) return;
  if (alarmTriggered || robberyLock || theftLockPending || klSedangMenyala() || physicalKeyStable || readPhysicalKontakOn()) return;
  klBukaKarenaDekat();
}
