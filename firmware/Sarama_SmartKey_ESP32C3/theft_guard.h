#pragma once

// ============================================================================
// PENJAGA ANTI-BEGAL & ANTI-MALING
// ============================================================================
// HP pemilik hilang saat mesin hidup -> sirine & sein menyala, lalu mesin DIPUTUS OTOMATIS setelah cutoffBegalSec walau motor
// masih melaju. Sirine lebih dulu memberi waktu menepi bagi pemilik yang HP-nya mati. HP tersambung lagi = batal.
// cutoffBegalSec = 0 (bawaan): mesin tidak diputus di jalan, motor terkunci begitu kontak dimatikan.
static const unsigned long THEFT_SIREN_MS     = 60000UL;
static const unsigned long THEFT_REMIND_MS    = 15000UL;
static const unsigned long THEFT_FINAL_MS     = 10000UL;  // Sirine menyala lagi menjelang mesin diputus
static const unsigned long THEFT_RESTORE_MS   = 20000UL;  // Sisa waktu bila modul di-restart saat hitung mundur
static const unsigned long UNATTENDED_LOCK_MS = 60000UL;

static inline bool clearActiveAlarmIfAny();
static inline bool sesiStarterModul() {
  return smartKeyStarterActive || (kontakOn && !physicalKeyOwnsKontak && !bengkelModeActive);
}

void applyModeAman(bool withBeep);

// Kunci fisik dianggap "mungkin dikendarai" karena mesin bisa dihidupkan dengan kick starter.
static inline bool motorMungkinDikendarai() {
  return kontakOn && (engineStartedInCycle || physicalKeyOwnsKontak || starterOn || crankAttemptedInCycle ||
                       engineRunningDetectedByVolt);
}

// HP pemilik terverifikasi DAN dekat. Dipakai untuk membuka kunci / menyalakan motor lewat tombol starter dan remote RF.
static inline bool ownerPhoneNear() {
  if (bleClientConnected && bleClientAuthed && bleRssiSamples >= 1 && bleRssiAvg >= (float)SMARTKEY_STARTER_MIN_RSSI_DBM) return true;
  if (WiFi.status() != WL_CONNECTED || !hasAuthenticatedWsClient()) return false;
  const int rssi = WiFi.RSSI();
  return rssi < 0 && rssi >= SMARTKEY_STARTER_MIN_RSSI_DBM;
}

// Tombol 1 (LOCK) cukup ditekan singkat, jadi tidak pernah boleh mematikan mesin yang mungkin sedang melaju.
static inline bool rfBolehMatikanMesin() {
  return !motorMungkinDikendarai();
}

// Tombol 4 wajib ditahan 2,4 detik. Remote boleh mematikan mesin kapan saja: motor tidak punya sensor kecepatan, jadi
// pengamannya adalah tahan tombol. Remote biasa ikut boleh hanya bila izin "Tanpa HP"-nya menyala atau HP pemilik ikut, karena
// kodenya bisa direkam & diputar ulang. Tanpa itu pengendara tetap bisa mematikan mesin dengan tombol starter 3x.
static inline bool rfTombol4BolehMatikan() {
  return !motorMungkinDikendarai() || rfPacketRolling || rfBiasaTanpaHp || rfTanpaHpBoleh(false) || ownerPhoneNear();
}

// Motor yang dinyalakan lewat remote hanya bebas dari anti-begal bila HP pemilik memang tidak ikut. Remote biasanya
// tergantung di kunci, jadi ikut dirampas bersama motornya. Remote yang hanya boleh karena HP dekat tidak pernah bebas.
static inline bool rfTripExempt() {
  return rfAuthorizedStart && !rfStartButuhHp && (!ownerSeenThisTrip || (rfAllowNoPhone && !rfSelaluTanpaHp()));
}

static inline bool antiBegalJalan() { return antiBegalKeySec > 0 && !loanActive(); }

static void setTheftPending(bool on) {
  if (theftLockPending == on) return;
  theftLockPending = on;
  theftRemindMs = millis();
  theftCutAtMs = 0;
  persistGuardState();
}

static void scheduleTheftCut(unsigned long now, unsigned long delayMs) {
  theftCutAtMs = now + delayMs;
  if (theftCutAtMs == 0) theftCutAtMs = 1;
}

static void startTheftSiren(unsigned long now) {
  cancelFinderSequence();
  disarmBeepHardwareCutoff();
  beepRemaining    = 0;
  beepIsHigh       = false;
  alarmTriggered   = true;
  alarmTriggeredMs = now;
  alarmLastBlinkMs = now;
  alarmHornPulse   = true;
  setRelay(PIN_RELAY_BEEP, true);
}

// Waktu habis: putus mesin, kunci Mode Aman (tersimpan, jadi cabut aki tidak menolong), sirine lanjut 1 menit.
static void cutEngineForTheft(unsigned long now) {
  setRobberyLock(true);
  applyModeAman(false);
  flushConfigNow();
  setMotorLastAlarmReason("anti_begal");
  setStateSource("auto");
  startTheftSiren(now);
  theftCutSiren = true;
  if (!sleepModeActive) broadcastWsStatus();
}

// Dipanggil saat HP pemilik hilang melewati batas waktu.
static void onOwnerLost(unsigned long now) {
  if (!motorMungkinDikendarai()) {
    kunciOtomatis(true);
    flushConfigNow();
    return;
  }
  if (theftLockPending) return;
  setTheftPending(true);
  if (cutoffBegalSec > 0) scheduleTheftCut(now, (unsigned long)cutoffBegalSec * 1000UL);
  setMotorLastAlarmReason("anti_begal");
  setStateSource("auto");
  startTheftSiren(now);
  if (!sleepModeActive) broadcastWsStatus();
}

static unsigned long pinLockDurationMs() {
  if (pinFailTotal < 3) return 0UL;
  if (pinFailTotal < 6) return 300000UL;   // 5 menit
  if (pinFailTotal < 9) return 900000UL;   // 15 menit
  return 3600000UL;                        // 1 jam
}

// true = baru saja terkunci
static bool recordPinFailure(unsigned long now) {
  if (pinFailTotal < 252) pinFailTotal++;
  else pinFailTotal = 252;
  persistGuardState();
  if (pinFailTotal % 3 != 0) return false;
  emergPinLockedUntilMs = now + pinLockDurationMs();
  if (emergPinLockedUntilMs == 0) emergPinLockedUntilMs = 1;
  return true;
}

static void clearPinFailures() {
  emergPinLockedUntilMs = 0;
  if (pinFailTotal == 0) return;
  pinFailTotal = 0;
  persistGuardState();
}

// Setelah boot: aki dicabut saat dibegal -> langsung terkunci; masa kunci PIN dimulai ulang.
static void guardApplyAtBoot(bool tripRestored) {
  if (theftLockPending && !tripRestored) {
    theftLockPending = false;
    setRobberyLock(true);
    cfg.modeAman = true;
    saveConfig();
    flushConfigNow();
    persistGuardState();
  }
  if (pinFailTotal >= 3) emergPinLockedUntilMs = millis() + pinLockDurationMs();
}

static void updateTheftGuard(unsigned long now) {
  const bool ownerAuthed    = (bleClientConnected && bleClientAuthed) || hasAuthenticatedWsClient();
  const bool ownerConnected = (WiFi.status() == WL_CONNECTED && (hasAuthenticatedWsClient() || wifiSessionVerified)) || (bleClientConnected && bleClientAuthed);
  if (!ownerPaired && ownerAuthed) {
    // Pemasangan pertama selesai: aktifkan anti-begal & kunci otomatis (bisa dimatikan di aplikasi)
    // Simpan nilai anti-begal LEBIH DULU: bila daya putus di sela-selanya, langkah ini diulang saat HP tersambung lagi
    if (antiBegalKeySec == 0) {
      antiBegalKeySec = 15;
      antiBegalKeyDirty = true;
      saveConfig();
      flushConfigNow();
    }
    ownerPaired = true;
    persistGuardState();
  }

  if (ownerAuthed) setRobberyLock(false);
  if (!kontakOn) ownerSeenThisTrip = false;
  else if (ownerConnected) ownerSeenThisTrip = true;
  static bool kontakSebelumnya = false;
  if (kontakSebelumnya && !kontakOn) guestTrip = false; // PIN tamu berlaku satu perjalanan
  kontakSebelumnya = kontakOn;

  if (!alarmTriggered) theftCutSiren = false;
  if (theftLockPending) {
    if (ownerConnected || bengkelModeActive || loanActive()) {
      setTheftPending(false);
      clearActiveAlarmIfAny();
      broadcastWsStatus();
    } else if (!kontakOn || !motorMungkinDikendarai()) {
      setRobberyLock(true);
      applyModeAman(false); // Sekaligus menghapus theftLockPending
      flushConfigNow();
      forceLongBeepCount(1);
    } else if (cutoffBegalSec > 0 && theftCutAtMs == 0) {
      scheduleTheftCut(now, THEFT_RESTORE_MS); // Modul baru di-restart: hitung mundur tidak diulang dari awal
      startTheftSiren(now);
    } else if (cutoffBegalSec > 0 && (long)(now - theftCutAtMs) >= 0) {
      cutEngineForTheft(now);
    } else if (cutoffBegalSec > 0 && !alarmTriggered && (long)(theftCutAtMs - now) <= (long)THEFT_FINAL_MS) {
      startTheftSiren(now);
    } else if (alarmTriggered) {
      theftRemindMs = now;
    } else if (elapsedSince(now, theftRemindMs) >= THEFT_REMIND_MS) {
      theftRemindMs = now;
      forceBeepCount(3);
    }
  }

  // Motor ditinggal dalam Mode Normal tanpa HP pemilik di dekatnya -> kunci sendiri
  static unsigned long unattendedSinceMs = 0;
  const bool ownerClose = (WiFi.status() == WL_CONNECTED && (hasAuthenticatedWsClient() || wifiSessionVerified)) ||
                          (bleClientConnected && bleClientAuthed && (bleRssiSamples == 0 || bleRssiAvg >= -88.0f));
  if (ownerPaired && antiBegalKeySec > 0 && !ownerClose && !kontakOn && !cfg.modeAman && !bengkelModeActive &&
      !starterOn && !starterPreDelayActive && dsPhase == DS_IDLE && !inSetupApMode && !sleepModeActive &&
      rfLearnTarget == RF_LEARN_NONE && !otaUpdateAuthorized) {
    if (unattendedSinceMs == 0) {
      unattendedSinceMs = (now == 0) ? 1 : now;
    } else if (elapsedSince(now, unattendedSinceMs) >= UNATTENDED_LOCK_MS) {
      unattendedSinceMs = 0;
      kunciOtomatis(true);
      flushConfigNow();
    }
  } else {
    unattendedSinceMs = 0;
  }
}
