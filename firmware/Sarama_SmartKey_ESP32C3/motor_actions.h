#pragma once

// ============================================================================
// AKSI MOTOR INTI (APLIKASI, KUNCI FISIK & REMOTE RF 433MHz)
// ============================================================================

inline bool isAppWifiControlAllowed() {
  if (inSetupApMode) return false;
  return !cfg.modeAman || (WiFi.status() == WL_CONNECTED) || bleClientAuthed || rfAuthorizedStart;
}

static inline bool clearActiveAlarmIfAny() {
  bool wasAlarmActive = alarmTriggered;
  alarmTriggered = false;
  alarmHornPulse = false;
  bool wasWarnActive = bleAntiBegalWarnActive;
  bleAntiBegalWarnActive = false;
  if (wasAlarmActive || wasWarnActive) {
    setRelay(PIN_RELAY_BEEP, false);
    if (!hazardActive && seinPulseRemaining == 0) setRelay(PIN_RELAY_SEIN, false);
  }
  return wasAlarmActive;
}

void actionKontakOnPhysicalFactory(bool withBeep = true) {
  // Mode Normal via Kunci Kontak Fisik (D2): 100% standar pabrik Yamaha NMAX 155
  // D6 Kontak ON; D7 Bypass Standar dibiarkan OFF agar switch standar samping asli tetap aktif (naik=nyala, turun=mati)
  stopFinderSequenceCompletely();
  clearActiveAlarmIfAny();
  cancelAutoOffWarning();
  rfAuthorizedStart = false;
  manualLockAwayArmed = false;
  unlockedByManualProx = false;
  autoRelockArmed = false;
  autoRelockStartedMs = 0;
  kontakOn = true;
  kontakTurnedOnAtMs = millis();
  setRelay(PIN_RELAY_KONTAK, true);
  setRelay(PIN_RELAY_STANDAR, false);
  if (withBeep) {
    queueBeep(1);
  }
  broadcastWsStatus();
}

void actionKontakOn() {
  if (!isAppWifiControlAllowed()) {
    broadcastWsStatus();
    return;
  }
  if (kontakOn) {
    // Kontak sudah ON — perintah ke-2 diblokir/ditolak
    broadcastWsStatus();
    return;
  }
  stopFinderSequenceCompletely();
  clearActiveAlarmIfAny();
  if (cfg.modeAman) {
    cfg.modeAman = false;
    saveConfig();
  }
  rfAuthorizedStart = false;
  autoStartLockedAway = false;
  autoStartRelocked = false;
  manualLockAwayArmed = false;
  unlockedByManualProx = false;
  cancelAutoOffWarning();
  autoRelockArmed = false;
  autoRelockStartedMs = 0;
  kontakOn = true;
  kontakTurnedOnAtMs = millis();
  setRelay(PIN_RELAY_KONTAK, true);
  setRelay(PIN_RELAY_STANDAR, true); // Bypass standar samping aktif selama dikendalikan dari Aplikasi/RF
  queueBeep(1);
  broadcastWsStatus();
}

void actionKontakOff(bool skipBeep = false) {
  stopFinderSequenceCompletely();
  if (!kontakOn && dsPhase == DS_IDLE && !starterOn && !starterPreDelayActive) {
    // Sudah OFF — perintah ke-2 diblokir/ditolak
    warmupActive = false;
    warmupEndAtMs = 0;
    broadcastWsStatus();
    return;
  }
  dsPhase = DS_IDLE;
  starterOn = false;
  starterPreDelayActive = false;
  starterOwnerWsClient = -1;
  physicalKeyOwnsKontak = false;
  physicalStarterOwnsCrank = false;
  rfAuthorizedStart = false;
  warmupActive = false;
  warmupEndAtMs = 0;
  cancelAutoOffWarning();
  autoStartReady = false; // Cegah langsung menyala lagi saat motor baru dimatikan di dekat motor
  nearCount = 0;
  awayCount = 0;
  setRelay(PIN_RELAY_STARTER, false);
  setRelay(PIN_RELAY_STANDAR, false);
  kontakOn = false;
  kontakTurnedOnAtMs = 0;
  starterClickCount = 0;
  smartKeyStarterActive = false;
  engineStartedInCycle = false;
  crankAttemptedInCycle = false;
  engineRunningDetectedByVolt = false;
  engineStallLowVoltTicks = 0;
  setRelay(PIN_RELAY_KONTAK, false);
  if (!skipBeep) queueBeep(1);
  broadcastWsStatus();
}

bool isStarterInCooldown(unsigned long now) {
  if (starterCooldownUntilMs == 0) return false;
  if ((long)(now - starterCooldownUntilMs) >= 0) {
    starterCooldownUntilMs = 0;
    starterCrankBurstCount = 0;
    starterBurstWindowStartMs = 0;
    return false;
  }
  return true;
}

uint8_t getStarterCooldownRemainingSec(unsigned long now) {
  if (!isStarterInCooldown(now)) return 0;
  unsigned long remMs = (unsigned long)(starterCooldownUntilMs - now);
  unsigned long sec = (remMs + 999UL) / 1000UL;
  if (sec > 30UL) sec = 30UL;
  return (uint8_t)sec;
}

void recordStarterCrankAttempt(unsigned long now) {
  if (starterBurstWindowStartMs == 0 || elapsedSince(now, starterBurstWindowStartMs) > STARTER_COOLDOWN_WINDOW_MS) {
    starterBurstWindowStartMs = now;
    starterCrankBurstCount = 1;
    return;
  }
  if (starterCrankBurstCount < 255) {
    starterCrankBurstCount++;
  }
  if (starterCrankBurstCount >= STARTER_COOLDOWN_MAX_CRANKS) {
    starterCooldownUntilMs = now + STARTER_COOLDOWN_LOCK_MS;
    SARAMA_LOGLN(F("[STARTER] 3x crank berturut -> aktifkan jeda pendinginan dinamo 5 detik."));
  }
}

void actionLangsungHidup(bool skipDefaultBeep = false, bool fromRf = false) {
  if (!fromRf && !isAppWifiControlAllowed()) {
    broadcastWsStatus();
    return;
  }
  if (inSetupApMode || theftLockPending) {
    broadcastWsStatus();
    return;
  }
  unsigned long nowMs = millis();
  if (isStarterInCooldown(nowMs)) {
    SARAMA_LOGLN(F("[STARTER] Dinamo sedang pendinginan 5 detik — tunggu sebentar."));
    forceFastBeepCount(2, 60UL, 60UL);
    broadcastWsStatus();
    return;
  }
  float liveV = kontakOn ? readBatteryVoltageV() : 0.0f;
  if (dsPhase != DS_IDLE || starterOn || starterPreDelayActive ||
      (kontakOn && (engineStartedInCycle || engineRunningDetectedByVolt || liveV >= BATTERY_ENGINE_RUNNING_V))) {
    // Proses starter/langsung hidup sudah berjalan atau mesin sudah hidup di siklus ini — perintah ke-2 diblokir
    if (kontakOn && liveV >= BATTERY_ENGINE_RUNNING_V) {
      engineRunningDetectedByVolt = true;
      engineStartedInCycle = true;
    }
    broadcastWsStatus();
    return;
  }
  recordStarterCrankAttempt(nowMs);
  stopFinderSequenceCompletely();
  clearActiveAlarmIfAny();
  if (cfg.modeAman) {
    cfg.modeAman = false;
    saveConfig();
  }
  rfAuthorizedStart = fromRf;
  rfStartButuhHp    = fromRf && !rfTanpaHpBoleh(rfPacketRolling);
  autoStartLockedAway = false;
  autoStartRelocked = false;
  manualLockAwayArmed = false;
  unlockedByManualProx = false;
  cancelAutoOffWarning();
  autoRelockArmed = false;
  autoRelockStartedMs = 0;
  starterOn = false;
  starterPreDelayActive = false;
  starterOwnerWsClient = -1;
  setRelay(PIN_RELAY_STARTER, false);
  bool wasKontakOn = kontakOn && kontakTurnedOnAtMs != 0;
  kontakOn = true;
  if (!wasKontakOn) {
    kontakTurnedOnAtMs = nowMs;
  }
  setRelay(PIN_RELAY_KONTAK, true);
  setRelay(PIN_RELAY_STANDAR, true); // Aktif sejak awal agar pompa bensin NMAX tetap bekerja saat standar samping turun
  dsPhase = DS_WAIT_PUMP;
  dsTimerMs = wasKontakOn ? kontakTurnedOnAtMs : nowMs;
  if (!skipDefaultBeep) {
    queueBeep(1);
  }
  broadcastWsStatus();
}

void actionLangsungHidupFromRf() {
  stopFinderSequenceCompletely();
  actionLangsungHidup(false, true);
}

void applyModeAman(bool withBeep) {
  setTheftPending(false);
  guestTrip = false;
  stopFinderSequenceCompletely();
  cancelAutoOffWarning();
  autoStartRelocked = false;
  autoStartReady = false;
  manualLockAwayArmed = false;
  unlockedByManualProx = false;
  rfAuthorizedStart = false;
  bengkelModeActive = false;
  bengkelModeStartedMs = 0;
  warmupActive = false;
  warmupEndAtMs = 0;
  autoRelockArmed = false;
  autoRelockStartedMs = 0;
  keyAntiBegalStartedMs = 0;
  keyAntiBegalWarnActive = false;
  keyAntiBegalWarnPulse = false;
  keyOffAutoLockArmed = false;
  keyOffAutoLockForce = false;
  keyOffAutoLockAtMs = 0;
  rfUnlockedThisTrip = false;
  emergencyPinTripActive = false;
  emergPinEntryActive = false;
  emergPinWaitEnterRelease = false;
  emergPinDigitIdx = 0;
  emergPinCurrentClicks = 0;
  starterOwnerWsClient = -1;
  if (cfg.modeAman && !kontakOn && dsPhase == DS_IDLE && !starterOn && !starterPreDelayActive && !alarmTriggered) {
    // Mode Aman sudah aktif dan motor sudah mati — perintah ke-2 diblokir
    broadcastWsStatus();
    return;
  }
  cfg.modeAman = true;
  dsPhase = DS_IDLE;
  starterOn = false;
  starterPreDelayActive = false;
  physicalKeyOwnsKontak = false;
  physicalStarterOwnsCrank = false;
  nearCount = 0;
  awayCount = 0;
  kontakOn = false;
  kontakTurnedOnAtMs = 0;
  starterClickCount = 0;
  smartKeyStarterActive = false;
  engineStartedInCycle = false;
  crankAttemptedInCycle = false;
  engineRunningDetectedByVolt = false;
  engineStallLowVoltTicks = 0;
  setRelay(PIN_RELAY_STARTER, false);
  setRelay(PIN_RELAY_STANDAR, false);
  setRelay(PIN_RELAY_KONTAK, false);
  clearActiveAlarmIfAny();
  if (withBeep) {
    queueSeinFlash(1); // 1x kedip sein LOCK (tetap berkedip walau Mode Senyap aktif!)
    if (physicalKeyStable || readPhysicalKontakOn()) {
      if (!cfg.silentMode) {
        forceFastBeepCount(2, 70UL, 70UL);
      }
    } else {
      queueBeep(1); // 1x beep pendek (115 ms) khusus Mode Aman (LOCK)
    }
  }
  saveConfig();
  flushConfigNow(); // Simpan Mode Aman instan agar cabut-pasang aki tidak mereset ke Mode Normal
  broadcastWsStatus();
}

void actionModeAman() {
  autoStartLockedAway = false;
  autoStartRelocked = false;
  manualLockAwayArmed = false;
  unlockedByManualProx = false;
  applyModeAman(true);
}

void actionModeNormal() {
  stopFinderSequenceCompletely();
  if (!cfg.modeAman && !alarmTriggered) {
    // Mode Normal sudah aktif — perintah ke-2 diblokir
    broadcastWsStatus();
    return;
  }
  cfg.modeAman = false;
  smartKeyStarterActive = false;
  autoStartLockedAway = false;
  autoStartRelocked = false;
  manualLockAwayArmed = false;
  unlockedByManualProx = false;
  clearActiveAlarmIfAny();
  // OEM Fail-Safe Interlock: jika kunci kontak fisik sudah dalam posisi ON saat pindah ke Mode Normal,
  // jangan langsung menyalakan kelistrikan (anti bobol kunci T & anti lupa kunci ON); wajib putar OFF dulu lalu ON kembali.
  bool keyLeftOn = (physicalKeyStable || readPhysicalKontakOn()) && !kontakOn;
  if (keyLeftOn) {
    physicalKeyLastRaw = true;
    physicalKeyStable = true;
    physicalKeyOwnsKontak = false;
    physicalKeyChangedMs = millis();
  }
  if (!kontakOn && !bengkelModeActive) {
    // OEM Re-Arm: jika 45 detik setelah Unlock kontak tidak dinyalakan, otomatis kunci kembali ke Mode Aman
    autoRelockArmed = true;
    autoRelockStartedMs = millis();
  }
  queueSeinFlash(2); // 2x kedip sein UNLOCK (tetap berkedip walau Mode Senyap aktif!)
  if (keyLeftOn && !cfg.silentMode) {
    forceFastBeepCount(3, 65UL, 65UL); // 3x beep cepat halus tanda Mode Normal terbuka namun kunci fisik masih posisi ON (wajib OFF->ON)
  } else {
    queueBeep(2); // 2x beep pendek cepat (2x 115 ms) khusus Mode Normal (UNLOCK) — WiFi tetap mati bila sedang di Mode Hemat
  }
  saveConfig();
  broadcastWsStatus();
}

void actionKontakOnFromSmartStarter() {
  stopFinderSequenceCompletely();
  clearActiveAlarmIfAny();
  if (cfg.modeAman) {
    cfg.modeAman = false;
    saveConfig();
  }
  smartKeyStarterActive = true;
  autoStartLockedAway = false;
  autoStartRelocked = false;
  manualLockAwayArmed = false;
  unlockedByManualProx = false;
  cancelAutoOffWarning();
  autoRelockArmed = false;
  autoRelockStartedMs = 0;
  kontakOn = true;
  engineStartedInCycle = false;
  crankAttemptedInCycle = false;
  kontakTurnedOnAtMs = millis();
  setRelay(PIN_RELAY_KONTAK, true);
  setRelay(PIN_RELAY_STANDAR, true); // Bypass standar samping
  forceBeepCount(2); // 2x beep konfirmasi kontak ON
  broadcastWsStatus();
}

void actionMatikanFromSmartStarter() {
  stopFinderSequenceCompletely();
  smartKeyStarterActive = false;
  applyModeAman(false); // Matikan kontak, mesin & kunci Mode Aman
  forceLongBeepCount(1); // 1x beep panjang konfirmasi motor mati & terkunci aman
  saveConfig();
  broadcastWsStatus();
}

void wakeFromPowerSaveSleep() {
  if (!sleepModeActive) {
    return;
  }
  stopFinderSequenceCompletely();
  bool canDisarmModeAman = !rfLockedOut() && (RF_STATIC_ALLOW_UNLOCK_START || rfTanpaHpBoleh(rfPacketRolling) || ownerPhoneNear());
  sleepModeActive = false;
  if (canDisarmModeAman) {
    cfg.modeAman = false;
    clearActiveAlarmIfAny();
    if (!kontakOn && !bengkelModeActive) {
      // OEM Re-Arm: jika 45 detik setelah bangun WiFi kontak tidak dinyalakan, kunci kembali ke Mode Aman (otomatis batal bila kontak ON)
      autoRelockArmed = true;
      autoRelockStartedMs = millis();
    } else {
      autoRelockArmed = false;
      autoRelockStartedMs = 0;
    }
  } else {
    autoRelockArmed = false;
    autoRelockStartedMs = 0;
  }
  autoStartLockedAway = false;
  autoStartRelocked = false;
  manualLockAwayArmed = false;
  unlockedByManualProx = false;
  cancelAutoOffWarning();
  smartKeyStarterActive = false;
  if (!kontakOn) {
    physicalKeyOwnsKontak = false;
  }
  starterOwnerWsClient = -1;
  saveConfig();
  startWifiServices();
  pinMode(PIN_VIBRATION_SENSOR, INPUT_PULLDOWN);
  if (WiFi.status() != WL_CONNECTED) {
    // Cegah timer failsafe 10 detik mengunci ulang sebelum pengguna menyalakan Hotspot HP
    failSafeTriggered = true;
  }
  forceBeepCount(2); // 2x beep pendek paksa tanda WiFi menyala kembali dari Mode Hemat Daya
  broadcastWsStatus();
}

void actionSeinOn() {
  hazardActive = true;
  seinPulseIsHigh = true;
  seinPulseRemaining = 0;
  seinTimerMs = millis();
  setRelay(PIN_RELAY_SEIN, true);
  broadcastWsStatus();
}

void actionSeinOff() {
  hazardActive = false;
  seinPulseIsHigh = false;
  seinPulseRemaining = 0;
  if (!alarmTriggered) {
    setRelay(PIN_RELAY_SEIN, false);
  }
  broadcastWsStatus();
}

void actionHazardToggle() {
  if (hazardActive) actionSeinOff();
  else actionSeinOn();
}

void stopStarterOutputKeepKontak() {
  starterOn = false;
  starterPreDelayActive = false;
  starterOwnerWsClient = -1;
  physicalStarterOwnsCrank = false;
  crankBaselineVolts = 0.0f;
  smartCrankRiseTicks = 0;
  smartCrankRiseSinceMs = 0;
  setRelay(PIN_RELAY_STARTER, false);
  // Jika memakai kunci fisik (Mode Normal), biarkan D7 OFF agar standar samping bekerja sesuai pabrik;
  // jika dari Aplikasi/RF, pertahankan D7 ON selama Kontak ON agar motor tidak mati oleh standar samping
  if (physicalKeyOwnsKontak || !kontakOn) {
    setRelay(PIN_RELAY_STANDAR, false);
  }
}

void actionStarterPress(int8_t wsClientNum = -1) {
  if (!isAppWifiControlAllowed()) {
    broadcastWsStatus();
    return;
  }
  if (!kontakOn || theftLockPending) {
    // Kontak belum ON / motor sedang dibegal — tolak starter
    broadcastWsStatus();
    return;
  }
  // Proteksi OEM Anti-Grind: blokir starter jika mesin sudah hidup (pengisian kiprok >= 13.4V)
  float liveV = readBatteryVoltageV();
  if (engineRunningDetectedByVolt || liveV >= BATTERY_ENGINE_RUNNING_V) {
    if (liveV >= BATTERY_ENGINE_RUNNING_V) {
      engineRunningDetectedByVolt = true;
      engineStartedInCycle = true;
    }
    SARAMA_LOGLN(F("[STARTER] Mesin sudah hidup (>=13.4V) — blokir starter anti-grind."));
    broadcastWsStatus();
    return;
  }
  // Saat mesin dingin (<13.4V), tombol Starter manual boleh ditekan berulang selama Kontak ON
  if (starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    // Starter sudah aktif / sedang proses Direct Start — cegah tumpang tindih
    broadcastWsStatus();
    return;
  }
  unsigned long nowMs = millis();
  if (isStarterInCooldown(nowMs)) {
    SARAMA_LOGLN(F("[STARTER] Dinamo sedang pendinginan 5 detik — tunggu sebentar."));
    forceFastBeepCount(2, 60UL, 60UL);
    broadcastWsStatus();
    return;
  }
  stopFinderSequenceCompletely();
  clearActiveAlarmIfAny();
  if (cfg.modeAman) {
    cfg.modeAman = false;
    saveConfig();
  }
  autoStartLockedAway = false;
  autoStartRelocked = false;
  autoRelockArmed = false;
  autoRelockStartedMs = 0;

  setRelay(PIN_RELAY_STANDAR, true);

  starterPreDelayActive = true; // Jeda sinkron 180ms sebelum crank D5
  starterPreDelayMs = nowMs;
  starterOn = false;
  starterOwnerWsClient = wsClientNum;

  queueBeep(1);
  broadcastWsStatus();
}

void actionStarterRelease() {
  if (!starterOn && !starterPreDelayActive) {
    starterOwnerWsClient = -1;
    return;
  }
  // Tanpa kunci durasi minimal: langsung hentikan starter tepat saat tombol dilepas
  stopStarterOutputKeepKontak();
  broadcastWsStatus();
}

void cancelAutoOffWarning() {
  if (!autoOffWarnActive) return;
  autoOffWarnActive      = false;
  autoOffWarnPulse       = false;
  autoOffWarnStartedMs   = 0;
  autoOffWarnLastBlinkMs = 0;
  if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() &&
      !hotspotCountdownWarnActive && !bleAntiBegalWarnActive && !keyAntiBegalWarnActive) {
    setRelay(PIN_RELAY_BEEP, false);
  }
}

bool canAutoOffByDistance() {
  return cfg.autoStartOn &&
         kontakOn &&
         !cfg.modeAman &&
         !alarmTriggered &&
         !theftLockPending &&
         !physicalKeyOwnsKontak &&
         !rfTripExempt() &&
         !bengkelModeActive &&
         !loanActive() &&
         !warmupActive &&
         !guestTrip &&
         !emergencyPinTripActive;
}

void startAutoOffWarning(unsigned long now) {
  if (autoOffWarnActive || !canAutoOffByDistance()) return;
  autoOffWarnActive      = true;
  autoOffWarnStartedMs   = (now == 0) ? 1 : now;
  autoOffWarnLastBlinkMs = now;
  autoOffWarnPulse       = true;
  if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() &&
      !hotspotCountdownWarnActive && !bleAntiBegalWarnActive && !keyAntiBegalWarnActive) {
    setRelay(PIN_RELAY_BEEP, true);
  }
  SARAMA_LOGLN(F("[AUTO-OFF] HP menjauh saat mesin hidup -> peringatan buzzer 5 detik."));
}

void updateAutoOffWarningLoop(unsigned long now) {
  if (kontakOn && unlockedByManualProx) {
    unlockedByManualProx = false;
  }
  if (!autoOffWarnActive) return;
  if (!canAutoOffByDistance()) {
    cancelAutoOffWarning();
    return;
  }
  if (elapsedSince(now, autoOffWarnStartedMs) >= AUTO_OFF_WARN_MS) {
    cancelAutoOffWarning();
    lastAutoEvent = "auto_off";
    autoEventSeq++;
    setStateSource("auto");
    applyModeAman(true);
    markAutoStartAway(now);
    SARAMA_LOGLN(F("[AUTO-OFF] Peringatan selesai -> mesin mati & terkunci Mode Aman otomatis (1A)."));
    return;
  }
  if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() &&
      !hotspotCountdownWarnActive && !bleAntiBegalWarnActive && !keyAntiBegalWarnActive &&
      elapsedSince(now, autoOffWarnLastBlinkMs) >= AUTO_OFF_WARN_BLINK_MS) {
    autoOffWarnLastBlinkMs = now;
    autoOffWarnPulse = !autoOffWarnPulse;
    setRelay(PIN_RELAY_BEEP, autoOffWarnPulse);
  }
}

void actionAutoStartOn() {
  if (cfg.autoStartOn) {
    // Auto Start sudah ON — anti perintah 2x
    broadcastWsStatus();
    return;
  }
  cfg.autoStartOn = true;
  autoStartLockedAway = false;
  autoStartRelocked = false;
  manualLockAwayArmed = false;
  unlockedByManualProx = false;
  cancelAutoOffWarning();
  awayCount = 0;
  nearCount = 0;
  autoDeadbandTicks = 0;
  autoRssiInit = false;
  autoStartReady = (!kontakOn && !cfg.modeAman && WiFi.status() == WL_CONNECTED);
  queueBeep(2);
  saveConfig();
  broadcastWsStatus();
}

void actionAutoStartOff() {
  if (!cfg.autoStartOn) {
    // Auto Start sudah OFF — anti perintah 2x
    broadcastWsStatus();
    return;
  }
  cfg.autoStartOn = false;
  autoStartLockedAway = false;
  autoStartRelocked = false;
  manualLockAwayArmed = false;
  unlockedByManualProx = false;
  cancelAutoOffWarning();
  awayCount = 0;
  nearCount = 0;
  autoDeadbandTicks = 0;
  autoStartReady = false;
  queueBeep(1);
  saveConfig();
  broadcastWsStatus();
}

void actionModeBunyi() {
  if (!cfg.silentMode) {
    // Mode Bersuara sudah aktif — anti perintah 2x
    broadcastWsStatus();
    return;
  }
  cfg.silentMode = false;
  queueSeinFlash(1); // Konfirmasi visual 1x kedip sein saat pindah ke Mode Bunyi
  forceBeepCount(1);
  saveConfig();
  broadcastWsStatus();
}

void actionModeSenyap() {
  if (cfg.silentMode) {
    // Mode Senyap sudah aktif — anti perintah 2x
    broadcastWsStatus();
    return;
  }
  cfg.silentMode = true;
  queueSeinFlash(1); // Konfirmasi visual senyap lewat 1x kedip sein
  // Mode Senyap ON: hening (konsisten OEM & Mobil)
  saveConfig();
  broadcastWsStatus();
}

void actionRemotOn() {
  if (cfg.remoteFisikOn) {
    // Remote Fisik sudah ON — anti perintah 2x
    broadcastWsStatus();
    return;
  }
  cfg.remoteFisikOn = true;
  queueBeep(2);
  saveConfig();
  broadcastWsStatus();
}

void actionRemotOff() {
  if (!cfg.remoteFisikOn) {
    // Remote Fisik sudah OFF — anti perintah 2x
    broadcastWsStatus();
    return;
  }
  cfg.remoteFisikOn = false;
  queueBeep(1);
  saveConfig();
  broadcastWsStatus();
}

void actionGetarOn() {
  if (cfg.vibrationSensorOn) {
    // Sensor Getar sudah ON — anti perintah 2x
    broadcastWsStatus();
    return;
  }
  cfg.vibrationSensorOn = true;
  queueBeep(2);
  saveConfig();
  broadcastWsStatus();
}

void actionGetarOff() {
  if (!cfg.vibrationSensorOn) {
    // Sensor Getar sudah OFF — anti perintah 2x
    broadcastWsStatus();
    return;
  }
  cfg.vibrationSensorOn = false;
  queueBeep(1);
  saveConfig();
  broadcastWsStatus();
}

void actionSetGetarLevel(uint8_t level) {
  uint8_t clamped = (level < 1) ? 1 : ((level > 3) ? 3 : level);
  if (vibSensitivityLevel == clamped) {
    broadcastWsStatus();
    return;
  }
  vibSensitivityLevel = clamped;
  vibSensitivityDirty = true;
  saveConfig();
  queueBeep(clamped);
  broadcastWsStatus();
}

uint8_t sanitizeAntiBegalKeySec(int sec) {
  if (sec <= 0) return 0;
  if (sec <= 12) return 10;
  if (sec <= 17) return 15;
  return 20;
}

void actionSetCutoffBegalSec(uint8_t sec) {
  cutoffBegalSec = sec;
  persistGuardState();
  queueBeep(sec == 0 ? 1 : 2);
  broadcastWsStatus();
}

void actionSetAntiBegalKeySec(uint8_t sec) {
  uint8_t normalized = sanitizeAntiBegalKeySec((int)sec);
  keyAntiBegalStartedMs = 0;
  keyAntiBegalWarnActive = false;
  keyAntiBegalWarnPulse = false;
  keyOffAutoLockArmed = false;
  keyOffAutoLockAtMs = 0;
  if (antiBegalKeySec == normalized) {
    broadcastWsStatus();
    return;
  }
  antiBegalKeySec = normalized;
  antiBegalKeyDirty = true;
  saveConfig();
  queueBeep(normalized == 0 ? 1 : 2);
  broadcastWsStatus();
}

void actionSetRfAllowNoPhone(bool allow, uint16_t hours) {
  setRfNoPhoneHours(allow ? hours : 0);
  if (!allow) cabutIzinRemoteBiasa();
  if (rfAllowNoPhone == allow) {
    broadcastWsStatus();
    return;
  }
  rfAllowNoPhone = allow;
  rfAllowNoPhoneDirty = true;
  saveConfig();
  flushConfigNow();
  queueBeep(allow ? 2 : 1);
  broadcastWsStatus();
}

void actionSetBatOffsetMv(int16_t offsetMv) {
  int16_t clamped = offsetMv;
  if (clamped < BATTERY_OFFSET_MV_MIN) clamped = BATTERY_OFFSET_MV_MIN;
  if (clamped > BATTERY_OFFSET_MV_MAX) clamped = BATTERY_OFFSET_MV_MAX;
  if (batOffsetMv == clamped) {
    cachedBatteryVolts = readBatteryVoltageV();
    broadcastWsStatus();
    return;
  }
  batOffsetMv = clamped;
  batOffsetMvDirty = true;
  saveConfig();
  flushConfigNow();
  cachedBatteryVolts = readBatteryVoltageV();
  queueBeep(1);
  broadcastWsStatus();
}

bool actionSetEmergencyPin(const char* digits4) {
  if (digits4 == nullptr || strlen(digits4) != 4) return false;
  uint8_t parsed[4];
  for (uint8_t i = 0; i < 4; i++) {
    if (digits4[i] < '1' || digits4[i] > '5') return false;
    parsed[i] = (uint8_t)(digits4[i] - '0');
  }
  memcpy(emergencyPin, parsed, 4);
  if (memcmp(accessPass.pin, parsed, 4) == 0) clearGuestPin();
  if (pertahankanRemoteTanpaHp()) rfAllowNoPhoneDirty = true;
  emergencyPinEnabled = true;
  emergencyPinDirty = true;
  emergPinEntryActive = false;
  emergPinWaitEnterRelease = false;
  emergPinDigitIdx = 0;
  emergPinCurrentClicks = 0;
  emergPinFailCount = 0;
  clearPinFailures();
  saveConfig();
  flushConfigNow();
  queueBeep(2);
  SARAMA_LOGLN(F("[PIN_DARURAT] PIN Darurat 4 digit berhasil disimpan."));
  broadcastWsStatus();
  return true;
}

void actionDisableEmergencyPin() {
  emergencyPinEnabled = false;
  memset(emergencyPin, 0, sizeof(emergencyPin));
  emergencyPinDirty = true;
  emergencyPinTripActive = false;
  emergPinEntryActive = false;
  emergPinWaitEnterRelease = false;
  emergPinDigitIdx = 0;
  emergPinCurrentClicks = 0;
  emergPinFailCount = 0;
  clearPinFailures();
  saveConfig();
  flushConfigNow();
  queueBeep(1);
  SARAMA_LOGLN(F("[PIN_DARURAT] PIN Darurat dinonaktifkan."));
  broadcastWsStatus();
}

void actionKeylessStart(bool aktif) {
  if (keylessStart != aktif) {
    keylessStart = aktif;
    persistKeylessStart();
    nearCount = 0;
    queueBeep(aktif ? 2 : 1);
  }
  broadcastWsStatus();
}

// Pemilik berdiri di titik tempat motor harus terbuka: sinyal HP saat itu menjadi batasnya.
bool actionKalibrasiJarak() {
  const int r = (bleClientConnected && bleClientAuthed && bleRssiSamples >= 3) ? (int)lroundf(bleRssiAvg) : (WiFi.status() == WL_CONNECTED ? (int)WiFi.RSSI() : 0);
  if (r >= 0 || r <= -120) return false;
  cfg.rssiThreshold = (int8_t)constrain(r - 2, (int)AUTO_START_RSSI_MIN, (int)AUTO_START_RSSI_MAX);
  nearCount = 0;
  awayCount = 0;
  autoDeadbandTicks = 0;
  saveConfig();
  queueBeep(2);
  broadcastWsStatus();
  return true;
}

void actionJarakPlus() {
  if (cfg.rssiThreshold <= AUTO_START_RSSI_MIN) {
    broadcastWsStatus();
    return;
  }
  cfg.rssiThreshold -= 3;
  if (cfg.rssiThreshold < AUTO_START_RSSI_MIN) cfg.rssiThreshold = AUTO_START_RSSI_MIN;
  nearCount = 0;
  awayCount = 0;
  autoDeadbandTicks = 0;
  saveConfig();
  queueBeep(1);
  broadcastWsStatus();
}

void actionJarakMin() {
  if (cfg.rssiThreshold >= AUTO_START_RSSI_MAX) {
    broadcastWsStatus();
    return;
  }
  cfg.rssiThreshold += 3;
  if (cfg.rssiThreshold > AUTO_START_RSSI_MAX) cfg.rssiThreshold = AUTO_START_RSSI_MAX;
  nearCount = 0;
  awayCount = 0;
  autoDeadbandTicks = 0;
  saveConfig();
  queueBeep(1);
  broadcastWsStatus();
}

void actionCariMotor() {
  if (alarmTriggered || isFinderSequenceActive()) {
    // Finder Motor sedang menyala/aktif — perintah ke-2 diblokir sampai siklus selesai
    if (!sleepModeActive) {
      broadcastWsStatus();
    }
    return;
  }
  if (autoRelockArmed) {
    autoRelockStartedMs = millis();
  }
  queueSeinFlash(3, 180UL, 180UL); // 3x kedip sein answer-back saat Finder Motor (termasuk Mode Senyap!)
  startFinderBeepSequence();
  if (!sleepModeActive) {
    broadcastWsStatus();
  }
}

bool actionSetStarterCalibration(uint16_t crankMs, uint16_t pumpDelayMs) {
  if (starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    return false;
  }
  uint16_t safeCrank = (uint16_t)constrain((unsigned long)crankMs, STARTER_CRANK_MIN_MS, STARTER_CRANK_MAX_MS);
  uint16_t safePump  = (uint16_t)constrain((unsigned long)pumpDelayMs, FUEL_PUMP_MIN_MS, FUEL_PUMP_MAX_MS);
  cfg.starterCrankMs  = safeCrank;
  cfg.fuelPumpDelayMs = safePump;
  saveConfig();
  flushConfigNow();
  queueBeep(1);
  SARAMA_LOG(F("[STARTER] Kalibrasi tersimpan -> Crank="));
  SARAMA_LOG(cfg.starterCrankMs);
  SARAMA_LOG(F("ms | Pompa="));
  SARAMA_LOG(cfg.fuelPumpDelayMs);
  SARAMA_LOGLN(F("ms"));
  broadcastWsStatus();
  return true;
}

void actionModeBengkelOn() {
  stopFinderSequenceCompletely();
  if (bengkelModeActive && !cfg.modeAman && !alarmTriggered) {
    broadcastWsStatus();
    return;
  }
  bengkelModeActive = true;
  bengkelModeStartedMs = millis();
  autoRelockArmed = false;
  autoRelockStartedMs = 0;
  clearActiveAlarmIfAny();
  cancelAutoOffWarning();
  autoStartReady = false;
  autoStartLockedAway = false;
  autoStartRelocked = false;
  manualLockAwayArmed = false;
  unlockedByManualProx = false;
  if (cfg.modeAman) {
    cfg.modeAman = false;
    saveConfig();
  }
  if ((physicalKeyStable || readPhysicalKontakOn()) && !kontakOn) {
    physicalKeyLastRaw = true;
    physicalKeyStable = true;
    physicalKeyOwnsKontak = false;
    physicalKeyChangedMs = millis();
  }
  queueBeep(2);
  SARAMA_LOGLN(F("[BENGKEL] Mode Bengkel/Valet AKTIF (auto-nonaktif setelah 4 jam idle)."));
  broadcastWsStatus();
}

void actionModeBengkelOff() {
  if (!bengkelModeActive) {
    broadcastWsStatus();
    return;
  }
  bengkelModeActive = false;
  bengkelModeStartedMs = 0;
  queueBeep(1);
  SARAMA_LOGLN(F("[BENGKEL] Mode Bengkel/Valet NONAKTIF (proteksi normal aktif kembali)."));
  broadcastWsStatus();
}

void actionPemanasanStart(unsigned long durationMs = WARMUP_DEFAULT_MS) {
  if (!isAppWifiControlAllowed() || inSetupApMode || physicalKeyOwnsKontak) {
    if (physicalKeyOwnsKontak) {
      SARAMA_LOGLN(F("[WARMUP] Ditolak: motor sedang dikendalikan Kunci Kontak Fisik."));
    }
    broadcastWsStatus();
    return;
  }
  unsigned long safeDur = constrain(durationMs, WARMUP_MIN_MS, WARMUP_MAX_MS);
  if (!kontakOn || (!engineStartedInCycle && !engineRunningDetectedByVolt)) {
    unsigned long nowMs = millis();
    if (isStarterInCooldown(nowMs)) {
      broadcastWsStatus();
      return;
    }
    actionLangsungHidup();
    if (!kontakOn) return;
  }
  warmupActive = true;
  warmupEndAtMs = millis() + safeDur;
  SARAMA_LOG(F("[WARMUP] Pemanasan mesin native aktif -> auto-cutoff "));
  SARAMA_LOG(safeDur / 1000UL);
  SARAMA_LOGLN(F(" dtk."));
  broadcastWsStatus();
}

void actionPemanasanBatal() {
  if (!warmupActive) {
    broadcastWsStatus();
    return;
  }
  warmupActive = false;
  warmupEndAtMs = 0;
  queueBeep(1);
  SARAMA_LOGLN(F("[WARMUP] Timer pemanasan mesin dibatalkan."));
  broadcastWsStatus();
}
