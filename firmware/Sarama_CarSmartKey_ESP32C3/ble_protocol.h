#pragma once
#include <Arduino.h>
#include <NimBLEDevice.h>
#include "config.h"
#include "crypto_auth.h"
#include "state_globals.h"
#include "car_storage.h"
#include "car_actions.h"

void sendBleRawText(const char* text, size_t len) {
  if (!carBleStatusChar || !text || len == 0) return;

  const size_t chunkMax = 240U;
  size_t offset = 0;
  while (offset < len) {
    bool connected = false;
    portENTER_CRITICAL(&bleMux);
    connected = bleClientConnected;
    portEXIT_CRITICAL(&bleMux);
    if (!connected) return;

    size_t chunkLen = len - offset;
    if (chunkLen > chunkMax) chunkLen = chunkMax;
    carBleStatusChar->setValue(reinterpret_cast<const uint8_t*>(text + offset), chunkLen);
    for (uint8_t tries = 0; !carBleStatusChar->notify() && tries < 4; tries++) delay(5); // Antrean radio penuh: jangan biarkan potongan status hilang
    offset += chunkLen;
    if (offset < len) {
      delay(5);
    }
  }
}

void sendBleChallenge() {
  char nonceCopy[33];
  generateRandomNonceHex(nonceCopy);
  bool connected = false;
  portENTER_CRITICAL(&bleMux);
  connected = bleClientConnected;
  if (connected) {
    memcpy(bleClientNonce, nonceCopy, sizeof(bleClientNonce));
  }
  portEXIT_CRITICAL(&bleMux);
  if (!connected) return;
  char buf[140];
  int len = snprintf(buf, sizeof(buf), "{\"type\":\"challenge\",\"vehicleType\":\"" VEHICLE_TYPE "\",\"alg\":\"hmac-sha256\",\"nonce\":\"%s\"}", nonceCopy);
  if (len > 0 && len < (int)sizeof(buf)) sendBleRawText(buf, (size_t)len);
}

static bool bleDisconnectStopStarter = false;
static unsigned long bleConnectedAtMs = 0;
static bool          bleAdvEcoMode     = false;
static unsigned long bleLastActivityMs = 0;

static void applyCarBleAdvertisingInterval(bool eco) {
  NimBLEAdvertising* adv = NimBLEDevice::getAdvertising();
  if (adv == nullptr) return;
  if (adv->isAdvertising()) {
    adv->stop();
  }
  adv->setMinInterval(eco ? BLE_ADV_MIN_ECO : BLE_ADV_MIN_ACTIVE);
  adv->setMaxInterval(eco ? BLE_ADV_MAX_ECO : BLE_ADV_MAX_ACTIVE);
  adv->start();
  bleAdvEcoMode = eco;
}

class CarBleServerCallbacks : public NimBLEServerCallbacks {
  void onConnect(NimBLEServer* pServer, NimBLEConnInfo& connInfo) override {
    portENTER_CRITICAL(&bleMux);
    if (bleClientConnected && bleConnHandle != 0xFFFF && bleConnHandle != connInfo.getConnHandle()) {
      portEXIT_CRITICAL(&bleMux);
      pServer->disconnect(connInfo.getConnHandle());
      return;
    }
    bleClientConnected = true;
    bleClientAuthed = !REQUIRE_SERIAL_LOCK;
    bleConnHandle = connInfo.getConnHandle();
    bleClientNonce[0] = '\0';
    blePendingChallenge = true;
    bleCmdHead = 0;
    bleCmdTail = 0;
    bleCmdCount = 0;
    unsigned long nowMs = millis();
    bleConnectedAtMs = (nowMs == 0) ? 1UL : nowMs;
    if (!REQUIRE_SERIAL_LOCK) {
      bleDisconnectAutoLockArmed = false;
    }
    bleDisconnectStopStarter = false;
    portEXIT_CRITICAL(&bleMux);
  }
  void onDisconnect(NimBLEServer* pServer, NimBLEConnInfo& connInfo, int reason) override {
    (void)pServer; (void)reason;
    portENTER_CRITICAL(&bleMux);
    if (bleConnHandle != 0xFFFF && connInfo.getConnHandle() != bleConnHandle) {
      portEXIT_CRITICAL(&bleMux);
      return; // Koneksi lain yang ditolak, sesi pemilik tetap utuh
    }
    bool wasAuthed = bleClientAuthed;
    bleClientConnected = false;
    bleClientAuthed = false;
    bleConnHandle = 0xFFFF;
    bleLastRssi = -127;
    bleClientNonce[0] = '\0';
    blePendingChallenge = false;
    bleCmdHead = 0;
    bleCmdTail = 0;
    bleCmdCount = 0;
    if (wasAuthed) {
      bleDisconnectAutoLockArmed = true;
      bleDisconnectStopStarter = true;
      bleDisconnectedAtMs = millis();
    }
    bleLastActivityMs = millis();
    portEXIT_CRITICAL(&bleMux);
    NimBLEDevice::startAdvertising();
  }
};

static bool isCarBleSafetyCriticalCmd(const std::string& raw) {
  std::string lower = raw;
  for (size_t i = 0; i < lower.size(); i++) {
    if (lower[i] >= 'A' && lower[i] <= 'Z') lower[i] = (char)(lower[i] + 32);
  }
  return (lower.find("lepas") != std::string::npos) ||
         (lower.find("kontak/off") != std::string::npos) ||
         (lower.find("mesin/stop") != std::string::npos) ||
         (lower.find("keamanan/aman") != std::string::npos);
}

class CarBleCmdCallbacks : public NimBLECharacteristicCallbacks {
  void onWrite(NimBLECharacteristic* pChar, NimBLEConnInfo& connInfo) override {
    if (connInfo.getConnHandle() != bleConnHandle) return;
    std::string val = pChar->getValue();
    if (val.empty() || val.size() >= sizeof(bleCmdQueue[0])) return;
    bool safetyCritical = isCarBleSafetyCriticalCmd(val);
    portENTER_CRITICAL(&bleMux);
    if (bleCmdCount < CAR_BLE_CMD_QUEUE_SIZE) {
      memcpy(bleCmdQueue[bleCmdTail], val.data(), val.size());
      bleCmdQueue[bleCmdTail][val.size()] = '\0';
      bleCmdTail = (uint8_t)((bleCmdTail + 1U) % CAR_BLE_CMD_QUEUE_SIZE);
      bleCmdCount++;
    } else if (safetyCritical) {
      bleCmdHead = (uint8_t)((bleCmdHead + 1U) % CAR_BLE_CMD_QUEUE_SIZE);
      memcpy(bleCmdQueue[bleCmdTail], val.data(), val.size());
      bleCmdQueue[bleCmdTail][val.size()] = '\0';
      bleCmdTail = (uint8_t)((bleCmdTail + 1U) % CAR_BLE_CMD_QUEUE_SIZE);
      bleDisconnectStopStarter = true;
    }
    portEXIT_CRITICAL(&bleMux);
  }
};

void startBleService() {
  char bleName[24];
  snprintf(bleName, sizeof(bleName), "%s%04X", BLE_NAME_PREFIX, (unsigned int)(getDeviceChipId32() & 0xFFFFU));
  NimBLEDevice::init(bleName);
  NimBLEDevice::setPower(9);
  NimBLEDevice::setMTU(512);
  NimBLEDevice::setSecurityIOCap(BLE_HS_IO_NO_INPUT_OUTPUT);
  NimBLEDevice::setSecurityAuth(true, false, true); // Bonding + LE Secure Connections (Just-Works tanpa MITM; HMAC aplikasi aktif)

  carBleServer = NimBLEDevice::createServer();
  carBleServer->setCallbacks(new CarBleServerCallbacks());

  NimBLEService* svc = carBleServer->createService(CAR_BLE_SERVICE_UUID);
  NimBLECharacteristic* cmdChar = svc->createCharacteristic(
    CAR_BLE_CMD_CHAR_UUID,
    NIMBLE_PROPERTY::WRITE | NIMBLE_PROPERTY::WRITE_ENC
  );
  cmdChar->setCallbacks(new CarBleCmdCallbacks());

  carBleStatusChar = svc->createCharacteristic(
    CAR_BLE_STATUS_CHAR_UUID,
    NIMBLE_PROPERTY::READ | NIMBLE_PROPERTY::READ_ENC | NIMBLE_PROPERTY::NOTIFY
  );
  svc->start();

  NimBLEAdvertising* adv = NimBLEDevice::getAdvertising();
  adv->addServiceUUID(CAR_BLE_SERVICE_UUID);
  adv->setName(bleName);
  adv->setMinInterval(BLE_ADV_MIN_ACTIVE); // 100 ms (0.625 ms * 160) — koneksi cepat namun hemat aki mobil
  adv->setMaxInterval(BLE_ADV_MAX_ACTIVE); // 200 ms (0.625 ms * 320)
  adv->start();

  SARAMA_LOG(F("[BLE 5.0] Aktif sebagai: "));
  SARAMA_LOGLN(bleName);
}

void updateBleService(unsigned long now) {
  bool needChallenge = false;
  bool needNotify = false;
  bool needStopStarter = false;

  portENTER_CRITICAL(&bleMux);
  if (blePendingChallenge) { needChallenge = true; blePendingChallenge = false; }
  if (bleStatusNotifyPending) { needNotify = true; bleStatusNotifyPending = false; }
  if (bleDisconnectStopStarter) { needStopStarter = true; bleDisconnectStopStarter = false; }
  portEXIT_CRITICAL(&bleMux);

  if (needStopStarter && startState == START_CRANKING && manualCrankActive) {
    SARAMA_LOGLN(F("[BLE] Koneksi putus saat starter aktif -> hentikan starter segera."));
    aksiLepasStarter();
  }
  if (needChallenge) sendBleChallenge();

  for (uint8_t processed = 0; processed < CAR_BLE_CMD_QUEUE_SIZE; processed++) {
    char incoming[168] = {0};
    portENTER_CRITICAL(&bleMux);
    if (bleCmdCount > 0) {
      strncpy(incoming, bleCmdQueue[bleCmdHead], sizeof(incoming) - 1);
      incoming[sizeof(incoming) - 1] = '\0';
      bleCmdQueue[bleCmdHead][0] = '\0';
      bleCmdHead = (uint8_t)((bleCmdHead + 1U) % CAR_BLE_CMD_QUEUE_SIZE);
      bleCmdCount--;
    }
    portEXIT_CRITICAL(&bleMux);
    if (incoming[0] == '\0') break;

    String cmd(incoming);
    cmd.trim();
    if (isBleAuthLocked(now)) {
      const char* err = "{\"type\":\"error\",\"code\":\"RATE_LIMITED\",\"message\":\"Tunggu 20 detik.\"}";
      sendBleRawText(err, strlen(err));
    } else if (cmd.equalsIgnoreCase("challenge") || cmd.equalsIgnoreCase("hello")) {
      sendBleChallenge();
    } else if (startsWithIgnoreCase(cmd, "auth:")) {
      String token = cmd.substring(5);
      token.trim();
      char nonceSnap[33];
      bool stillConnected = false;
      portENTER_CRITICAL(&bleMux);
      stillConnected = bleClientConnected;
      memcpy(nonceSnap, bleClientNonce, sizeof(nonceSnap));
      portEXIT_CRITICAL(&bleMux);

      char expectedHex[65];
      computeHmacSha256Hex(cfg.deviceSerial, nonceSnap, expectedHex);
      if (stillConnected && nonceSnap[0] != '\0' && token.length() == 64 && constantTimeEqualsHex(token.c_str(), expectedHex, 64)) {
        resetBleAuthFailures();
        portENTER_CRITICAL(&bleMux);
        if (bleClientConnected) {
          bleClientAuthed = true;
          bleClientNonce[0] = '\0';
          bleDisconnectAutoLockArmed = false;
          bleDisconnectedAtMs = 0;
        }
        portEXIT_CRITICAL(&bleMux);
        needNotify = true;
      } else {
        recordBleAuthFailure(now);
        uint16_t failHandle = 0xFFFF;
        portENTER_CRITICAL(&bleMux);
        bleClientAuthed = false;
        bleClientNonce[0] = '\0';
        failHandle = bleConnHandle;
        portEXIT_CRITICAL(&bleMux);
        const char* err = "{\"type\":\"error\",\"code\":\"UNAUTHORIZED\",\"message\":\"Verifikasi BLE gagal.\"}";
        sendBleRawText(err, strlen(err));
        if (carBleServer != nullptr && failHandle != 0xFFFF) {
          carBleServer->disconnect(failHandle);
        }
      }
    } else {
      bool isAuthedNow = false;
      portENTER_CRITICAL(&bleMux);
      isAuthedNow = bleClientConnected && bleClientAuthed;
      portEXIT_CRITICAL(&bleMux);
      if (isAuthedNow) {
        String baseCmd = cmd;
        char bleAckBuf[28] = {0};
        int sepIdx = baseCmd.indexOf('|');
        if (sepIdx >= 0) {
          String rawAck = baseCmd.substring(sepIdx + 1);
          rawAck.trim();
          size_t ai = 0;
          for (size_t k = 0; k < rawAck.length() && ai < (sizeof(bleAckBuf) - 1); k++) {
            char ch = rawAck[k];
            bool okCh = (ch >= '0' && ch <= '9') || (ch >= 'A' && ch <= 'Z') ||
                        (ch >= 'a' && ch <= 'z') || ch == '_' || ch == '-';
            if (okCh) bleAckBuf[ai++] = ch;
          }
          bleAckBuf[ai] = '\0';
          baseCmd = baseCmd.substring(0, sepIdx);
          baseCmd.trim();
        }
        if (baseCmd.equalsIgnoreCase("sistem/info")) {
          String hs = buildCarHandshakeJson();
          sendBleRawText(hs.c_str(), hs.length());
        } else if (baseCmd.equalsIgnoreCase("status") || baseCmd.equalsIgnoreCase("sistem/status")) {
          String st = buildStatusJson(bleAckBuf[0] != '\0' ? bleAckBuf : nullptr);
          sendBleRawText(st.c_str(), st.length());
          needNotify = false;
        } else {
          setStateSource("ble");
          CarCmdStatus cmdRes = eksekusiPerintah(baseCmd);
          if (cmdRes == CAR_CMD_STARTER_BUSY) {
            const char* err = "{\"type\":\"error\",\"code\":\"STARTER_BUSY\",\"message\":\"Tunggu proses starter selesai terlebih dahulu.\"}";
            sendBleRawText(err, strlen(err));
          } else if (cmdRes == CAR_CMD_REJECTED) {
            String rej = buildCarStartRejectedJson();
            sendBleRawText(rej.c_str(), rej.length());
          } else if (cmdRes == CAR_CMD_UNKNOWN) {
            const char* err = "{\"type\":\"error\",\"code\":\"UNKNOWN_CMD\",\"message\":\"Perintah tidak dikenali.\"}";
            sendBleRawText(err, strlen(err));
          } else if (bleAckBuf[0] != '\0') {
            String st = buildStatusJson(bleAckBuf);
            sendBleRawText(st.c_str(), st.length());
            needNotify = false;
            portENTER_CRITICAL(&bleMux);
            bleStatusNotifyPending = false;
            portEXIT_CRITICAL(&bleMux);
          }
        }
      } else {
        recordBleAuthFailure(now);
        const char* err = "{\"type\":\"error\",\"code\":\"AUTH_REQUIRED\",\"message\":\"Autentikasi BLE diperlukan.\"}";
        sendBleRawText(err, strlen(err));
      }
    }
  }

  bool canNotify = false;
  portENTER_CRITICAL(&bleMux);
  if (bleStatusNotifyPending) {
    needNotify = true;
    bleStatusNotifyPending = false;
  }
  canNotify = bleClientConnected && bleClientAuthed;
  portEXIT_CRITICAL(&bleMux);

  if (needNotify && canNotify) {
    String st = buildStatusJson();
    sendBleRawText(st.c_str(), st.length());
  }

  bool discArmed = false;
  bool bleAuthedNow = false;
  bool bleUnauthConnected = false;
  uint16_t unauthConnHandle = 0xFFFF;
  unsigned long connAt = 0;
  unsigned long discAt = 0;
  portENTER_CRITICAL(&bleMux);
  discArmed = bleDisconnectAutoLockArmed;
  bleAuthedNow = bleClientConnected && bleClientAuthed;
  bleUnauthConnected = bleClientConnected && !bleClientAuthed && REQUIRE_SERIAL_LOCK;
  unauthConnHandle = bleConnHandle;
  connAt = bleConnectedAtMs;
  discAt = bleDisconnectedAtMs;
  portEXIT_CRITICAL(&bleMux);

  if (bleUnauthConnected && connAt != 0 && elapsedSince(now, connAt) >= 6000UL && carBleServer != nullptr && unauthConnHandle != 0xFFFF) {
    const char* err = "{\"type\":\"error\",\"code\":\"AUTH_TIMEOUT\",\"message\":\"Waktu verifikasi BLE habis.\"}";
    sendBleRawText(err, strlen(err));
    carBleServer->disconnect(unauthConnHandle);
  }

  if (discArmed) {
    if (bleAuthedNow || !cfg.modeProximity || cfg.modeAman || kontakHidup || mesinHidup || startState != START_IDLE || bengkelModeActive || WiFi.status() == WL_CONNECTED) {
      portENTER_CRITICAL(&bleMux);
      bleDisconnectAutoLockArmed = false;
      portEXIT_CRITICAL(&bleMux);
    } else if (elapsedSince(now, discAt) >= 5000UL) {
      if (digitalRead(PIN_SENSOR) != LOW) {
        portENTER_CRITICAL(&bleMux);
        bleDisconnectAutoLockArmed = false;
        portEXIT_CRITICAL(&bleMux);
        setModeAman(true);
        aksiKunciPintu(true);
        SARAMA_LOGLN(F("[BLE PROX] BLE terputus 5 dtk -> Auto-Lock & Mode Aman Aktif!"));
      }
    }
  }

  bool bleConnectedSnap = false;
  portENTER_CRITICAL(&bleMux);
  bleConnectedSnap = bleClientConnected;
  portEXIT_CRITICAL(&bleMux);
  if (bleLastActivityMs == 0) {
    bleLastActivityMs = now;
  }
  const bool carVehicleActive = bleConnectedSnap || kontakHidup || mesinHidup || (startState != START_IDLE) ||
                                alarmPintuAktif || alarmRemAktif || inSetupApMode || (rfLearnSlot != RF_LEARN_NONE);
  if (carVehicleActive) {
    bleLastActivityMs = now;
    if (bleAdvEcoMode && !bleConnectedSnap) {
      applyCarBleAdvertisingInterval(false);
    }
  } else if (!bleConnectedSnap && !bleAdvEcoMode && elapsedSince(now, bleLastActivityMs) >= BLE_ADV_ECO_IDLE_MS) {
    applyCarBleAdvertisingInterval(true);
  }

  static unsigned long lastBleRssiMs = 0;
  static uint8_t nearTicks = 0, awayTicks = 0;
  bool rssiReady = false;
  uint16_t connHandleSnap = 0xFFFF;
  portENTER_CRITICAL(&bleMux);
  rssiReady = bleClientConnected && bleClientAuthed && (bleConnHandle != 0xFFFF);
  connHandleSnap = bleConnHandle;
  portEXIT_CRITICAL(&bleMux);
  if (!rssiReady) {
    bleRssiSamples = 0;
    nearTicks = awayTicks = 0;
    return;
  }
  const bool proximityActive = cfg.modeProximity && !kontakHidup && !mesinHidup && startState == START_IDLE && !bengkelModeActive;
  if (!proximityActive) {
    nearTicks = awayTicks = 0;
  }
  if (elapsedSince(now, lastBleRssiMs) >= 1000UL) {
    lastBleRssiMs = now;
    int8_t rssi = -127;
    if (ble_gap_conn_rssi(connHandleSnap, &rssi) == 0 && rssi < 0 && rssi > -120) {
      bleLastRssi = rssi;
      bleRssiAvg = (bleRssiSamples == 0) ? (float)rssi : (bleRssiAvg * 0.6f + (float)rssi * 0.4f);
      if (bleRssiSamples < 255) bleRssiSamples++;
      if (proximityActive) {
        const int8_t bleUnlockRssi = (cfg.rssiBuka < -30 && cfg.rssiBuka > -92)
                                       ? (int8_t)(cfg.rssiBuka - 3)
                                       : BLE_PROXIMITY_UNLOCK_RSSI;
        const int8_t bleLockRssi   = (cfg.rssiKunci < cfg.rssiBuka && cfg.rssiKunci > -100)
                                       ? (int8_t)(cfg.rssiKunci - 3)
                                       : BLE_PROXIMITY_LOCK_RSSI;
        if (pintuTerkunci && autoLockedByAway && rssi >= bleUnlockRssi) {
          awayTicks = 0;
          if (++nearTicks >= 2) {
            nearTicks = 0;
            setModeAman(false);
            aksiBukaPintu();
          }
        } else if (!pintuTerkunci && rssi <= bleLockRssi) {
          nearTicks = 0;
          if (digitalRead(PIN_SENSOR) == LOW) {
            awayTicks = 0; // Tunda auto-lock selama pintu masih terbuka
          } else if (++awayTicks >= 3) {
            awayTicks = 0;
            setModeAman(true);
            aksiKunciPintu(true);
          }
        } else {
          nearTicks = awayTicks = 0;
        }
      }
    }
  }
}
