#pragma once

// ============================================================================
// KEYLESS MOBIL: kunci saat pemilik menjauh, buka saat pemilik kembali
// ============================================================================
// Bluetooth dan Wi-Fi hanya memasok sinyal; keputusannya di sini. Jarak tidak pernah menyentuh mesin, dan pintu tidak pernah
// dikunci oleh jarak selagi kontak hidup. Kunci otomatis maupun manual boleh terbuka otomatis setelah pemilik pergi minimal
// KEYLESS_PERGI_MIN_MS (anti ping-pong) lalu kembali mendekat.
#include "config.h"
#include "state_globals.h"
#include "car_actions.h"

static const unsigned long KEYLESS_CEK_MS        = 250UL;     // Cek 4x/detik agar respons mendekat/menjauh instan
static const uint8_t       KEYLESS_JAUH_TIK      = 8;         // Semua sambungan lemah/putus 2,0 dtk = pemilik menjauh
static const uint8_t       KEYLESS_DEKAT_TIK     = 2;         // Sinyal kuat stabil 0,5 dtk = pemilik kembali
static const unsigned long KEYLESS_PERGI_MIN_MS  = 10000UL;   // Jeda pergi minimal 10 dtk (cepat namun aman anti ping-pong)
static const unsigned long KEYLESS_PERGI_LAMA_MS = 120000UL;  // Tadi terbuka tetapi pintu tidak dibuka: 2 mnt atau benar-benar terputus

// 0 = jauh, 1 = di antaranya, 2 = dekat
static uint8_t klBacaJarak(bool& tersambung) {
  static float wifiAvg = 0.0f;
  static bool  wifiAwal = true;
  uint8_t hasil = 0;
  tersambung = false;
  if (bleClientConnected && bleClientAuthed) {
    const int buka  = (cfg.rssiBuka < -30 && cfg.rssiBuka > -92) ? constrain((int)cfg.rssiBuka - 2, -88, -48) : (int)BLE_PROXIMITY_UNLOCK_RSSI;
    const int kunci = (cfg.rssiKunci < cfg.rssiBuka && cfg.rssiKunci > -100) ? constrain((int)cfg.rssiKunci - 2, -96, -54) : (int)BLE_PROXIMITY_LOCK_RSSI;
    tersambung = true;
    if (bleRssiSamples == 0) hasil = 1;
    else if (bleRssiAvg >= (float)buka) hasil = 2;
    else if (bleRssiAvg > (float)kunci) hasil = 1;
  }
  if (WiFi.status() == WL_CONNECTED && (hasAuthenticatedWsClient() || wifiSessionVerified)) {
    const int raw = WiFi.RSSI();
    uint8_t w = 0;
    tersambung = true;
    if (raw >= 0 || raw <= -120) {
      w = 1;
    } else {
      if (wifiAwal) {
        wifiAvg = (float)raw;
      } else {
        float beda = (float)raw - wifiAvg;
        if (beda > 18.0f) beda = 18.0f;
        if (beda < -18.0f) beda = -18.0f;
        wifiAvg += beda * 0.55f;
      }
      wifiAwal = false;
      if (wifiAvg >= (float)cfg.rssiBuka) w = hasAuthenticatedWsClient() ? 2 : 1;
      else if (wifiAvg > (float)cfg.rssiKunci) w = 1;
    }
    if (w > hasil) hasil = w;
  } else {
    wifiAwal = true;
  }
  return hasil;
}

static void klKejadianMobil(const char* nama) {
  strncpy(lastAutoEvent, nama, sizeof(lastAutoEvent) - 1);
  lastAutoEvent[sizeof(lastAutoEvent) - 1] = '\0';
  autoEventSeq++;
}

void updateKeylessMobil(unsigned long now) {
  static unsigned long cekMs = 0, jauhSejakMs = 0, dekatSejakMs = 0, pergiMs = 0;
  static uint8_t jauhTik = 0, dekatTik = 0;
  static bool terkunciLama = false, pernahTerlihat = false, sempatPutus = false, sudahDiingatkan = false;

  const bool pintuBuka = digitalRead(PIN_SENSOR) == LOW;
  if (pintuBuka || kontakHidup || mesinHidup) terbukaOlehJarak = false; // Sudah dipakai
  if (pintuTerkunci != terkunciLama) {
    terkunciLama = pintuTerkunci;
    pernahTerlihat = sudahDiingatkan = false;
    jauhTik = 0;
  }
  // Mobil yang dihidupkan dari luar tetap terbuka saat pemilik mendekat, tetapi tidak pernah dikunci oleh jarak selagi mesin hidup
  if (!cfg.modeProximity || ((kontakHidup || mesinHidup) && !remoteStartActive) || startState != START_IDLE || bengkelModeActive || inSetupApMode) {
    jauhTik = dekatTik = 0;
    jauhSejakMs = 0;
    if (!cfg.modeProximity) hpPergi = false; // Selama starter berputar catatan kepergian tetap disimpan
    return;
  }
  if (elapsedSince(now, cekMs) < KEYLESS_CEK_MS) return;
  cekMs = now;

  bool tersambung = false;
  const uint8_t jarak = klBacaJarak(tersambung);
  if (jarak == 0) {
    if (jauhSejakMs == 0) jauhSejakMs = (now == 0) ? 1UL : now;
    if (jauhTik < 255) jauhTik++;
    dekatTik = 0;
  } else {
    jauhSejakMs = 0;
    jauhTik = 0;
    pernahTerlihat = true;
    sudahDiingatkan = false;
    if (jarak == 2) {
      if (dekatTik == 0) dekatSejakMs = now;
      if (dekatTik < 255) dekatTik++;
    } else {
      dekatTik = 0;
    }
  }
  const bool menjauh = jauhTik >= KEYLESS_JAUH_TIK;

  if (!pintuTerkunci) {
    if (!menjauh || !pernahTerlihat || kontakHidup || mesinHidup) return;
    if (pintuBuka) { // Kunci ditunda sampai pintu ditutup, pemilik diingatkan sekali
      if (!sudahDiingatkan) {
        sudahDiingatkan = true;
        bip(3, 60, 60, true);
        kedipSein(3);
        setStateSource("door_open");
        broadcastStatusAll();
      }
      return;
    }
    const bool tunggu = terbukaOlehJarak;
    const unsigned long sejak = jauhSejakMs;
    setStateSource("auto");
    klKejadianMobil("auto_lock");
    setModeAman(true);
    aksiKunciPintu(true);
    tungguPergiLama = tunggu;
    hpPergi = true;
    pergiMs = sejak;
    sempatPutus = false;
    return;
  }

  // Kunci pintu otomatis & manual sama-sama boleh dibuka saat pemilik benar-benar pergi lalu mendekat kembali (hanya buka pintu, tidak menyentuh mesin)
  if (menjauh && !hpPergi) {
    hpPergi = true;
    pergiMs = jauhSejakMs;
    sempatPutus = false;
  }
  if (hpPergi && menjauh && !tersambung) sempatPutus = true;
  if (!hpPergi || dekatTik < KEYLESS_DEKAT_TIK || robberyLock) return;
  const unsigned long lamaPergi = elapsedSince(dekatSejakMs, pergiMs);
  if (tungguPergiLama && !(lamaPergi >= KEYLESS_PERGI_LAMA_MS || (sempatPutus && lamaPergi >= KEYLESS_PERGI_MIN_MS))) {
    hpPergi = false; // Belum pergi cukup lama: hitung ulang dari kepergian berikutnya
    return;
  }
  if (lamaPergi < KEYLESS_PERGI_MIN_MS) return;
  setStateSource("auto");
  klKejadianMobil("auto_unlock");
  setModeAman(false);
  aksiBukaPintu();
  terbukaOlehJarak = true;
}
