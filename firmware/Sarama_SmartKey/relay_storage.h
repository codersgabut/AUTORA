#pragma once

// ============================================================================
// DRIVER RELAY, EEPROM, BUZZER & MODE HEMAT AKI (SLEEP)
// ============================================================================

inline void setRelay(uint8_t pin, bool on) {
  if (pin == PIN_RELAY_STANDAR) bypassStandarOn = on;
  if (pin == PIN_RELAY_BEEP) {
    digitalWrite(pin, on ? LOW : HIGH); // D4 Active-LOW: HIGH=Diam, LOW=Bunyi
  } else {
    digitalWrite(pin, on ? HIGH : LOW); // Relay utama PCB: Active-HIGH
  }
}

// Pemutus starter mandiri: timer ini tetap berjalan walau program utama tertahan jaringan (soket HP macet, permintaan web lambat).
Ticker                 starterGuardTicker;
volatile unsigned long loopBeatMs        = 0;
volatile unsigned long starterDeadlineMs = 0;
volatile bool          starterCutByGuard = false;

void onStarterGuardTimer() {
  const unsigned long t = millis();
  if ((long)(t - starterDeadlineMs) >= 0 || (unsigned long)(t - loopBeatMs) > STARTER_STALL_LIMIT_MS) {
    digitalWrite(PIN_RELAY_STARTER, LOW);
    starterCutByGuard = true;
  }
}

inline void engageStarter(unsigned long maxMs) {
  loopBeatMs        = millis();
  starterDeadlineMs = loopBeatMs + maxMs;
  starterCutByGuard = false;
  setRelay(PIN_RELAY_STARTER, true);
  starterGuardTicker.attach_ms(50, onStarterGuardTimer);
}

inline void releaseStarter() {
  setRelay(PIN_RELAY_STARTER, false);
  starterGuardTicker.detach();
  starterCutByGuard = false;
}

inline bool readPhysicalKontakOn() {
  if (!ENABLE_KONTAK_FISIK_D2) return false;
  return digitalRead(PIN_KONTAK_FISIK) == (KONTAK_FISIK_ACTIVE_LOW ? LOW : HIGH);
}

inline bool isFinderSequenceActive() {
  return finderSequenceActive || finderWaitingGap || finderBurstsLeft > 0;
}

inline void cancelFinderSequence() {
  finderSequenceActive = false;
  finderBurstsLeft = 0;
  finderWaitingGap = false;
}

void onBeepCutoffTimer() {
  setRelay(PIN_RELAY_BEEP, false);
  beepHardwareCutoffFired = true;
}

inline void disarmBeepHardwareCutoff() {
  beepCutoffTicker.detach();
  beepHardwareCutoffFired = false;
}

inline void armBeepHardwareCutoff(unsigned long onDurationMs) {
  beepCutoffTicker.detach();
  beepHardwareCutoffFired = false;
  uint32_t safeMs = (onDurationMs > BEEP_LONG_ON_MS) ? (uint32_t)BEEP_LONG_ON_MS : (uint32_t)onDurationMs;
  if (safeMs == 0) safeMs = (uint32_t)BEEP_ON_MS;
  beepCutoffTicker.once_ms(safeMs, onBeepCutoffTimer);
}

inline void stopFinderSequenceCompletely() {
  if (isFinderSequenceActive() || beepRemaining > 0 || beepIsHigh) {
    cancelFinderSequence();
    disarmBeepHardwareCutoff();
    beepRemaining = 0;
    beepIsHigh = false;
    activeBeepOnMs = BEEP_ON_MS;
    if (!alarmTriggered && !hotspotCountdownWarnActive && !keyAntiBegalWarnActive && !autoOffWarnActive && !warmupWarnActive) {
      setRelay(PIN_RELAY_BEEP, false);
    }
  }
}

void allRelaysOffSafe(bool preserveRestoredKontak = false, bool preserveRestoredStandar = false) {
  disarmBeepHardwareCutoff();
  if (!preserveRestoredKontak) {
    setRelay(PIN_RELAY_KONTAK,  false);
    setRelay(PIN_RELAY_STANDAR, false);
  } else if (!preserveRestoredStandar) {
    setRelay(PIN_RELAY_STANDAR, false);
  }
  releaseStarter();
  setRelay(PIN_RELAY_AUX_UNUSED, false);
  setRelay(PIN_RELAY_BEEP,    false);
  kontakOn                   = false;
  engineStartedInCycle       = false;
  starterOn                  = false;
  starterPreDelayActive      = false;
  starterOwnerWsClient       = -1;
  physicalKeyOwnsKontak      = false;
  physicalStarterOwnsCrank   = false;
  smartKeyStarterActive      = false;
  kontakTurnedOnAtMs         = 0;
  starterClickCount          = 0;
  rfAuthorizedStart          = false;
  warmupActive               = false;
  warmupEndAtMs              = 0;
  autoRelockArmed            = false;
  autoRelockStartedMs        = 0;
  alarmTriggered             = false;
  alarmHornPulse             = false;
  beepRemaining              = 0;
  beepIsHigh                 = false;
  activeBeepOnMs             = BEEP_ON_MS;
  cancelFinderSequence();
  hotspotCountdownWarnActive = false;
  hotspotWarnPulse           = false;
  keyAntiBegalWarnActive     = false;
  keyAntiBegalWarnPulse      = false;
  autoOffWarnActive          = false;
  autoOffWarnPulse           = false;
  autoOffWarnStartedMs       = 0;
  autoOffWarnLastBlinkMs     = 0;
  keyAntiBegalStartedMs      = 0;
  keyOffAutoLockArmed        = false;
  keyOffAutoLockForce        = false;
  keyOffAutoLockAtMs         = 0;
  rfUnlockedThisTrip         = false;
  emergencyPinTripActive     = false;
  emergPinEntryActive        = false;
  emergPinWaitEnterRelease   = false;
  emergPinDigitIdx           = 0;
  emergPinCurrentClicks      = 0;
  dsPhase                    = DS_IDLE;
}

inline const char* activeWifiSsid() {
  return cfg.wifiSsid;
}

inline const char* activeWifiPass() {
  return cfg.wifiPass;
}

inline const char* activeSerialPrefix() {
  return cfg.deviceSerial;
}

void generateFactorySerialFromChip(char* outBuf, size_t outSize) {
  if (outSize < 20) {
    if (outSize > 0) outBuf[0] = '\0';
    return;
  }
  uint8_t mac[6] = {0};
  WiFi.macAddress(mac);
  uint32_t chipId = ESP.getChipId();
  uint32_t entropyPool[10];
  entropyPool[0] = chipId;
  entropyPool[1] = (uint32_t)analogRead(PIN_STARTER_FISIK) ^ (micros() << 10);
  for (uint8_t i = 0; i < 8; i++) {
    delayMicroseconds(13);
    entropyPool[i + 2] = RANDOM_REG32 ^ ESP.getCycleCount() ^ (micros() + (uint32_t)i * 2654435761UL);
  }

  br_sha256_context shaCtx;
  br_sha256_init(&shaCtx);
  br_sha256_update(&shaCtx, mac, sizeof(mac));
  br_sha256_update(&shaCtx, entropyPool, sizeof(entropyPool));
  uint8_t digest[32];
  br_sha256_out(&shaCtx, digest);

  // 64-bit entropy acak permanen (disimpan ke EEPROM ber-CRC16): tidak dapat dihitung offline dari MAC/ChipId
  snprintf(
    outBuf,
    outSize,
    "SRM%02X%02X%02X%02X%02X%02X%02X%02X",
    digest[0],
    digest[1],
    digest[2],
    digest[3],
    digest[4],
    digest[5],
    digest[6],
    digest[7]
  );
}

String buildSetupApSsid() {
  char suffix[6];
  snprintf(suffix, sizeof(suffix), "%04X", (unsigned int)(ESP.getChipId() & 0xFFFFU));
  return String(SETUP_AP_PREFIX) + String(suffix);
}

bool buildSetupApPassword(char* outBuf, size_t outSize) {
  if (outSize == 0) return false;
#if SETUP_AP_USE_SERIAL_PASS
  const char* sn = activeSerialPrefix();
  if (sn != nullptr && strlen(sn) >= 8) {
    copySafeCString(outBuf, outSize, sn);
    return true;
  }
#endif
  copySafeCString(outBuf, outSize, SETUP_AP_PASS);
  return false;
}

inline uint16_t computePersistStateCrc16(const PersistState& state) {
  return computeCrc16Ccitt(reinterpret_cast<const uint8_t*>(&state), offsetof(PersistState, crc16));
}

void persistGuardState() {
  vault.write(EEPROM_EXT_GUARD_ADDR, EEPROM_EXT_GUARD_MAGIC);
  vault.write(EEPROM_EXT_GUARD_ADDR + 1, ownerPaired ? 1 : 0);
  vault.write(EEPROM_EXT_GUARD_ADDR + 2, theftLockPending ? 1 : 0);
  vault.write(EEPROM_EXT_GUARD_ADDR + 3, pinFailTotal);
  vault.write(EEPROM_EXT_GUARD_ADDR + 4, (uint8_t)(0xC0 | (cutoffBegalSec / 30))); // Penanda 0xC0: byte kosong = bawaan 0 (mati)
  vault.commit();
}

void flushConfigNow() {
  if (!eepromDirty && !vibSensitivityDirty && !antiBegalKeyDirty && !emergencyPinDirty && !rfAllowNoPhoneDirty) return;
  cfg.magic = EEPROM_MAGIC;
  cfg.crc16 = computePersistStateCrc16(cfg);
  bool cfgChanged = !(hasLastCommittedCfg && memcmp(&cfg, &lastCommittedCfg, sizeof(PersistState)) == 0);
  if (!cfgChanged && !vibSensitivityDirty && !antiBegalKeyDirty && !emergencyPinDirty && !rfAllowNoPhoneDirty) {
    eepromDirty = false;
    return;
  }
  bool identityChanged = false;
  if (cfgChanged) {
    vault.put(0, cfg);
    identityChanged = !hasLastCommittedCfg || strcmp(cfg.deviceSerial, lastCommittedCfg.deviceSerial) != 0 ||
                      strcmp(cfg.wifiSsid, lastCommittedCfg.wifiSsid) != 0 || strcmp(cfg.wifiPass, lastCommittedCfg.wifiPass) != 0 ||
                      cfg.rfNormal != lastCommittedCfg.rfNormal || cfg.rfAman != lastCommittedCfg.rfAman;
    memcpy(&lastCommittedCfg, &cfg, sizeof(PersistState));
    hasLastCommittedCfg = true;
  }
  if (vibSensitivityDirty) {
    vault.write(EEPROM_EXT_VIB_ADDR, EEPROM_EXT_VIB_MAGIC);
    vault.write(EEPROM_EXT_VIB_ADDR + 1, vibSensitivityLevel);
    vibSensitivityDirty = false;
  }
  if (antiBegalKeyDirty) {
    vault.write(EEPROM_EXT_ANTIBEGAL_ADDR, EEPROM_EXT_ANTIBEGAL_MAGIC);
    vault.write(EEPROM_EXT_ANTIBEGAL_ADDR + 1, antiBegalKeySec);
    antiBegalKeyDirty = false;
  }
  if (emergencyPinDirty) {
    vault.write(EEPROM_EXT_EMERG_PIN_ADDR, EEPROM_EXT_EMERG_PIN_MAGIC);
    vault.write(EEPROM_EXT_EMERG_PIN_ADDR + 1, emergencyPinEnabled ? 1 : 0);
    for (uint8_t i = 0; i < 4; i++) {
      vault.write(EEPROM_EXT_EMERG_PIN_ADDR + 2 + i, emergencyPinEnabled ? emergencyPin[i] : 0);
    }
    emergencyPinDirty = false;
  }
  if (rfAllowNoPhoneDirty) {
    vault.write(EEPROM_EXT_RF_NOPHONE_ADDR, EEPROM_EXT_RF_NOPHONE_MAGIC);
    vault.write(EEPROM_EXT_RF_NOPHONE_ADDR + 1, rfAllowNoPhone ? 1 : 0);
    rfAllowNoPhoneDirty = false;
  }
  if (identityChanged && !starterOn) {
    if (vault.commitNow()) vault.mirrorToLegacy();
  } else {
    vault.commit();
  }
  eepromDirty = false;
  eepromFastFlushAtMs = 0;
}

void persistKeylessStart() {
  vault.write(EEPROM_EXT_KEYLESS_ADDR, EEPROM_EXT_KEYLESS_MAGIC);
  vault.write(EEPROM_EXT_KEYLESS_ADDR + 1, keylessStart ? 1 : 0);
  vault.write(EEPROM_EXT_KEYLESS_ADDR + 2, standarTeruji ? 0xC1 : 0xC0);
  vault.commit();
}

void saveConfig() {
  cfg.magic = EEPROM_MAGIC;
  eepromDirty = true;
  eepromDirtySinceMs = millis();
}

void scheduleFastConfigFlush(unsigned long delayMs = 450UL) {
  unsigned long now = millis();
  cfg.magic = EEPROM_MAGIC;
  eepromDirty = true;
  eepromDirtySinceMs = now;
  eepromFastFlushAtMs = now + delayMs;
  if (eepromFastFlushAtMs == 0UL) eepromFastFlushAtMs = 1UL;
}

void updateEepromDebounce(unsigned long now) {
  if (!eepromDirty || beepIsHigh || beepRemaining != 0) return;
  bool regularDue = (elapsedSince(now, eepromDirtySinceMs) >= EEPROM_DEBOUNCE_MS);
  bool fastDue = (eepromFastFlushAtMs != 0UL) && ((long)(now - eepromFastFlushAtMs) >= 0);
  if (fastDue && !regularDue) {
    // Tunda sebentar hanya jika paket RF LOCK masih berlangsung agar klik Panic / tahan 2.4 dtk tidak terpotong flash write
    bool rfLockActive = (rfLockLastPacketMs != 0UL) && (elapsedSince(now, rfLockLastPacketMs) < 350UL);
    bool maxDeadline = (elapsedSince(now, eepromDirtySinceMs) >= 3000UL);
    if (rfLockActive && !maxDeadline) {
      return;
    }
  }
  if (regularDue || fastDue) {
    flushConfigNow();
  }
}

void loadConfig() {
  vault.begin();
  vault.get(0, cfg);
  bool changed = false;

  bool hadExistingMagic = (cfg.magic == EEPROM_MAGIC || cfg.magic == EEPROM_MAGIC_V4);
  bool crcValid = (cfg.magic == EEPROM_MAGIC) && (cfg.crc16 == computePersistStateCrc16(cfg));

  if (!crcValid) {
    if (cfg.magic == EEPROM_MAGIC) {
      Serial.println(F("[EEPROM] Checksum CRC16 tidak cocok — memulihkan konfigurasi aman."));
    }
    LegacyPersistStateV4 legacyV4;
    vault.get(0, legacyV4);

    memset(&cfg, 0, sizeof(cfg));
    cfg.magic             = EEPROM_MAGIC;
    cfg.starterCrankMs    = (uint16_t)AUTO_CRANK_MS;
    cfg.fuelPumpDelayMs   = (uint16_t)FUEL_PUMP_DELAY_MS;
    cfg.vibrationSensorOn = ENABLE_VIBRATION_SENSOR_D0;

    bool v4Valid = (legacyV4.magic == EEPROM_MAGIC_V4) &&
      (legacyV4.crc16 == computeCrc16Ccitt(reinterpret_cast<const uint8_t*>(&legacyV4), offsetof(LegacyPersistStateV4, crc16)));

    if (v4Valid) {
      cfg.modeAman          = legacyV4.modeAman;
      cfg.silentMode        = legacyV4.silentMode;
      cfg.remoteFisikOn     = legacyV4.remoteFisikOn;
      cfg.autoStartOn       = legacyV4.autoStartOn;
      cfg.rssiThreshold     = legacyV4.rssiThreshold;
      cfg.rfNormal          = legacyV4.rfNormal;
      cfg.rfAman            = legacyV4.rfAman;
      cfg.rfBeep            = legacyV4.rfBeep;
      cfg.rfStartStop       = legacyV4.rfStartStop;
      cfg.wifiProvisioned   = legacyV4.wifiProvisioned;
      copySafeCString(cfg.wifiSsid, sizeof(cfg.wifiSsid), legacyV4.wifiSsid);
      copySafeCString(cfg.wifiPass, sizeof(cfg.wifiPass), legacyV4.wifiPass);
      copySafeCString(cfg.deviceSerial, sizeof(cfg.deviceSerial), legacyV4.deviceSerial);
      cfg.starterCrankMs    = legacyV4.starterCrankMs;
      cfg.fuelPumpDelayMs   = legacyV4.fuelPumpDelayMs;
      cfg.vibrationSensorOn = ENABLE_VIBRATION_SENSOR_D0;
    } else {
      // Fail-secure: unit yang sudah pernah terpakai namun CRC korup otomatis terkunci Mode Aman
      cfg.modeAman      = hadExistingMagic || vault.damaged;
      cfg.silentMode    = false;
      cfg.remoteFisikOn = true;
      cfg.autoStartOn   = false;
      cfg.rssiThreshold = -72;
      cfg.rfAman        = RF_CODE_AMAN;
      cfg.rfNormal      = RF_CODE_NORMAL;
      cfg.rfBeep        = RF_CODE_BEEP;
      cfg.rfStartStop   = RF_CODE_STARTSTOP;
      if (strlen(STA_SSID) > 0) {
        copySafeCString(cfg.wifiSsid, sizeof(cfg.wifiSsid), STA_SSID);
        copySafeCString(cfg.wifiPass, sizeof(cfg.wifiPass), STA_PASS);
        cfg.wifiProvisioned = true;
      } else {
        cfg.wifiProvisioned = false;
        cfg.wifiSsid[0] = '\0';
        cfg.wifiPass[0] = '\0';
      }
      if (isValidSerialString(SERIAL_PREFIX)) {
        copySafeCString(cfg.deviceSerial, sizeof(cfg.deviceSerial), SERIAL_PREFIX);
      } else {
        generateFactorySerialFromChip(cfg.deviceSerial, sizeof(cfg.deviceSerial));
      }
    }
    changed = true;
  }

  // Pastikan Serial selalu terisi & valid
  cfg.wifiSsid[sizeof(cfg.wifiSsid) - 1] = '\0';
  cfg.wifiPass[sizeof(cfg.wifiPass) - 1] = '\0';
  cfg.deviceSerial[sizeof(cfg.deviceSerial) - 1] = '\0';
  if (!isValidSerialString(cfg.deviceSerial)) {
    if (isValidSerialString(SERIAL_PREFIX)) {
      copySafeCString(cfg.deviceSerial, sizeof(cfg.deviceSerial), SERIAL_PREFIX);
    } else {
      generateFactorySerialFromChip(cfg.deviceSerial, sizeof(cfg.deviceSerial));
    }
    changed = true;
  }
  if (cfg.wifiProvisioned && strlen(cfg.wifiSsid) == 0) {
    cfg.wifiProvisioned = false;
    changed = true;
  }

  if (cfg.rssiThreshold > -40 || cfg.rssiThreshold < -95) {
    cfg.rssiThreshold = -72;
    changed = true;
  } else if (cfg.rssiThreshold < AUTO_START_RSSI_MIN) {
    cfg.rssiThreshold = AUTO_START_RSSI_MIN;
    changed = true;
  } else if (cfg.rssiThreshold > AUTO_START_RSSI_MAX) {
    cfg.rssiThreshold = AUTO_START_RSSI_MAX;
    changed = true;
  }

  // Validasi & jaga batas aman kalibrasi starter & pompa injeksi (universal lintas merk)
  if (cfg.starterCrankMs < STARTER_CRANK_MIN_MS || cfg.starterCrankMs > STARTER_CRANK_MAX_MS) {
    cfg.starterCrankMs = (uint16_t)AUTO_CRANK_MS;
    changed = true;
  }
  if (cfg.fuelPumpDelayMs > FUEL_PUMP_MAX_MS) {
    cfg.fuelPumpDelayMs = (uint16_t)FUEL_PUMP_DELAY_MS;
    changed = true;
  }

  if (vault.damaged) { // Semua catatan rusak, data dari cadangan lama: tetap terkunci sampai HP pemilik tersambung
    cfg.modeAman = true;
    changed = true;
  }
  if (changed || vault.legacyLoaded) {
    eepromDirty = true;
    flushConfigNow();
  } else {
    memcpy(&lastCommittedCfg, &cfg, sizeof(PersistState));
    hasLastCommittedCfg = true;
  }

  // Unit lama (belum punya catatan ini) dianggap sudah punya pemilik; unit pabrik baru belum
  if (vault.read(EEPROM_EXT_GUARD_ADDR) == EEPROM_EXT_GUARD_MAGIC) {
    ownerPaired      = (vault.read(EEPROM_EXT_GUARD_ADDR + 1) == 1);
    theftLockPending = (vault.read(EEPROM_EXT_GUARD_ADDR + 2) == 1);
    pinFailTotal     = vault.read(EEPROM_EXT_GUARD_ADDR + 3);
    const uint8_t cutRaw = vault.read(EEPROM_EXT_GUARD_ADDR + 4);
    const long    cutSec = (cutRaw & 0x0F) * 30L;
    cutoffBegalSec   = ((cutRaw & 0xF0) == 0xC0 && validCutoffSec(cutSec)) ? (uint8_t)cutSec : 0;
  } else {
    ownerPaired = hadExistingMagic;
    persistGuardState();
  }

  uint8_t extVibMagic = vault.read(EEPROM_EXT_VIB_ADDR);
  uint8_t extVibVal   = vault.read(EEPROM_EXT_VIB_ADDR + 1);
  if (extVibMagic == EEPROM_EXT_VIB_MAGIC && extVibVal >= 1 && extVibVal <= 3) {
    vibSensitivityLevel = extVibVal;
  } else {
    vibSensitivityLevel = 2;
  }
  vibSensitivityDirty = false;

  uint8_t extAbMagic = vault.read(EEPROM_EXT_ANTIBEGAL_ADDR);
  uint8_t extAbVal   = vault.read(EEPROM_EXT_ANTIBEGAL_ADDR + 1);
  if (extAbMagic == EEPROM_EXT_ANTIBEGAL_MAGIC && (extAbVal == 0 || extAbVal == 10 || extAbVal == 15 || extAbVal == 20)) {
    antiBegalKeySec = extAbVal;
  } else {
    antiBegalKeySec = 0;
  }
  antiBegalKeyDirty = false;

  uint8_t extPinMagic = vault.read(EEPROM_EXT_EMERG_PIN_ADDR);
  uint8_t extPinOn    = vault.read(EEPROM_EXT_EMERG_PIN_ADDR + 1);
  if (extPinMagic == EEPROM_EXT_EMERG_PIN_MAGIC && extPinOn == 1) {
    bool pinValid = true;
    uint8_t loadedPin[4] = { 0, 0, 0, 0 };
    for (uint8_t i = 0; i < 4; i++) {
      loadedPin[i] = vault.read(EEPROM_EXT_EMERG_PIN_ADDR + 2 + i);
      if (loadedPin[i] < 1 || loadedPin[i] > 5) {
        pinValid = false;
      }
    }
    if (pinValid) {
      emergencyPinEnabled = true;
      memcpy(emergencyPin, loadedPin, 4);
    } else {
      emergencyPinEnabled = false;
      memset(emergencyPin, 0, 4);
    }
  } else {
    emergencyPinEnabled = false;
    memset(emergencyPin, 0, 4);
  }
  emergencyPinDirty = false;

  // Belum pernah dipilih: pemilik yang sudah memakai Auto-Start tetap menyala sendiri, lainnya hanya buka kunci
  const bool keylessTersimpan = vault.read(EEPROM_EXT_KEYLESS_ADDR) == EEPROM_EXT_KEYLESS_MAGIC;
  keylessStart  = keylessTersimpan ? vault.read(EEPROM_EXT_KEYLESS_ADDR + 1) != 0 : cfg.autoStartOn;
  standarTeruji = keylessTersimpan && vault.read(EEPROM_EXT_KEYLESS_ADDR + 2) == 0xC1;
  standarUji    = standarTeruji ? STANDAR_LULUS : STANDAR_BELUM;
  rfAllowNoPhone = (vault.read(EEPROM_EXT_RF_NOPHONE_ADDR) == EEPROM_EXT_RF_NOPHONE_MAGIC &&
                    vault.read(EEPROM_EXT_RF_NOPHONE_ADDR + 1) == 1);
  rfAllowNoPhoneDirty = false;
}

// Topeng PIN tamu per unit: isi flash yang disalin tidak langsung memperlihatkan angkanya
static inline uint8_t unitMaskByte(uint8_t idx) {
  return (uint8_t)(0x5A ^ (idx * 0x1D) ^ (ESP.getChipId() >> (8U * (idx & 1U))));
}

// Auto-kalibrasi nilai diam (idle baseline) Pin A0 tombol starter saat boot agar toleran lintas motor & kabel
void calibrateStarterA0Baseline() {
  long sum = 0;
  for (uint8_t i = 0; i < 8; i++) {
    sum += analogRead(PIN_STARTER_FISIK);
    delay(2);
  }
  int avg = (int)(sum / 8);
  if (avg >= 700) {
    starterA0Baseline = avg;
    starterA0PressThreshold = constrain(avg - 420, 220, 480);
    starterA0ReleaseThreshold = constrain(avg - 220, starterA0PressThreshold + 150, 760);
  } else {
    // Jika tombol sedang ditekan saat boot atau nilai anomali, pakai standar aman
    starterA0Baseline = 1000;
    starterA0PressThreshold = STARTER_A0_PRESS_MAX;
    starterA0ReleaseThreshold = STARTER_A0_RELEASE_MIN;
  }
  Serial.print(F("[STARTER] Auto-baseline A0="));
  Serial.print(starterA0Baseline);
  Serial.print(F(" (Tekan<"));
  Serial.print(starterA0PressThreshold);
  Serial.print(F(", Lepas>="));
  Serial.print(starterA0ReleaseThreshold);
  Serial.print(F(") | Crank="));
  Serial.print(cfg.starterCrankMs);
  Serial.print(F("ms | Pompa="));
  Serial.print(cfg.fuelPumpDelayMs);
  Serial.println(F("ms"));
}

void triggerBeepPulse(uint8_t count, unsigned long onDurationMs, bool forceSound, bool preserveFinder = false, unsigned long gapDurationMs = BEEP_GAP_MS) {
  if (count == 0 || onDurationMs == 0) return;
  if (!forceSound && cfg.silentMode) return;
  if (!preserveFinder) {
    cancelFinderSequence();
  }
  disarmBeepHardwareCutoff();
  alarmHornPulse = false;
  hotspotWarnPulse = false;
  unsigned long now = millis();
  activeBeepOnMs = (onDurationMs > BEEP_LONG_ON_MS) ? BEEP_LONG_ON_MS : onDurationMs;
  activeBeepGapMs = (gapDurationMs < 40UL) ? 40UL : ((gapDurationMs > BEEP_LONG_ON_MS) ? BEEP_LONG_ON_MS : gapDurationMs);
  if (beepIsHigh) {
    setRelay(PIN_RELAY_BEEP, false);
    beepIsHigh = false;
    beepRemaining = count;
    beepTimerMs = now;
    return;
  }
  beepRemaining = count;
  beepIsHigh = true;
  beepTimerMs = now;
  setRelay(PIN_RELAY_BEEP, true);
  armBeepHardwareCutoff(activeBeepOnMs);
}

void queueBeep(uint8_t count)          { triggerBeepPulse(count, BEEP_ON_MS, false, false); }
void forceBeepCount(uint8_t count)     { triggerBeepPulse(count, BEEP_ON_MS, true, false); }
void forceLongBeepCount(uint8_t count) { triggerBeepPulse(count, BEEP_LONG_ON_MS, true, false); }
void forceFastBeepCount(uint8_t count, unsigned long onMs = 70UL, unsigned long gapMs = 70UL) { triggerBeepPulse(count, onMs, true, false, gapMs); }

void startFinderBeepSequence() {
  finderSequenceActive = true;
  finderBurstsLeft = (FINDER_TOTAL_BURSTS > 1) ? (FINDER_TOTAL_BURSTS - 1) : 0;
  finderWaitingGap = false;
  triggerBeepPulse(3, BEEP_ON_MS, true, true);
}

void updateBeepTimer(unsigned long now) {
  if (beepRemaining == 0) {
    if (beepIsHigh || beepHardwareCutoffFired) {
      disarmBeepHardwareCutoff();
      beepIsHigh = false;
      activeBeepOnMs = BEEP_ON_MS;
      activeBeepGapMs = BEEP_GAP_MS;
    }
    if (!alarmTriggered && !hotspotCountdownWarnActive && !keyAntiBegalWarnActive && !autoOffWarnActive && !warmupWarnActive) {
      // Failsafe keras: pastikan pin buzzer selalu OFF saat idle agar mustahil nyangkut bunyi panjang
      setRelay(PIN_RELAY_BEEP, false);
    }
    if (finderWaitingGap) {
      if (alarmTriggered) {
        cancelFinderSequence();
        return;
      }
      if (elapsedSince(now, finderGapStartMs) >= FINDER_BURST_GAP_MS) {
        finderWaitingGap = false;
        if (finderBurstsLeft > 0) {
          finderBurstsLeft--;
          triggerBeepPulse(3, BEEP_ON_MS, true, true);
        } else {
          finderSequenceActive = false;
        }
      }
    }
    return;
  }
  if (beepIsHigh) {
    if (beepHardwareCutoffFired || elapsedSince(now, beepTimerMs) >= activeBeepOnMs) {
      disarmBeepHardwareCutoff();
      beepIsHigh = false;
      setRelay(PIN_RELAY_BEEP, false);
      beepTimerMs = now;
      beepRemaining--;
      if (beepRemaining == 0) {
        activeBeepOnMs = BEEP_ON_MS;
        activeBeepGapMs = BEEP_GAP_MS;
        if (finderBurstsLeft > 0 && !alarmTriggered) {
          finderWaitingGap = true;
          finderGapStartMs = now;
        } else {
          finderSequenceActive = false;
        }
      }
    }
  } else if (elapsedSince(now, beepTimerMs) >= activeBeepGapMs) {
    beepIsHigh = true;
    beepTimerMs = now;
    setRelay(PIN_RELAY_BEEP, true);
    armBeepHardwareCutoff(activeBeepOnMs);
  }
}

inline void resetWsClientSlot(uint8_t idx) {
  if (idx >= WEBSOCKETS_SERVER_CLIENT_MAX) return;
  wsClientSessionAuthed[idx] = false;
  wsClientNonce[idx][0] = '\0';
  wsClientSessionKey[idx][0] = '\0';
  wsClientCmdSeq[idx] = 0;
  wsClientConnectedMs[idx] = 0;
}

inline void resetAllWsClientSlots() {
  for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
    resetWsClientSlot(i);
  }
}

inline void stopWebSocketService() {
  bool wasRunning = wsServerRunning;
  wsServerRunning = false;
  resetAllWsClientSlots();
  if (wasRunning) {
    webSocket.close();
  }
}

void enterPowerSaveSleep(bool quiet = false) {
  if (sleepModeActive || kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    return;
  }
  if (!cfg.modeAman) {
    cfg.modeAman = true;
    asalKunci = KUNCI_MANUAL;
    keylessLupakan();
    saveConfig();
  }
  // Setelan Remote Fisik pemilik tidak diubah: kunci kontak dan tombol starter selalu bisa membangunkan WiFi.
  sleepAgainWhenIdle  = false;
  flushConfigNow();
  allRelaysOffSafe();
  // 3x beep konfirmasi masuk Mode Hemat Daya sebelum WiFi dimatikan
  for (uint8_t i = 0; i < 3 && !quiet; i++) {
    setRelay(PIN_RELAY_BEEP, true);
    delay(BEEP_ON_MS);
    setRelay(PIN_RELAY_BEEP, false);
    if (i < 2) {
      delay(BEEP_GAP_MS);
    }
  }
  beepRemaining = 0;
  beepIsHigh = false;
  broadcastWsStatus();
  yield();
  delay(25);

  stopWebSocketService();
  if (mdnsRunning) {
    MDNS.end();
    mdnsRunning = false;
  }
  stopUdpDiscoveryService();

  Serial.println(F("[HEMAT AKI] Mode Aman aktif & WiFi dimatikan (Mode Hemat). Bangun: kunci kontak, tombol starter, atau tahan Tombol 2."));
  inSetupApMode              = false;
  sleepModeActive            = true;
  wifiWasConnected           = false;
  wifiSessionVerified        = false;
  wifiSessionBssidValid      = false;
  hotspotEverConnected       = false;
  wifiConnectBeepDone        = false;
  wifiDisconnectBeepDone     = false;
  psRadioAsleep              = false;
  wifiRadioPhase             = WIFI_RADIO_IDLE;
  wifiRadioPendingStartProbe = false;
  wifiRadioPendingForceReconnect = false;
  if (psScanInProgress) {
    WiFi.scanDelete();
    psScanInProgress = false;
  }
  psProbeCyclesSinceFull     = 0;
  psCycleMs                  = millis();
  disconnectStartedMs        = 0;
  failSafeTriggered          = false;
  hotspotCountdownWarnActive = false;
  hotspotWarnPulse           = false;
  WiFi.softAPdisconnect(true);
  WiFi.disconnect(false);
  WiFi.mode(WIFI_OFF);
  WiFi.forceSleepBegin();
  delay(1);
}

// Pemilik menyentuh motor (kunci kontak / tombol starter): radio dibangunkan supaya HP bisa tersambung. Tidak membuka kunci.
void wakeRadioForOwner(unsigned long now) {
  lastConnectedActivityMs = now; // Jendela pencarian hotspot penuh dimulai lagi
  if (sleepModeActive) {
    sleepModeActive    = false;
    sleepAgainWhenIdle = true;
    startWifiServices();
    pinMode(PIN_VIBRATION_SENSOR, INPUT_PULLDOWN_16);
    failSafeTriggered  = true;
  } else if (setupApIdleClosed) {
    startWifiServices();
  }
}
