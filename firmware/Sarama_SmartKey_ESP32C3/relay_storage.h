#pragma once

// ============================================================================
// DRIVER RELAY, EEPROM, BUZZER & MODE HEMAT AKI (SLEEP)
// ============================================================================

static inline uint8_t motorEmergPinMaskByte(uint8_t idx) {
  const uint8_t salt = (uint8_t)(0x5A ^ (idx * 0x1D));
  const size_t len = strlen(cfg.deviceSerial);
  if (len == 0) return salt;
  uint8_t acc = salt;
  for (size_t k = 0; k < len; k++) {
    acc = (uint8_t)((acc * 33U) ^ (uint8_t)cfg.deviceSerial[k] ^ (uint8_t)(idx * 7U));
  }
  return (acc == 0) ? salt : acc;
}

inline void setRelay(uint8_t pin, bool on) {
  if (pin == PIN_RELAY_STANDAR) bypassStandarOn = on;
  if (pin == PIN_RELAY_BEEP) {
    digitalWrite(pin, (PIN_BEEP_ACTIVE_LOW ? !on : on) ? HIGH : LOW);
  } else {
    digitalWrite(pin, on ? HIGH : LOW); // Relay utama PCB: Active-HIGH
  }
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
    if (!alarmTriggered && !hotspotCountdownWarnActive && !bleAntiBegalWarnActive && !keyAntiBegalWarnActive && !autoOffWarnActive && !warmupWarnActive) {
      setRelay(PIN_RELAY_BEEP, false);
    }
  }
}

// Pemutus starter mandiri: timer ini tetap berjalan walau loop utama tertahan jaringan/NVS.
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

inline void engageStarterGuard(unsigned long maxMs) {
  loopBeatMs        = millis();
  starterDeadlineMs = loopBeatMs + maxMs;
  starterCutByGuard = false;
  starterGuardTicker.attach_ms(50, onStarterGuardTimer);
}

inline void releaseStarterGuard() {
  starterGuardTicker.detach();
  starterCutByGuard = false;
}

void allRelaysOffSafe(bool preserveRestoredKontak = false, bool preserveRestoredStandar = false) {
  disarmBeepHardwareCutoff();
  releaseStarterGuard();
  if (!preserveRestoredKontak) {
    setRelay(PIN_RELAY_KONTAK,  false);
    setRelay(PIN_RELAY_STANDAR, false);
  } else if (!preserveRestoredStandar) {
    setRelay(PIN_RELAY_STANDAR, false);
  }
  setRelay(PIN_RELAY_STARTER, false);
  setRelay(PIN_RELAY_SEIN,    false);
  setRelay(PIN_RELAY_BEEP,    false);
  kontakOn                   = false;
  engineStartedInCycle       = false;
  engineRunningDetectedByVolt = false;
  engineStallLowVoltTicks    = 0;
  crankBaselineVolts         = 0.0f;
  smartCrankRiseTicks        = 0;
  smartCrankRiseSinceMs      = 0;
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
  panicAlarmActive           = false;
  alarmHornPulse             = false;
  beepRemaining              = 0;
  beepIsHigh                 = false;
  activeBeepOnMs             = BEEP_ON_MS;
  cancelFinderSequence();
  hotspotCountdownWarnActive = false;
  hotspotWarnPulse           = false;
  bleAntiBegalWarnActive     = false;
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
  hazardActive               = false;
  seinPulseIsHigh            = false;
  seinPulseRemaining         = 0;
  dsPhase                    = DS_IDLE;
  dsAutoRetryCount           = 0;
  dsRetryBaselineVolts       = 0.0f;
  dsRetryMinVolts            = 0.0f;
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
  uint32_t chipId = getDeviceChipId32();
  uint32_t entropyPool[10];
  entropyPool[0] = chipId;
  entropyPool[1] = (uint32_t)analogRead(PIN_STARTER_FISIK) ^ (micros() << 10);
  for (uint8_t i = 0; i < 8; i++) {
    delayMicroseconds(13);
    entropyPool[i + 2] = esp_random() ^ (micros() + (uint32_t)i * 2654435761UL);
  }

  uint8_t digest[32];
  mbedtls_sha256_context shaCtx;
  mbedtls_sha256_init(&shaCtx);
  mbedtls_sha256_starts(&shaCtx, 0);
  mbedtls_sha256_update(&shaCtx, mac, sizeof(mac));
  mbedtls_sha256_update(&shaCtx, reinterpret_cast<const unsigned char*>(entropyPool), sizeof(entropyPool));
  mbedtls_sha256_finish(&shaCtx, digest);
  mbedtls_sha256_free(&shaCtx);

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
  snprintf(suffix, sizeof(suffix), "%04X", (unsigned int)(getDeviceChipId32() & 0xFFFFU));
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

static Preferences autoraPrefs;
static bool nvsStorageReady = false;

static void writeEmergencyPinToNvs() {
  uint8_t obf[4];
  for (uint8_t i = 0; i < 4; i++) {
    obf[i] = (uint8_t)(emergencyPin[i] ^ motorEmergPinMaskByte(i));
  }
  autoraPrefs.putUChar("epen", emergencyPinEnabled ? 1 : 0);
  autoraPrefs.putBytes("epin", obf, sizeof(obf));
}

static int16_t validBatOffsetMv(int16_t mv) {
  return (mv >= BATTERY_OFFSET_MV_MIN && mv <= BATTERY_OFFSET_MV_MAX) ? mv : 0;
}

// Kalibrasi lama dibuat di atas kompensasi D2 0,48 V. Yang belum pernah dikalibrasi (0) tidak digeser.
static int16_t batOffsetFromLegacyMv(int16_t mv) {
  mv = validBatOffsetMv(mv);
  if (mv == 0) return 0;
  mv += BATTERY_OFFSET_LEGACY_ADD_MV;
  return mv > BATTERY_OFFSET_MV_MAX ? BATTERY_OFFSET_MV_MAX : mv;
}

static void writeAllToNvs() {
  if (!nvsStorageReady) return;
  cfg.magic = EEPROM_MAGIC;
  cfg.crc16 = computePersistStateCrc16(cfg);
  autoraPrefs.putBytes("cfg", &cfg, sizeof(PersistState));
  autoraPrefs.putUChar("vib", vibSensitivityLevel);
  autoraPrefs.putUChar("ab", antiBegalKeySec);
  writeEmergencyPinToNvs();
  autoraPrefs.putUChar("rfnp", rfAllowNoPhone ? 1 : 0);
  autoraPrefs.putShort("boffd", batOffsetMv);
  autoraPrefs.putUChar("v", 1);
}

void persistKeylessStart() {
  if (!nvsStorageReady) return;
  autoraPrefs.putUChar("kls", keylessStart ? 1 : 0);
  autoraPrefs.putUChar("std", standarTeruji ? 1 : 0);
}

void persistGuardState() {
  if (!nvsStorageReady) return;
  autoraPrefs.putUChar("own", ownerPaired ? 1 : 0);
  autoraPrefs.putUChar("thp", theftLockPending ? 1 : 0);
  autoraPrefs.putUChar("epf", pinFailTotal);
}

void persistLearnedCrank() {
  if (!nvsStorageReady) return;
  autoraPrefs.putUShort("lcrk", learnedCrankMs);
  autoraPrefs.putUChar("lcrkn", learnedCrankCount);
}

void flushConfigNow() {
  if (!eepromDirty && !vibSensitivityDirty && !antiBegalKeyDirty && !emergencyPinDirty && !rfAllowNoPhoneDirty && !batOffsetMvDirty) return;
  cfg.magic = EEPROM_MAGIC;
  cfg.crc16 = computePersistStateCrc16(cfg);
  bool cfgChanged = !(hasLastCommittedCfg && memcmp(&cfg, &lastCommittedCfg, sizeof(PersistState)) == 0);
  if (!cfgChanged && !vibSensitivityDirty && !antiBegalKeyDirty && !emergencyPinDirty && !rfAllowNoPhoneDirty && !batOffsetMvDirty) {
    eepromDirty = false;
    return;
  }
  if (nvsStorageReady) {
    if (cfgChanged) {
      autoraPrefs.putBytes("cfg", &cfg, sizeof(PersistState));
      memcpy(&lastCommittedCfg, &cfg, sizeof(PersistState));
      hasLastCommittedCfg = true;
    }
    if (vibSensitivityDirty) {
      autoraPrefs.putUChar("vib", vibSensitivityLevel);
      vibSensitivityDirty = false;
    }
    if (antiBegalKeyDirty) {
      autoraPrefs.putUChar("ab", antiBegalKeySec);
      antiBegalKeyDirty = false;
    }
    if (emergencyPinDirty) {
      writeEmergencyPinToNvs();
      emergencyPinDirty = false;
    }
    if (rfAllowNoPhoneDirty) {
      autoraPrefs.putUChar("rfnp", rfAllowNoPhone ? 1 : 0);
      rfAllowNoPhoneDirty = false;
    }
    if (batOffsetMvDirty) {
      autoraPrefs.putShort("boffd", batOffsetMv);
      batOffsetMvDirty = false;
    }
    autoraPrefs.putUChar("v", 1);
    eepromDirty = false;
    return;
  }
  if (cfgChanged) {
    EEPROM.put(0, cfg);
    memcpy(&lastCommittedCfg, &cfg, sizeof(PersistState));
    hasLastCommittedCfg = true;
  }
  if (vibSensitivityDirty) {
    EEPROM.write(EEPROM_EXT_VIB_ADDR, EEPROM_EXT_VIB_MAGIC);
    EEPROM.write(EEPROM_EXT_VIB_ADDR + 1, vibSensitivityLevel);
    vibSensitivityDirty = false;
  }
  if (antiBegalKeyDirty) {
    EEPROM.write(EEPROM_EXT_ANTIBEGAL_ADDR, EEPROM_EXT_ANTIBEGAL_MAGIC);
    EEPROM.write(EEPROM_EXT_ANTIBEGAL_ADDR + 1, antiBegalKeySec);
    antiBegalKeyDirty = false;
  }
  if (emergencyPinDirty) {
    EEPROM.write(EEPROM_EXT_EMERG_PIN_ADDR, EEPROM_EXT_EMERG_PIN_MAGIC_OBF);
    EEPROM.write(EEPROM_EXT_EMERG_PIN_ADDR + 1, emergencyPinEnabled ? 1 : 0);
    for (uint8_t i = 0; i < 4; i++) {
      EEPROM.write(EEPROM_EXT_EMERG_PIN_ADDR + 2 + i, (uint8_t)(emergencyPin[i] ^ motorEmergPinMaskByte(i)));
    }
    emergencyPinDirty = false;
  }
  if (rfAllowNoPhoneDirty) {
    EEPROM.write(EEPROM_EXT_RF_NOPHONE_ADDR, EEPROM_EXT_RF_NOPHONE_MAGIC);
    EEPROM.write(EEPROM_EXT_RF_NOPHONE_ADDR + 1, rfAllowNoPhone ? 1 : 0);
    rfAllowNoPhoneDirty = false;
  }
  if (batOffsetMvDirty) {
    uint16_t raw = (uint16_t)batOffsetMv;
    uint8_t hi = (uint8_t)((raw >> 8) & 0xFF);
    uint8_t lo = (uint8_t)(raw & 0xFF);
    uint8_t chk = (uint8_t)(hi ^ lo ^ 0x5A);
    EEPROM.write(EEPROM_EXT_BAT_CAL_ADDR, EEPROM_EXT_BAT_CAL_MAGIC);
    EEPROM.write(EEPROM_EXT_BAT_CAL_ADDR + 1, hi);
    EEPROM.write(EEPROM_EXT_BAT_CAL_ADDR + 2, lo);
    EEPROM.write(EEPROM_EXT_BAT_CAL_ADDR + 3, chk);
    batOffsetMvDirty = false;
  }
  EEPROM.commit();
  eepromDirty = false;
}

void saveConfig() {
  cfg.magic = EEPROM_MAGIC;
  eepromDirty = true;
  eepromDirtySinceMs = millis();
}

void updateEepromDebounce(unsigned long now) {
  if (eepromDirty && !beepIsHigh && beepRemaining == 0 &&
      (elapsedSince(now, eepromDirtySinceMs) >= EEPROM_DEBOUNCE_MS)) {
    flushConfigNow();
  }
}

void loadConfig() {
  nvsStorageReady = autoraPrefs.begin("autora_mcfg", false);
  if (nvsStorageReady) {
    deviceBootCount = autoraPrefs.getULong("boot", 0UL) + 1UL;
    autoraPrefs.putULong("boot", deviceBootCount);
  }

  bool loadedFromNvs = false;
  bool usedBefore = false;
  if (nvsStorageReady &&
      autoraPrefs.getUChar("v", 0) == 1 &&
      autoraPrefs.getBytesLength("cfg") == sizeof(PersistState) &&
      autoraPrefs.getBytes("cfg", &cfg, sizeof(PersistState)) == sizeof(PersistState) &&
      cfg.magic == EEPROM_MAGIC &&
      cfg.crc16 == computePersistStateCrc16(cfg)) {
    loadedFromNvs = true;
    usedBefore = true;
    uint8_t lv = autoraPrefs.getUChar("vib", 2);
    vibSensitivityLevel = (lv >= 1 && lv <= 3) ? lv : 2;
    vibSensitivityDirty = false;

    uint8_t ab = autoraPrefs.getUChar("ab", 0);
    antiBegalKeySec = (ab == 0 || ab == 10 || ab == 15 || ab == 20) ? ab : 0;
    antiBegalKeyDirty = false;

    bool pinEn = (autoraPrefs.getUChar("epen", 0) == 1);
    uint8_t obf[4] = {0, 0, 0, 0};
    bool pinValid = pinEn && (autoraPrefs.getBytesLength("epin") == sizeof(obf)) &&
                    (autoraPrefs.getBytes("epin", obf, sizeof(obf)) == sizeof(obf));
    if (pinValid) {
      for (uint8_t i = 0; i < 4; i++) {
        uint8_t d = (uint8_t)(obf[i] ^ motorEmergPinMaskByte(i));
        if (d < 1 || d > 5) {
          pinValid = false;
          break;
        }
        emergencyPin[i] = d;
      }
    }
    if (pinValid) {
      emergencyPinEnabled = true;
    } else {
      emergencyPinEnabled = false;
      memset(emergencyPin, 0, sizeof(emergencyPin));
    }
    emergencyPinDirty = false;

    rfAllowNoPhone = (autoraPrefs.getUChar("rfnp", 0) == 1);
    rfAllowNoPhoneDirty = false;

    keylessStart = (autoraPrefs.getUChar("kls", 0) == 1);
    standarTeruji = (autoraPrefs.getUChar("std", 0) == 1);
    standarUji = standarTeruji ? STANDAR_LULUS : STANDAR_BELUM;

    // "boffd" = kalibrasi di atas kompensasi D2 yang baru. Kunci terpisah: listrik putus saat pindah tidak menggeser dua kali.
    const int16_t belumPindah = INT16_MIN;
    int16_t storedMv = autoraPrefs.getShort("boffd", belumPindah);
    if (storedMv == belumPindah) {
      batOffsetMv = batOffsetFromLegacyMv(autoraPrefs.getShort("boff", 0));
      autoraPrefs.putShort("boffd", batOffsetMv);
    } else {
      batOffsetMv = validBatOffsetMv(storedMv);
    }
    batOffsetMvDirty = false;
  }

  bool changed = false;
  if (!loadedFromNvs) {
    EEPROM.begin(512);
    EEPROM.get(0, cfg);

    bool hadExistingMagic = (cfg.magic == EEPROM_MAGIC || cfg.magic == EEPROM_MAGIC_V4);
    usedBefore = hadExistingMagic;
    bool crcValid = (cfg.magic == EEPROM_MAGIC) && (cfg.crc16 == computePersistStateCrc16(cfg));

    if (!crcValid) {
      if (cfg.magic == EEPROM_MAGIC) {
        SARAMA_LOGLN(F("[EEPROM] Checksum CRC16 tidak cocok — memulihkan konfigurasi aman."));
      }
      LegacyPersistStateV4 legacyV4;
      EEPROM.get(0, legacyV4);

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
        cfg.modeAman      = hadExistingMagic;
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
  }

  // Unit lama (belum punya catatan ini) dianggap sudah punya pemilik; unit pabrik baru belum
  if (nvsStorageReady) {
    ownerPaired      = (autoraPrefs.getUChar("own", usedBefore ? 1 : 0) == 1);
    theftLockPending = (autoraPrefs.getUChar("thp", 0) == 1);
    pinFailTotal     = autoraPrefs.getUChar("epf", 0);
    learnedCrankMs    = autoraPrefs.getUShort("lcrk", 0);
    learnedCrankCount = autoraPrefs.getUChar("lcrkn", 0);
    if (learnedCrankMs < STARTER_CRANK_MIN_MS || learnedCrankMs > STARTER_CRANK_MAX_MS) {
      learnedCrankMs = 0;
      learnedCrankCount = 0;
    }
    persistGuardState();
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

  if (loadedFromNvs) {
    if (changed) {
      eepromDirty = true;
      flushConfigNow();
    } else {
      memcpy(&lastCommittedCfg, &cfg, sizeof(PersistState));
      hasLastCommittedCfg = true;
    }
    return;
  }

  uint8_t extVibMagic = EEPROM.read(EEPROM_EXT_VIB_ADDR);
  uint8_t extVibVal   = EEPROM.read(EEPROM_EXT_VIB_ADDR + 1);
  if (extVibMagic == EEPROM_EXT_VIB_MAGIC && extVibVal >= 1 && extVibVal <= 3) {
    vibSensitivityLevel = extVibVal;
  } else {
    vibSensitivityLevel = 2;
  }
  vibSensitivityDirty = false;

  uint8_t extAbMagic = EEPROM.read(EEPROM_EXT_ANTIBEGAL_ADDR);
  uint8_t extAbVal   = EEPROM.read(EEPROM_EXT_ANTIBEGAL_ADDR + 1);
  if (extAbMagic == EEPROM_EXT_ANTIBEGAL_MAGIC && (extAbVal == 0 || extAbVal == 10 || extAbVal == 15 || extAbVal == 20)) {
    antiBegalKeySec = extAbVal;
  } else {
    antiBegalKeySec = 0;
  }
  antiBegalKeyDirty = false;

  uint8_t extPinMagic = EEPROM.read(EEPROM_EXT_EMERG_PIN_ADDR);
  uint8_t extPinEn    = EEPROM.read(EEPROM_EXT_EMERG_PIN_ADDR + 1);
  bool pinIsLegacy = (extPinMagic == EEPROM_EXT_EMERG_PIN_MAGIC);
  bool pinValid = (extPinMagic == EEPROM_EXT_EMERG_PIN_MAGIC_OBF || pinIsLegacy) && (extPinEn == 1);
  if (pinValid) {
    for (uint8_t i = 0; i < 4; i++) {
      uint8_t raw = EEPROM.read(EEPROM_EXT_EMERG_PIN_ADDR + 2 + i);
      uint8_t d = pinIsLegacy ? raw : (uint8_t)(raw ^ motorEmergPinMaskByte(i));
      if (d < 1 || d > 5) {
        pinValid = false;
        break;
      }
      emergencyPin[i] = d;
    }
  }
  if (pinValid) {
    emergencyPinEnabled = true;
    emergencyPinDirty = !nvsStorageReady && pinIsLegacy;
    if (emergencyPinDirty) {
      eepromDirty = true;
      eepromDirtySinceMs = millis();
    }
  } else {
    emergencyPinEnabled = false;
    memset(emergencyPin, 0, sizeof(emergencyPin));
    emergencyPinDirty = false;
  }

  uint8_t extRfMagic = EEPROM.read(EEPROM_EXT_RF_NOPHONE_ADDR);
  uint8_t extRfVal   = EEPROM.read(EEPROM_EXT_RF_NOPHONE_ADDR + 1);
  if (extRfMagic == EEPROM_EXT_RF_NOPHONE_MAGIC && (extRfVal == 0 || extRfVal == 1)) {
    rfAllowNoPhone = (extRfVal == 1);
  } else {
    rfAllowNoPhone = false;
  }
  rfAllowNoPhoneDirty = false;

  uint8_t extBatMagic = EEPROM.read(EEPROM_EXT_BAT_CAL_ADDR);
  uint8_t extBatHi    = EEPROM.read(EEPROM_EXT_BAT_CAL_ADDR + 1);
  uint8_t extBatLo    = EEPROM.read(EEPROM_EXT_BAT_CAL_ADDR + 2);
  uint8_t extBatChk   = EEPROM.read(EEPROM_EXT_BAT_CAL_ADDR + 3);
  const bool extBatLegacy = (extBatMagic == EEPROM_EXT_BAT_CAL_MAGIC_LEGACY);
  if ((extBatMagic == EEPROM_EXT_BAT_CAL_MAGIC || extBatLegacy) && extBatChk == (uint8_t)(extBatHi ^ extBatLo ^ 0x5A)) {
    const int16_t storedMv = (int16_t)(((uint16_t)extBatHi << 8) | (uint16_t)extBatLo);
    batOffsetMv = extBatLegacy ? batOffsetFromLegacyMv(storedMv) : validBatOffsetMv(storedMv);
  } else {
    batOffsetMv = 0;
  }
  batOffsetMvDirty = false;

  if (nvsStorageReady) {
    writeAllToNvs();
    memcpy(&lastCommittedCfg, &cfg, sizeof(PersistState));
    hasLastCommittedCfg = true;
    eepromDirty = false;
    EEPROM.end();
    SARAMA_LOGLN(F("[NVS] Konfigurasi dimigrasikan dari EEPROM ke NVS atomic."));
  } else if (changed) {
    eepromDirty = true;
    flushConfigNow();
  } else {
    memcpy(&lastCommittedCfg, &cfg, sizeof(PersistState));
    hasLastCommittedCfg = true;
  }
}

// Auto-kalibrasi nilai diam (idle baseline) Pin A0 tombol starter saat boot agar toleran lintas motor & kabel
float readBatteryVoltageV() {
  uint32_t samples[5];
  for (uint8_t i = 0; i < 5; i++) {
    samples[i] = (uint32_t)analogReadMilliVolts(PIN_BATTERY_ADC);
    delayMicroseconds(200);
  }
  for (uint8_t i = 0; i < 4; i++) {
    for (uint8_t j = i + 1; j < 5; j++) {
      if (samples[j] < samples[i]) {
        uint32_t tmp = samples[i];
        samples[i] = samples[j];
        samples[j] = tmp;
      }
    }
  }
  float avgMv = (float)(samples[1] + samples[2] + samples[3]) / 3.0f;
  float adcV = avgMv / 1000.0f;
  if (adcV < 0.05f) return 0.0f;
  float calibratedV = (adcV * BATTERY_DIVIDER_RATIO) + BATTERY_DIODE_DROP_V + ((float)batOffsetMv / 1000.0f);
  return (calibratedV < 0.0f) ? 0.0f : calibratedV;
}

float readInternalTempC() {
  float t = temperatureRead();
  if (!isfinite(t) || t < -40.0f || t > 150.0f) return 0.0f;
  return t;
}

void calibrateStarterA0Baseline() {
  long sum = 0;
  for (uint8_t i = 0; i < 8; i++) {
    sum += analogRead(PIN_STARTER_FISIK);
    delay(2);
  }
  int avg = (int)(sum / 8);
  if (avg >= 2800) {
    starterA0Baseline = avg;
    starterA0PressThreshold = constrain(avg - 1650, 900, 1900);
    starterA0ReleaseThreshold = constrain(avg - 850, starterA0PressThreshold + 600, 3100);
  } else {
    starterA0Baseline = 4000;
    starterA0PressThreshold = STARTER_A0_PRESS_MAX;
    starterA0ReleaseThreshold = STARTER_A0_RELEASE_MIN;
  }
  SARAMA_LOG(F("[STARTER] Auto-baseline GPIO0(12-bit)="));
  SARAMA_LOG(starterA0Baseline);
  SARAMA_LOG(F(" (Tekan<"));
  SARAMA_LOG(starterA0PressThreshold);
  SARAMA_LOG(F(", Lepas>="));
  SARAMA_LOG(starterA0ReleaseThreshold);
  SARAMA_LOG(F(") | Crank="));
  SARAMA_LOG(cfg.starterCrankMs);
  SARAMA_LOG(F("ms | Pompa="));
  SARAMA_LOG(cfg.fuelPumpDelayMs);
  SARAMA_LOGLN(F("ms"));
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
    if (!alarmTriggered && !hotspotCountdownWarnActive && !bleAntiBegalWarnActive && !keyAntiBegalWarnActive && !autoOffWarnActive && !warmupWarnActive) {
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
          queueSeinFlash(3, 180UL, 180UL);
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

void queueSeinFlash(uint8_t count, unsigned long onMs, unsigned long gapMs) {
  if (count == 0 || alarmTriggered || hazardActive) return;
  unsigned long now = millis();
  seinActiveOnMs = (onMs > 1000UL) ? 1000UL : ((onMs < 40UL) ? 40UL : onMs);
  seinActiveGapMs = (gapMs > 1000UL) ? 1000UL : ((gapMs < 40UL) ? 40UL : gapMs);
  seinPulseRemaining = count;
  seinPulseIsHigh = true;
  seinTimerMs = now;
  setRelay(PIN_RELAY_SEIN, true);
}

void updateSeinTimer(unsigned long now) {
  if (alarmTriggered) {
    // Saat alarm tamper/getar aktif, lampu sein ikut berkedip tegas mengikuti alarmHornPulse
    setRelay(PIN_RELAY_SEIN, alarmHornPulse);
    return;
  }
  if (hazardActive) {
    if (elapsedSince(now, seinTimerMs) >= SEIN_BLINK_MS) {
      seinTimerMs = now;
      seinPulseIsHigh = !seinPulseIsHigh;
      setRelay(PIN_RELAY_SEIN, seinPulseIsHigh);
    }
    return;
  }
  if (seinPulseRemaining == 0) {
    if (seinPulseIsHigh) {
      seinPulseIsHigh = false;
      setRelay(PIN_RELAY_SEIN, false);
    }
    return;
  }
  if (seinPulseIsHigh) {
    if (elapsedSince(now, seinTimerMs) >= seinActiveOnMs) {
      seinPulseIsHigh = false;
      setRelay(PIN_RELAY_SEIN, false);
      seinTimerMs = now;
      seinPulseRemaining--;
    }
  } else if (elapsedSince(now, seinTimerMs) >= seinActiveGapMs) {
    seinPulseIsHigh = true;
    seinTimerMs = now;
    setRelay(PIN_RELAY_SEIN, true);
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

void enterPowerSaveSleep() {
  if (sleepModeActive || kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    return;
  }
  if (!cfg.modeAman) {
    cfg.modeAman = true;
    asalKunci = KUNCI_MANUAL;
    keylessLupakan();
    saveConfig();
  }
  // Setelan Remote Fisik pemilik tidak diubah (remote bisa saja hilang): Bluetooth tetap menyala, jadi HP selalu bisa tersambung.
  flushConfigNow();
  allRelaysOffSafe();
  // 3x beep + kedip sein konfirmasi masuk Mode Hemat Daya sebelum WiFi dimatikan
  for (uint8_t i = 0; i < 3; i++) {
    setRelay(PIN_RELAY_BEEP, true);
    setRelay(PIN_RELAY_SEIN, true);
    delay(BEEP_ON_MS);
    setRelay(PIN_RELAY_BEEP, false);
    setRelay(PIN_RELAY_SEIN, false);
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

  SARAMA_LOGLN(F("[HEMAT AKI] Mode Aman aktif & WiFi dimatikan (Mode Hemat). Bangun WiFi: Tahan Tombol 2 (UNLOCK) 2-3 dtk."));
  inSetupApMode              = false;
  sleepModeActive            = true;
  wifiWasConnected           = false;
  wifiSessionVerified        = false;
  wifiSessionBssidValid      = false;
  hotspotEverConnected       = false;
  wifiConnectBeepDone        = false;
  wifiDisconnectBeepDone     = false;
  disconnectStartedMs        = 0;
  failSafeTriggered          = false;
  hotspotCountdownWarnActive = false;
  hotspotWarnPulse           = false;
  WiFi.softAPdisconnect(true);
  WiFi.disconnect(true, false);
  WiFi.mode(WIFI_OFF);
  delay(1);
}
