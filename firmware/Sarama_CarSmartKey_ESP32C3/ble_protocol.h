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
  char buf[200];
  int len = snprintf(
    buf,
    sizeof(buf),
    "{\"type\":\"challenge\",\"vehicleType\":\"" VEHICLE_TYPE "\",\"alg\":\"hmac-sha256\",\"nonce\":\"%s\",\"phoneLock\":%s,\"phonePairMode\":%u,\"cmdSig\":true}",
    nonceCopy,
    phoneLockActive() ? "true" : "false",
    (unsigned int)phoneActivePairMode(millis())
  );
  if (len > 0 && len < (int)sizeof(buf)) sendBleRawText(buf, (size_t)len);
}

static bool bleDisconnectStopStarter = false;
static unsigned long bleConnectedAtMs = 0;
static uint8_t       bleAdvPowerLevel  = 0; // 0=aktif 100-200ms, 1=eco 200-300ms (>=15 mnt), 2=sleep 400-600ms (>=2 jam), 3=deep 800-1200ms (>=24 jam)
static unsigned long bleLastActivityMs = 0;

static void applyCarBleAdvertisingInterval(uint8_t level) {
  NimBLEAdvertising* adv = NimBLEDevice::getAdvertising();
  if (adv == nullptr) return;
  if (adv->isAdvertising()) {
    adv->stop();
  }
  uint16_t minInt = (level >= 3) ? BLE_ADV_MIN_DEEP : ((level == 2) ? BLE_ADV_MIN_SLEEP : ((level == 1) ? BLE_ADV_MIN_ECO : BLE_ADV_MIN_ACTIVE));
  uint16_t maxInt = (level >= 3) ? BLE_ADV_MAX_DEEP : ((level == 2) ? BLE_ADV_MAX_SLEEP : ((level == 1) ? BLE_ADV_MAX_ECO : BLE_ADV_MAX_ACTIVE));
  adv->setMinInterval(minInt);
  adv->setMaxInterval(maxInt);
  adv->start();
  bleAdvPowerLevel = level;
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
    bleClientPhoneSlot = 0;
    bleConnHandle = connInfo.getConnHandle();
    bleClientNonce[0] = '\0';
    bleClientSessionKey[0] = '\0';
    bleClientCmdSeq = 0;
    blePendingChallenge = true;
    bleCmdHead = 0;
    bleCmdTail = 0;
    bleCmdCount = 0;
    unsigned long nowMs = millis();
    bleConnectedAtMs = (nowMs == 0) ? 1UL : nowMs;
    if (!REQUIRE_SERIAL_LOCK) {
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
    bleClientPhoneSlot = 0;
    bleConnHandle = 0xFFFF;
    bleLastRssi = -127;
    bleClientNonce[0] = '\0';
    bleClientSessionKey[0] = '\0';
    bleClientCmdSeq = 0;
    blePendingChallenge = false;
    bleCmdHead = 0;
    bleCmdTail = 0;
    bleCmdCount = 0;
    if (wasAuthed) {
      bleDisconnectStopStarter = true;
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
    char incoming[224] = {0};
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
    if (isAuthLocked(AUTH_PEER_BLE, now) && !startsWithIgnoreCase(cmd, "auth2:")) {
      const char* err = "{\"type\":\"error\",\"code\":\"RATE_LIMITED\",\"message\":\"Tunggu 20 detik.\"}";
      sendBleRawText(err, strlen(err));
    } else if (cmd.equalsIgnoreCase("challenge") || cmd.equalsIgnoreCase("hello")) {
      sendBleChallenge();
    } else if (startsWithIgnoreCase(cmd, "auth2:")) {
      String arg = cmd.substring(6);
      arg.trim();
      char nonceSnap[33];
      bool stillConnected = false;
      portENTER_CRITICAL(&bleMux);
      stillConnected = bleClientConnected;
      memcpy(nonceSnap, bleClientNonce, sizeof(nonceSnap));
      portEXIT_CRITICAL(&bleMux);

      uint8_t slot = 0;
      const bool sah = stillConnected && phoneVerifyAuth2(cfg.deviceSerial, nonceSnap, arg.c_str(), slot);
      if (sah) {
        resetAuthFailures(AUTH_PEER_BLE);
        char skBuf[31] = {0};
        if (REQUIRE_SERIAL_LOCK) sessionDeriveKey(cfg.deviceSerial, slot, nonceSnap, skBuf);
        portENTER_CRITICAL(&bleMux);
        if (bleClientConnected) {
          bleClientAuthed = true;
          bleClientPhoneSlot = slot;
          bleClientNonce[0] = '\0';
          memcpy(bleClientSessionKey, skBuf, sizeof(bleClientSessionKey));
          bleClientCmdSeq = 0;
        }
        portEXIT_CRITICAL(&bleMux);
        memset(skBuf, 0, sizeof(skBuf));
        needNotify = true;
      } else {
        recordAuthFailure(AUTH_PEER_BLE, now);
        uint16_t failHandle = 0xFFFF;
        portENTER_CRITICAL(&bleMux);
        bleClientAuthed = false;
        bleClientPhoneSlot = 0;
        bleClientNonce[0] = '\0';
        bleClientSessionKey[0] = '\0';
        bleClientCmdSeq = 0;
        failHandle = bleConnHandle;
        portEXIT_CRITICAL(&bleMux);
        const char* err = phoneLockActive()
          ? "{\"type\":\"error\",\"code\":\"PHONE_LOCKED\",\"message\":\"Kendaraan terkunci ke ponsel terdaftar. Izinkan ponsel baru dari Ponsel Utama atau buka pakai PIN Darurat.\"}"
          : "{\"type\":\"error\",\"code\":\"UNAUTHORIZED\",\"message\":\"Verifikasi BLE gagal.\"}";
        sendBleRawText(err, strlen(err));
        if (carBleServer != nullptr && failHandle != 0xFFFF) carBleServer->disconnect(failHandle);
      }
    } else if (startsWithIgnoreCase(cmd, "bind:")) {
      String arg = cmd.substring(5);
      arg.trim();
      char nonceSnap[33];
      bool stillConnected = false;
      portENTER_CRITICAL(&bleMux);
      stillConnected = bleClientConnected;
      memcpy(nonceSnap, bleClientNonce, sizeof(nonceSnap));
      portEXIT_CRITICAL(&bleMux);

      uint8_t slot = 0;
      const uint8_t bindRes = stillConnected ? phoneProcessBind(cfg.deviceSerial, nonceSnap, arg.c_str(), now, slot) : 2;
      if (bindRes == 0) {
        resetAuthFailures(AUTH_PEER_BLE);
        char skBuf[31] = {0};
        if (REQUIRE_SERIAL_LOCK) sessionDeriveKey(cfg.deviceSerial, slot, nonceSnap, skBuf);
        portENTER_CRITICAL(&bleMux);
        if (bleClientConnected) {
          bleClientAuthed = true;
          bleClientPhoneSlot = slot;
          bleClientNonce[0] = '\0';
          memcpy(bleClientSessionKey, skBuf, sizeof(bleClientSessionKey));
          bleClientCmdSeq = 0;
        }
        portEXIT_CRITICAL(&bleMux);
        memset(skBuf, 0, sizeof(skBuf));
        if (slot == 1) disconnectCarPhoneSlotClients(1, -1, true);
        char boundBuf[48];
        snprintf(boundBuf, sizeof(boundBuf), "{\"type\":\"phone_bound\",\"slot\":%u}", (unsigned int)slot);
        sendBleRawText(boundBuf, strlen(boundBuf));
        needNotify = true;
      } else {
        recordAuthFailure(AUTH_PEER_BLE, now);
        uint16_t failHandle = 0xFFFF;
        portENTER_CRITICAL(&bleMux);
        bleClientAuthed = false;
        bleClientPhoneSlot = 0;
        bleClientNonce[0] = '\0';
        bleClientSessionKey[0] = '\0';
        bleClientCmdSeq = 0;
        failHandle = bleConnHandle;
        portEXIT_CRITICAL(&bleMux);
        const char* err = (bindRes == 1)
          ? "{\"type\":\"error\",\"code\":\"PHONE_LOCKED\",\"message\":\"Kendaraan terkunci ke ponsel terdaftar. Izinkan ponsel baru dari Ponsel Utama atau buka pakai PIN Darurat.\"}"
          : "{\"type\":\"error\",\"code\":\"UNAUTHORIZED\",\"message\":\"Pendaftaran ponsel gagal. Periksa Kode Perangkat.\"}";
        sendBleRawText(err, strlen(err));
        if (carBleServer != nullptr && failHandle != 0xFFFF) carBleServer->disconnect(failHandle);
      }
    } else if (startsWithIgnoreCase(cmd, "auth:")) {
      String token = cmd.substring(5);
      token.trim();
      if (phoneLockActive()) {
        recordAuthFailure(AUTH_PEER_BLE, now);
        uint16_t failHandle = 0xFFFF;
        portENTER_CRITICAL(&bleMux);
        bleClientAuthed = false;
        bleClientPhoneSlot = 0;
        bleClientNonce[0] = '\0';
        bleClientSessionKey[0] = '\0';
        bleClientCmdSeq = 0;
        failHandle = bleConnHandle;
        portEXIT_CRITICAL(&bleMux);
        const char* err = "{\"type\":\"error\",\"code\":\"PHONE_LOCKED\",\"message\":\"Kendaraan terkunci ke ponsel terdaftar. Izinkan ponsel baru dari Ponsel Utama atau buka pakai PIN Darurat.\"}";
        sendBleRawText(err, strlen(err));
        if (carBleServer != nullptr && failHandle != 0xFFFF) carBleServer->disconnect(failHandle);
        continue;
      }
      char nonceSnap[33];
      bool stillConnected = false;
      portENTER_CRITICAL(&bleMux);
      stillConnected = bleClientConnected;
      memcpy(nonceSnap, bleClientNonce, sizeof(nonceSnap));
      portEXIT_CRITICAL(&bleMux);

      char expectedHex[65];
      computeHmacSha256HexUpperKey(cfg.deviceSerial, nonceSnap, expectedHex);
      if (stillConnected && nonceSnap[0] != '\0' && token.length() == 64 && constantTimeEqualsIgnoreCaseHex(token.c_str(), expectedHex, 64)) {
        resetAuthFailures(AUTH_PEER_BLE);
        char skBuf[31] = {0};
        if (REQUIRE_SERIAL_LOCK) sessionDeriveKey(cfg.deviceSerial, 0, nonceSnap, skBuf);
        portENTER_CRITICAL(&bleMux);
        if (bleClientConnected) {
          bleClientAuthed = true;
          bleClientNonce[0] = '\0';
          memcpy(bleClientSessionKey, skBuf, sizeof(bleClientSessionKey));
          bleClientCmdSeq = 0;
        }
        portEXIT_CRITICAL(&bleMux);
        memset(skBuf, 0, sizeof(skBuf));
        needNotify = true;
      } else {
        recordAuthFailure(AUTH_PEER_BLE, now);
        uint16_t failHandle = 0xFFFF;
        portENTER_CRITICAL(&bleMux);
        bleClientAuthed = false;
        bleClientNonce[0] = '\0';
        bleClientSessionKey[0] = '\0';
        bleClientCmdSeq = 0;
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
      char skSnap[31] = {0};
      uint32_t seqSnap = 0;
      portENTER_CRITICAL(&bleMux);
      isAuthedNow = bleClientConnected && bleClientAuthed;
      if (isAuthedNow) {
        memcpy(skSnap, bleClientSessionKey, sizeof(skSnap));
        seqSnap = bleClientCmdSeq;
      }
      portEXIT_CRITICAL(&bleMux);
      if (isAuthedNow) {
        String baseCmd = cmd;
        if (REQUIRE_SERIAL_LOCK) {
          const bool sigOk = sessionVerifyAndUnwrapCmd(skSnap, seqSnap, baseCmd);
          memset(skSnap, 0, sizeof(skSnap));
          if (!sigOk) {
            recordAuthFailure(AUTH_PEER_BLE, now);
            const char* err = "{\"type\":\"error\",\"code\":\"CMD_SIG_INVALID\",\"message\":\"Tanda tangan perintah tidak valid.\"}";
            sendBleRawText(err, strlen(err));
            continue;
          }
          portENTER_CRITICAL(&bleMux);
          bleClientCmdSeq = seqSnap;
          portEXIT_CRITICAL(&bleMux);
          baseCmd.trim();
        } else {
          memset(skSnap, 0, sizeof(skSnap));
        }
        const String ackId = pisahkanAckId(baseCmd);
        const char* bleAckBuf = ackId.length() > 0 ? ackId.c_str() : nullptr;
        if (baseCmd.equalsIgnoreCase("sistem/info")) {
          String hs = buildCarHandshakeJson();
          sendBleRawText(hs.c_str(), hs.length());
        } else if (baseCmd.equalsIgnoreCase("status") || baseCmd.equalsIgnoreCase("sistem/status")) {
          String st = buildStatusJson(bleAckBuf);
          sendBleRawText(st.c_str(), st.length());
          needNotify = false;
        } else {
          cmdCallerPhoneSlot = bleClientPhoneSlot;
          CarCmdStatus cmdRes = eksekusiPerintah(baseCmd, "ble");
          cmdCallerPhoneSlot = 0;
          if (cmdRes != CAR_CMD_OK) {
            String err = buildCarCmdErrorJson(cmdRes);
            sendBleRawText(err.c_str(), err.length());
          } else if (bleAckBuf != nullptr) {
            String st = buildStatusJson(bleAckBuf);
            sendBleRawText(st.c_str(), st.length());
            needNotify = false;
            portENTER_CRITICAL(&bleMux);
            bleStatusNotifyPending = false;
            portEXIT_CRITICAL(&bleMux);
          }
        }
      } else {
        recordAuthFailure(AUTH_PEER_BLE, now);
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

  bool bleUnauthConnected = false;
  uint16_t unauthConnHandle = 0xFFFF;
  unsigned long connAt = 0;
  portENTER_CRITICAL(&bleMux);
  bleUnauthConnected = bleClientConnected && !bleClientAuthed && REQUIRE_SERIAL_LOCK;
  unauthConnHandle = bleConnHandle;
  connAt = bleConnectedAtMs;
  portEXIT_CRITICAL(&bleMux);

  if (bleUnauthConnected && connAt != 0 && elapsedSince(now, connAt) >= 6000UL && carBleServer != nullptr && unauthConnHandle != 0xFFFF) {
    const char* err = "{\"type\":\"error\",\"code\":\"AUTH_TIMEOUT\",\"message\":\"Waktu verifikasi BLE habis.\"}";
    sendBleRawText(err, strlen(err));
    carBleServer->disconnect(unauthConnHandle);
  }

  bool bleConnectedSnap = false;
  portENTER_CRITICAL(&bleMux);
  bleConnectedSnap = bleClientConnected;
  portEXIT_CRITICAL(&bleMux);
  if (bleLastActivityMs == 0) {
    bleLastActivityMs = now;
  }
  const bool carVehicleActive = bleConnectedSnap || kontakHidup || mesinHidup || (startState != START_IDLE) ||
                                alarmPintuAktif || alarmRemBunyi || inSetupApMode || (rfLearnSlot != RF_LEARN_NONE);
  if (carVehicleActive) {
    bleLastActivityMs = now;
    if (bleAdvPowerLevel != 0 && !bleConnectedSnap) {
      applyCarBleAdvertisingInterval(0);
    }
  } else if (!bleConnectedSnap) {
    const unsigned long idleMs = elapsedSince(now, bleLastActivityMs);
    const uint8_t targetLevel = (idleMs >= BLE_ADV_DEEP_IDLE_MS) ? 3
      : ((idleMs >= BLE_ADV_SLEEP_IDLE_MS) ? 2
      : ((idleMs >= BLE_ADV_ECO_IDLE_MS) ? 1 : 0));
    if (targetLevel != bleAdvPowerLevel) {
      applyCarBleAdvertisingInterval(targetLevel);
    }
  }

  static unsigned long lastBleRssiMs = 0;
  static int8_t rssiBuf[3] = {-127, -127, -127};
  static uint8_t rssiBufIdx = 0;
  bool rssiReady = false;
  uint16_t connHandleSnap = 0xFFFF;
  portENTER_CRITICAL(&bleMux);
  rssiReady = bleClientConnected && bleClientAuthed && (bleConnHandle != 0xFFFF);
  connHandleSnap = bleConnHandle;
  portEXIT_CRITICAL(&bleMux);
  if (!rssiReady) {
    bleRssiSamples = 0;
    lastBleRssiMs = 0;
    rssiBuf[0] = rssiBuf[1] = rssiBuf[2] = -127;
    rssiBufIdx = 0;
    return;
  }
  if (lastBleRssiMs == 0 || elapsedSince(now, lastBleRssiMs) >= 250UL) {
    lastBleRssiMs = now;
    int8_t rssi = -127;
    if (ble_gap_conn_rssi(connHandleSnap, &rssi) == 0 && rssi < 0 && rssi > -120) {
      bleLastRssi = rssi;
      rssiBuf[rssiBufIdx] = rssi;
      rssiBufIdx = (uint8_t)((rssiBufIdx + 1U) % 3U);
      if (bleRssiSamples == 0) {
        bleRssiAvg = (float)rssi;
      } else if (bleRssiSamples == 1) {
        bleRssiAvg = bleRssiAvg * 0.50f + (float)rssi * 0.50f;
      } else {
        int8_t a = rssiBuf[0], b = rssiBuf[1], c = rssiBuf[2];
        if (a > b) { int8_t t = a; a = b; b = t; }
        if (b > c) { int8_t t = b; b = c; c = t; }
        if (a > b) { int8_t t = a; a = b; b = t; }
        bleRssiAvg = bleRssiAvg * 0.45f + (float)b * 0.55f;
      }
      if (bleRssiSamples < 255) bleRssiSamples++;
    }
  }
}
