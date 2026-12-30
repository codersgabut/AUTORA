#pragma once

// ============================================================================
// KEYLESS MOTOR (berkas bersama: harus identik di ESP32-C3 dan ESP8266)
// ============================================================================
// Satu tempat untuk semua keputusan jarak. Bluetooth dan Wi-Fi hanya memasok sinyal; keputusannya di sini.
//
// Mendekat : membuka kunci. Mesin hanya ikut menyala bila tingkat "Buka & Nyalakan" dipilih DAN motor terkunci otomatis.
//            Motor yang dikunci manual oleh pemilik tidak pernah menyala sendiri.
// Menjauh  : mesin mati -> kunci otomatis. Kontak ON tanpa mesin hidup -> buzzer 5 dtk, kontak mati, kunci.
//            Mesin hidup -> buzzer 5 dtk, lalu HANYA bypass standar samping yang dilepas. Kontak tidak pernah diputus
//            selama mesin mungkin hidup, jadi motor yang sedang melaju (standar naik) tidak terpengaruh.
static const unsigned long KEYLESS_CEK_MS          = 1000UL;
static const uint8_t       KEYLESS_JAUH_TIK        = 5;         // Semua sambungan lemah/putus 5 dtk = pemilik menjauh
static const uint8_t       KEYLESS_DEKAT_TIK       = 3;         // Sinyal kuat stabil 3 dtk = pemilik kembali
static const uint8_t       KEYLESS_TENANG_TIK      = 60;        // Dekat selama ini: peringatan menjauh boleh berbunyi lagi
static const uint8_t       KEYLESS_PERINGATAN_MAKS = 3;         // Sinyal yang naik turun di jalan tidak membuat buzzer berulang terus
static const unsigned long KEYLESS_PERGI_MIN_MS    = 30000UL;   // Sekadar melangkah sebentar tidak dihitung pergi
static const unsigned long KEYLESS_PERGI_LAMA_MS   = 300000UL;  // Tadi terbuka tetapi tidak dipakai: harus pergi selama ini, atau benar-benar terputus
static const unsigned long BYPASS_STANDAR_MAKS_MS  = 180000UL;  // Setelah mesin menyala 3 menit, standar samping kembali seperti pabrik
static const unsigned long UJI_TURUN_MAKS_MS       = 3000UL;    // Tegangan harus turun secepat ini setelah bypass dilepas
static const unsigned long UJI_TAHAN_MS            = 10000UL;   // ...dan tetap rendah selama ini
static const unsigned long UJI_REDA_MS             = 4000UL;    // Getaran sisa saat mesin berhenti tidak dihitung
static const float         UJI_BEDA_V              = 0.50f;
static const float         UJI_MATI_V              = 13.20f;

enum JarakHp : uint8_t { JARAK_JAUH, JARAK_ANTARA, JARAK_DEKAT };
enum UjiMesin : uint8_t { UJI_TIDAK, UJI_PERGI, UJI_PASANG, UJI_WARMUP };

static bool          klSambungan      = false; // Ada sambungan HP pemilik saat ini
static bool          klPernahTerlihat = false; // HP pernah berada di sekitar motor sejak keadaan kunci/kontak terakhir berubah
static bool          klBaruDekat      = false; // State baru dibuka/dihidupkan oleh Keyless sendiri saat pemilik dekat
static bool          klSempatPutus    = false;
static uint8_t       klJauhTik        = 0;
static uint8_t       klDekatTik       = 0;
static uint8_t       klPeringatan     = 0;
static unsigned long klJauhSejakMs    = 0;
static unsigned long klDekatSejakMs   = 0;
static unsigned long klGetarMs        = 0;     // Getaran terakhir pada sensor (0 = belum pernah)
static UjiMesin      klUji            = UJI_TIDAK;
static unsigned long klUjiMulaiMs     = 0;
static unsigned long klUjiTurunMs     = 0;
static float         klUjiVoltAwal    = 0.0f;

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
    const int bukaDbm  = constrain((int)cfg.rssiThreshold - 3, -84, -48);
    const int kunciDbm = constrain(bukaDbm - 14, -96, -62);
    klSambungan = true;
    if (bleRssiSamples < 2) antara = true;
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
      } else { // Rata-rata berjalan, lonjakan sesaat dibatasi +/- 8 dBm
        const float beda = constrain((float)raw - autoRssiFiltered, -8.0f, 8.0f);
        autoRssiFiltered += beda * 0.40f;
      }
      if (autoRssiFiltered >= (float)cfg.rssiThreshold) {
        if (hasAuthenticatedWsClient()) dekat = true; else antara = true;
      } else if (autoRssiFiltered >= (float)((int)cfg.rssiThreshold - (int)AUTO_START_HYSTERESIS_DBM)) {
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
  const bool nyalakan = asal == KUNCI_OTOMATIS && keylessStart && !autoStartTampered;
#if defined(ESP32)
  if (sleepModeActive) { // Mode Hemat: Bluetooth cukup, radio Wi-Fi tetap mati
    sleepModeActive = false;
    if (WiFi.getMode() == WIFI_OFF) wifiRadioParkedOff = true;
  }
#endif
  actionModeNormal();
  klBaruDekat = true;
  asalKunci = asal;
  terbukaOlehJarak = true;
  if (nyalakan) { // Sekali untuk setiap kedatangan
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
    klKejadian("auto_off");
    klKunciKarenaPergi(now);
  } else { // Tidak yakin mesin sudah mati: kontak dibiarkan ON, pemilik diberi tahu
    klKejadian("engine_left");
    broadcastWsStatus();
  }
}

static void klUjiMulai(UjiMesin jenis, unsigned long now) {
  klUji = jenis;
  klUjiMulaiMs = now;
  klUjiTurunMs = 0;
#if defined(ESP32)
  klUjiVoltAwal = readBatteryVoltageV();
  klLepasBypass();
  if (klUjiVoltAwal < BATTERY_ENGINE_RUNNING_V) klUjiSelesai(false, now);
#else
  klLepasBypass(); // Tanpa sensor tegangan modul tidak tahu mesin mati atau tidak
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
    return;
  }
#if defined(ESP32)
  static unsigned long cekMs = 0;
  if (elapsedSince(now, cekMs) < 250UL) return;
  cekMs = now;
  const float v = readBatteryVoltageV();
  const bool rendah = v > 5.0f && v < UJI_MATI_V && v <= klUjiVoltAwal - UJI_BEDA_V;
  if (klUjiTurunMs == 0) {
    if (rendah) klUjiTurunMs = klBukanNol(now);
    else if (elapsedSince(now, klUjiMulaiMs) >= UJI_TURUN_MAKS_MS) klUjiSelesai(false, now);
    return;
  }
  const unsigned long lama = elapsedSince(now, klUjiTurunMs);
  const bool bergetar = lama > UJI_REDA_MS && klGetarMs != 0 && elapsedSince(now, klGetarMs) < lama - UJI_REDA_MS;
  if (!rendah || bergetar) klUjiSelesai(false, now); // Mengisi lagi atau masih bergetar: mesin hidup
  else if (lama >= UJI_TAHAN_MS) klUjiSelesai(true, now);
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

// Selama peringatan dan uji mesin mati berjalan, sirine anti-begal menunggu hasilnya (paling lama belasan detik)
bool keylessSedangMemutus() { return autoOffWarnActive || (klUji == UJI_PERGI && klUjiTurunMs != 0); }

// ---------- Peringatan 5 detik ----------
static bool klBolehMematikan() {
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
// lulus uji pemasangan -> bypass dilepas (ESP32-C3 lalu memeriksa tegangan), selain itu -> buzzer 5 dtk dulu.
void warmupHabis(unsigned long now) {
  if (!kontakOn || physicalKeyOwnsKontak) {
    broadcastWsStatus();
  } else if (!motorMungkinDikendarai()) {
    actionKontakOff(true);
    forceBeepCount(2);
  } else if (standarTeruji && bypassStandarOn) {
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
  if (!klBolehMematikan()) {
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
    klPernahTerlihat = klBaruDekat;
    klBaruDekat = false;
    klPeringatan = 0;
    klJauhTik = 0;
  }
  if (!cfg.autoStartOn || bengkelModeActive || inSetupApMode) {
    cancelAutoOffWarning();
    klJauhTik = klDekatTik = 0;
    klJauhSejakMs = 0;
    hpPergi = false;
    return;
  }
  klPeringatanLoop(now);

  if (elapsedSince(now, lastAutoCheckMs) < KEYLESS_CEK_MS) return;
  lastAutoCheckMs = now;
  const JarakHp jarak = klBacaJarak();
  if (jarak == JARAK_JAUH) {
    if (klJauhSejakMs == 0) klJauhSejakMs = klBukanNol(now);
    if (klJauhTik < 255) klJauhTik++;
    klDekatTik = 0;
  } else {
    klJauhSejakMs = 0;
    klJauhTik = 0;
    klPernahTerlihat = true;
    cancelAutoOffWarning();
    if (jarak == JARAK_ANTARA) {
      klDekatTik = 0;
    } else {
      if (klDekatTik == 0) klDekatSejakMs = now;
      if (klDekatTik < 255) klDekatTik++;
    }
  }
  const bool menjauh = klJauhTik >= KEYLESS_JAUH_TIK;

  if (kontakOn) {
    if (klDekatTik >= KEYLESS_TENANG_TIK) klPeringatan = 0;
    if (menjauh && klPernahTerlihat && !autoOffWarnActive && klPeringatan < KEYLESS_PERINGATAN_MAKS && klBolehMematikan()) klMulaiPeringatan(now);
    return;
  }
  if (!cfg.modeAman) {
    if (menjauh && klPernahTerlihat && !alarmTriggered && !klSedangMenyala()) klKunciKarenaPergi(now);
    return;
  }

  // Terkunci: tunggu pemilik benar-benar pergi, baru boleh terbuka saat kembali
  if (menjauh && !hpPergi) {
    hpPergi = true;
    hpPergiMs = klJauhSejakMs;
    klSempatPutus = false;
  }
  if (hpPergi && menjauh && !klSambungan) klSempatPutus = true;
  if (!hpPergi || klDekatTik < KEYLESS_DEKAT_TIK) return;
  const unsigned long lamaPergi = elapsedSince(klDekatSejakMs, hpPergiMs);
  if (tungguPergiLama && !(lamaPergi >= KEYLESS_PERGI_LAMA_MS || (klSempatPutus && lamaPergi >= KEYLESS_PERGI_MIN_MS))) {
    hpPergi = false; // Belum pergi cukup lama: hitung ulang dari kepergian berikutnya
    return;
  }
  if (elapsedSince(now, hpPergiMs) < KEYLESS_PERGI_MIN_MS) return;
  if (alarmTriggered || robberyLock || theftLockPending || klSedangMenyala() || physicalKeyStable || readPhysicalKontakOn()) return;
  klBukaKarenaDekat();
}
