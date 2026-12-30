#pragma once
#include <Arduino.h>
#include <EEPROM.h>
#include <Preferences.h>
#include "config.h"
#include "crypto_auth.h"
#include "state_globals.h"
#include "auth_lockout.h"

inline const char* activeSerialPrefix() { return cfg.deviceSerial; }

static const int EEPROM_ANTIBEGAL_OFFSET = 256;
static const uint8_t EEPROM_ANTIBEGAL_MAGIC = 0xAB;
static const int EEPROM_VIB_LEVEL_OFFSET = 260;
static const uint8_t EEPROM_VIB_LEVEL_MAGIC = 0xA5;
static const int EEPROM_RF_NOPHONE_OFFSET = 264;
static const uint8_t EEPROM_RF_NOPHONE_MAGIC = 0xA7;
static const int EEPROM_EMERG_PIN_OFFSET = 268;
static const uint8_t EEPROM_EMERG_PIN_MAGIC_LEGACY = 0xA9;
static const uint8_t EEPROM_EMERG_PIN_MAGIC = 0xAA;

static Preferences carPrefs;
static bool carNvsReady = false;

static inline uint8_t emergPinMaskByte(uint8_t idx) {
  const uint8_t salt = (uint8_t)(0x5A ^ (idx * 0x1D));
  const size_t len = strlen(cfg.deviceSerial);
  if (len == 0) return salt;
  uint8_t acc = salt;
  for (size_t k = 0; k < len; k++) {
    acc = (uint8_t)((acc * 33U) ^ (uint8_t)cfg.deviceSerial[k] ^ (uint8_t)(idx * 7U));
  }
  return (acc == 0) ? salt : acc;
}

static void writeCarAllToNvs() {
  if (!carNvsReady) return;
  cfg.magic = EEPROM_MAGIC;
  cfg.crc16 = computeCrc16Ccitt((const uint8_t*)&cfg, offsetof(MobilConfig, crc16));
  carPrefs.putBytes("cfg", &cfg, sizeof(MobilConfig));
  carPrefs.putUChar("ab", antiBegalAktif ? 1 : 0);
  carPrefs.putUChar("vib", vibSensitivityLevel);
  carPrefs.putUChar("vibon", vibSensorOn ? 1 : 0);
  carPrefs.putUChar("arem", alarmRemAktif ? 1 : 0);
  carPrefs.putUChar("rfnp", rfAllowNoPhone ? 1 : 0);
  carPrefs.putUChar("rsok", remoteStartAllowed ? 1 : 0);
  carPrefs.putUChar("epen", emergencyPinEnabled ? 1 : 0);
  uint8_t obf[4];
  for (uint8_t i = 0; i < 4; i++) {
    obf[i] = (uint8_t)(emergencyPin[i] ^ emergPinMaskByte(i));
  }
  carPrefs.putBytes("epin", obf, sizeof(obf));
  carPrefs.putUChar("bukart", bukaRemTanganAktif ? 1 : 0);
  carPrefs.putUChar("accth", accTahanAktif ? 1 : 0);
  carPrefs.putUShort("srvint", servisIntervalJam);
  carPrefs.putUChar("batasl", batasStartLuarAktif ? 1 : 0);
  carPrefs.putShort("boff", batOffsetMv);
  carPrefs.putUChar("v", 1);
}

// Dipisah dari setelan supaya penyimpanan berkala tidak menulis ulang seluruh konfigurasi
void persistJamMesin() {
  if (!carNvsReady) return;
  carPrefs.putULong("jam", detikMesin);
  carPrefs.putULong("srvjam", detikMesinServis);
}

void persistGuardState() {
  if (!carNvsReady) return;
  carPrefs.putUChar("own", ownerPaired ? 1 : 0);
  carPrefs.putUChar("hjp", hijackPersisted ? 1 : 0);
  carPrefs.putUChar("epf", pinFailTotal);
  carPrefs.putUChar("cut", cutoffBegalSec);
}

void flushConfigNow() {
  if (!eepromDirty) return;
  if (carNvsReady) {
    writeCarAllToNvs();
    eepromDirty = false;
    return;
  }
  cfg.magic = EEPROM_MAGIC;
  cfg.crc16 = computeCrc16Ccitt((const uint8_t*)&cfg, offsetof(MobilConfig, crc16));
  EEPROM.put(0, cfg);
  EEPROM.write(EEPROM_ANTIBEGAL_OFFSET, EEPROM_ANTIBEGAL_MAGIC);
  EEPROM.write(EEPROM_ANTIBEGAL_OFFSET + 1, antiBegalAktif ? 1 : 0);
  EEPROM.write(EEPROM_VIB_LEVEL_OFFSET, EEPROM_VIB_LEVEL_MAGIC);
  EEPROM.write(EEPROM_VIB_LEVEL_OFFSET + 1, vibSensitivityLevel);
  EEPROM.write(EEPROM_RF_NOPHONE_OFFSET, EEPROM_RF_NOPHONE_MAGIC);
  EEPROM.write(EEPROM_RF_NOPHONE_OFFSET + 1, rfAllowNoPhone ? 1 : 0);
  EEPROM.write(EEPROM_EMERG_PIN_OFFSET, EEPROM_EMERG_PIN_MAGIC);
  EEPROM.write(EEPROM_EMERG_PIN_OFFSET + 1, emergencyPinEnabled ? 1 : 0);
  for (uint8_t i = 0; i < 4; i++) {
    EEPROM.write(EEPROM_EMERG_PIN_OFFSET + 2 + i, (uint8_t)(emergencyPin[i] ^ emergPinMaskByte(i)));
  }
  EEPROM.commit();
  eepromDirty = false;
}

void saveConfig() {
  cfg.magic = EEPROM_MAGIC;
  eepromDirty = true;
  eepromDirtySinceMs = millis();
}

void loadConfig() {
  carNvsReady = carPrefs.begin("autora_ccfg", false);
  if (carNvsReady) {
    deviceBootCount = carPrefs.getULong("boot", 0UL) + 1UL;
    carPrefs.putULong("boot", deviceBootCount);
  }

  bool loadedFromNvs = false;
  bool usedBefore = false;
  if (carNvsReady &&
      carPrefs.getUChar("v", 0) == 1 &&
      carPrefs.getBytesLength("cfg") == sizeof(MobilConfig) &&
      carPrefs.getBytes("cfg", &cfg, sizeof(MobilConfig)) == sizeof(MobilConfig)) {
    uint16_t expectedCrc = computeCrc16Ccitt((const uint8_t*)&cfg, offsetof(MobilConfig, crc16));
    if (cfg.magic == EEPROM_MAGIC && cfg.crc16 == expectedCrc) {
      loadedFromNvs = true;
      usedBefore = true;
      antiBegalAktif = (carPrefs.getUChar("ab", 1) != 0);
      uint8_t lv = carPrefs.getUChar("vib", 2);
      vibSensitivityLevel = (lv >= 1 && lv <= 3) ? lv : 2;
      rfAllowNoPhone = (carPrefs.getUChar("rfnp", 0) == 1);
      bool pinEn = (carPrefs.getUChar("epen", 0) == 1);
      uint8_t obf[4] = {0, 0, 0, 0};
      bool valid = pinEn && (carPrefs.getBytesLength("epin") == sizeof(obf)) &&
                   (carPrefs.getBytes("epin", obf, sizeof(obf)) == sizeof(obf));
      if (valid) {
        for (uint8_t i = 0; i < 4; i++) {
          uint8_t d = (uint8_t)(obf[i] ^ emergPinMaskByte(i));
          if (d < 1 || d > 5) {
            valid = false;
            break;
          }
          emergencyPin[i] = d;
        }
      }
      if (valid) {
        emergencyPinEnabled = true;
      } else {
        emergencyPinEnabled = false;
        memset(emergencyPin, 0, sizeof(emergencyPin));
      }
    }
  }

  if (!loadedFromNvs) {
    EEPROM.begin(512);
    EEPROM.get(0, cfg);
    uint16_t expectedCrc = computeCrc16Ccitt((const uint8_t*)&cfg, offsetof(MobilConfig, crc16));
    bool hadExistingMagic = (cfg.magic == EEPROM_MAGIC);
    usedBefore = hadExistingMagic;
    if (cfg.magic != EEPROM_MAGIC || cfg.crc16 != expectedCrc) {
      memset(&cfg, 0, sizeof(cfg));
      cfg.magic = EEPROM_MAGIC;
      if (strlen(DEFAULT_STA_SSID) > 0) {
        strncpy(cfg.ssid, DEFAULT_STA_SSID, sizeof(cfg.ssid) - 1);
        strncpy(cfg.pass, DEFAULT_STA_PASS, sizeof(cfg.pass) - 1);
        cfg.wifiProvisioned = true;
      }
      if (strlen(DEFAULT_SERIAL) >= 6) {
        strncpy(cfg.deviceSerial, DEFAULT_SERIAL, sizeof(cfg.deviceSerial) - 1);
      } else {
        generateFactorySerial(cfg.deviceSerial, sizeof(cfg.deviceSerial));
      }
      // Fail-secure: unit yang sudah pernah terpakai namun CRC korup otomatis terkunci Mode Aman
      cfg.modeAman      = hadExistingMagic;
      cfg.modeSilent    = false;
      cfg.remoteRFAktif = true;
      cfg.autoLockRem   = true;
      cfg.modeProximity = false;
      cfg.rssiBuka      = JARAK_DEKAT_BUKA;
      cfg.rssiKunci     = JARAK_DEKAT_KUNCI;
      cfg.durasiCrankMs = 1200;
      cfg.durasiEcuMs   = 3500;
      cfg.rfKunci       = DEFAULT_RF_KUNCI;
      cfg.rfBuka        = DEFAULT_RF_BUKA;
      cfg.rfMesin       = DEFAULT_RF_MESIN;
      cfg.rfModeAman    = DEFAULT_RF_MODE_AMAN;
      // Field legacy EEPROM dipertahankan demi kompatibilitas struct (GPIO20=IMMO_CUT, GPIO21=IGN_SENSE)
      memset(cfg.cadangan, 0, sizeof(cfg.cadangan));
      antiBegalAktif     = true;
      vibSensitivityLevel = 2;
      rfAllowNoPhone      = false;
      emergencyPinEnabled = false;
      memset(emergencyPin, 0, sizeof(emergencyPin));
      eepromDirty         = true;
      flushConfigNow();
    } else {
      if (EEPROM.read(EEPROM_ANTIBEGAL_OFFSET) == EEPROM_ANTIBEGAL_MAGIC) {
        antiBegalAktif = (EEPROM.read(EEPROM_ANTIBEGAL_OFFSET + 1) != 0);
      } else {
        antiBegalAktif = true;
      }
      if (EEPROM.read(EEPROM_VIB_LEVEL_OFFSET) == EEPROM_VIB_LEVEL_MAGIC) {
        uint8_t lv = EEPROM.read(EEPROM_VIB_LEVEL_OFFSET + 1);
        vibSensitivityLevel = (lv >= 1 && lv <= 3) ? lv : 2;
      } else {
        vibSensitivityLevel = 2;
      }
      if (EEPROM.read(EEPROM_RF_NOPHONE_OFFSET) == EEPROM_RF_NOPHONE_MAGIC) {
        uint8_t v = EEPROM.read(EEPROM_RF_NOPHONE_OFFSET + 1);
        rfAllowNoPhone = (v == 1);
      } else {
        rfAllowNoPhone = false;
      }
      uint8_t pinMagic = EEPROM.read(EEPROM_EMERG_PIN_OFFSET);
      if (pinMagic == EEPROM_EMERG_PIN_MAGIC || pinMagic == EEPROM_EMERG_PIN_MAGIC_LEGACY) {
        bool isLegacy = (pinMagic == EEPROM_EMERG_PIN_MAGIC_LEGACY);
        bool enabled = (EEPROM.read(EEPROM_EMERG_PIN_OFFSET + 1) == 1);
        bool valid = enabled;
        for (uint8_t i = 0; i < 4; i++) {
          uint8_t raw = EEPROM.read(EEPROM_EMERG_PIN_OFFSET + 2 + i);
          uint8_t d = isLegacy ? raw : (uint8_t)(raw ^ emergPinMaskByte(i));
          if (d < 1 || d > 5) valid = false;
          emergencyPin[i] = d;
        }
        if (valid) {
          emergencyPinEnabled = true;
          if (isLegacy && !carNvsReady) {
            // Auto-migrate legacy plaintext PIN to obfuscated format on next flush
            eepromDirty = true;
            eepromDirtySinceMs = millis();
          }
        } else {
          emergencyPinEnabled = false;
          memset(emergencyPin, 0, sizeof(emergencyPin));
        }
      } else {
        emergencyPinEnabled = false;
        memset(emergencyPin, 0, sizeof(emergencyPin));
      }
      if (carNvsReady) {
        writeCarAllToNvs();
        eepromDirty = false;
        EEPROM.end();
        SARAMA_LOGLN(F("[NVS] Konfigurasi mobil dimigrasikan dari EEPROM ke NVS atomic."));
      }
    }
  }
  // Unit lama (belum punya catatan ini) dianggap sudah punya pemilik; unit pabrik baru belum
  if (carNvsReady) {
    remoteStartAllowed = (carPrefs.getUChar("rsok", 1) == 1);
    vibSensorOn     = (carPrefs.getUChar("vibon", 1) == 1);
    alarmRemAktif   = (carPrefs.getUChar("arem", 0) == 1);
    ownerPaired     = (carPrefs.getUChar("own", usedBefore ? 1 : 0) == 1);
    hijackPersisted = (carPrefs.getUChar("hjp", 0) == 1);
    bukaRemTanganAktif = (carPrefs.getUChar("bukart", 0) == 1);
    accTahanAktif      = (carPrefs.getUChar("accth", 0) == 1);
    batasStartLuarAktif = (carPrefs.getUChar("batasl", 1) == 1);
    const uint16_t srv = carPrefs.getUShort("srvint", 0);
    servisIntervalJam  = (srv <= SERVIS_INTERVAL_MAKS_JAM) ? srv : 0;
    const int16_t boff = carPrefs.getShort("boff", 0);
    batOffsetMv        = (boff >= BATTERY_OFFSET_MV_MIN && boff <= BATTERY_OFFSET_MV_MAX) ? boff : 0;
    detikMesin         = carPrefs.getULong("jam", 0UL);
    detikMesinServis   = carPrefs.getULong("srvjam", 0UL);
    if (detikMesinServis > detikMesin) detikMesinServis = detikMesin;
    pinFailTotal    = carPrefs.getUChar("epf", 0);
    const uint8_t cut = carPrefs.getUChar("cut", 0);
    cutoffBegalSec  = validCutoffSec(cut) ? cut : 0;
    persistGuardState();
  }
  // Pasca cabut-pasang aki: jika Mode Aman aktif di EEPROM/NVS, pastikan status terkunci & alarm pintu/getar langsung siaga
  if (cfg.modeAman) {
    pintuTerkunci      = true;
  }
}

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
  float adcV  = avgMv / 1000.0f;
  if (adcV < 0.05f) return 0.0f;
  const float v = (adcV * BATTERY_DIVIDER_RATIO) + BATTERY_DIODE_DROP_V + ((float)batOffsetMv / 1000.0f);
  return v < 0.0f ? 0.0f : v;
}

float readInternalTempC() {
  float t = temperatureRead();
  if (!isfinite(t) || t < -40.0f || t > 150.0f) return 0.0f;
  return t;
}
