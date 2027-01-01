#pragma once

// ============================================================================
// BLE 5.0 GATT SERVER (NimBLE-Arduino) — KONEKSI KEYLESS TANPA HOTSPOT HP
// Menggunakan Challenge-Response HMAC-SHA256 yang sama persis dengan WebSocket
// ============================================================================

#include <NimBLEDevice.h>

static NimBLEServer*         bikoraBleServer            = nullptr;
static NimBLECharacteristic* bikoraBleStatusChar        = nullptr;
static const uint8_t         BLE_CMD_QUEUE_SIZE         = 8;
static char                  bleCmdQueue[BLE_CMD_QUEUE_SIZE][224] = {{0}};
static uint8_t               bleCmdHead                 = 0;
static uint8_t               bleCmdTail                 = 0;
static uint8_t               bleCmdCount                = 0;
static bool                  blePendingChallenge        = false;
static bool                  bleDisconnectAutoLockArmed = false;
static bool                  bleAntiBegalArmed          = false;
static bool                  bleAntiBegalWarnPulse      = false;
static unsigned long         bleAntiBegalWarnLastMs     = 0;
static bool                  bleDisconnectStopStarter   = false;
static unsigned long         bleDisconnectedAtMs        = 0;
static portMUX_TYPE          bleMux                     = portMUX_INITIALIZER_UNLOCKED;

void notifyBleStatus(const char* ackId);

void disconnectBlePhoneSlotClient(uint8_t targetSlot) {
  uint16_t h = 0xFFFF;
  bool shouldKick = false;
  portENTER_CRITICAL(&bleMux);
  if (bleClientConnected && bleClientAuthed && bleClientPhoneSlot == targetSlot) {
    h = bleConnHandle;
    bleClientAuthed = false;
    bleClientPhoneSlot = 0;
    bleClientSessionKey[0] = '\0';
    bleClientCmdSeq = 0;
    shouldKick = true;
  }
  portEXIT_CRITICAL(&bleMux);
  if (!shouldKick) return;
  const char* err = "{\"type\":\"error\",\"code\":\"PHONE_LOCKED\",\"message\":\"Akses ponsel ini telah dicabut atau diganti.\"}";
  sendBleRawText(err, strlen(err));
  if (bikoraBleServer != nullptr && h != 0xFFFF) {
    bikoraBleServer->disconnect(h);
  }
}

static unsigned long bleConnectedAtMs = 0;
static uint8_t       bleAdvPowerLevel  = 0; // 0=aktif 100-200ms, 1=eco 200-300ms (>=15 mnt), 2=sleep 400-600ms (>=2 jam / hemat), 3=deep 800-1200ms (>=24 jam)
static unsigned long bleLastActivityMs = 0;

static void applyBleAdvertisingInterval(uint8_t level) {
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

class BikoraBleServerCallbacks : public NimBLEServerCallbacks {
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
      bleDisconnectAutoLockArmed = false;
      bleAntiBegalArmed = false;
      bleDisconnectedAtMs = 0;
    }
    bleDisconnectStopStarter = false;
    portEXIT_CRITICAL(&bleMux);
  }

  void onDisconnect(NimBLEServer* pServer, NimBLEConnInfo& connInfo, int reason) override {
    (void)pServer;
    (void)reason;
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
      bleDisconnectAutoLockArmed = true;
      bleAntiBegalArmed = true;
      bleDisconnectStopStarter = true;
      bleDisconnectedAtMs = millis();
    }
    bleLastActivityMs = millis();
    portEXIT_CRITICAL(&bleMux);
    NimBLEDevice::startAdvertising();
  }
};

static bool isBleSafetyCriticalCmd(const std::string& raw) {
  std::string lower = raw;
  for (size_t i = 0; i < lower.size(); i++) {
    if (lower[i] >= 'A' && lower[i] <= 'Z') lower[i] = (char)(lower[i] + 32);
  }
  return (lower.find("lepas") != std::string::npos) ||
         (lower.find("kontak/off") != std::string::npos) ||
         (lower.find("mesin/stop") != std::string::npos) ||
         (lower.find("keamanan/aman") != std::string::npos);
}

class BikoraBleCmdCallbacks : public NimBLECharacteristicCallbacks {
  void onWrite(NimBLECharacteristic* pCharacteristic, NimBLEConnInfo& connInfo) override {
    if (connInfo.getConnHandle() != bleConnHandle) return;
    std::string val = pCharacteristic->getValue();
    if (val.empty() || val.size() >= sizeof(bleCmdQueue[0])) return;
    bool safetyCritical = isBleSafetyCriticalCmd(val);
    portENTER_CRITICAL(&bleMux);
    if (bleCmdCount < BLE_CMD_QUEUE_SIZE) {
      memcpy(bleCmdQueue[bleCmdTail], val.data(), val.size());
      bleCmdQueue[bleCmdTail][val.size()] = '\0';
      bleCmdTail = (uint8_t)((bleCmdTail + 1U) % BLE_CMD_QUEUE_SIZE);
      bleCmdCount++;
    } else if (safetyCritical) {
      // Antrean penuh saat perintah keselamatan datang: geser slot terlama agar lepas/mati tidak pernah terbuang
      bleCmdHead = (uint8_t)((bleCmdHead + 1U) % BLE_CMD_QUEUE_SIZE);
      memcpy(bleCmdQueue[bleCmdTail], val.data(), val.size());
      bleCmdQueue[bleCmdTail][val.size()] = '\0';
      bleCmdTail = (uint8_t)((bleCmdTail + 1U) % BLE_CMD_QUEUE_SIZE);
      bleDisconnectStopStarter = true;
    }
    portEXIT_CRITICAL(&bleMux);
  }
};

void sendBleRawText(const char* text, size_t len) {
  if (bikoraBleStatusChar == nullptr || text == nullptr || len == 0) return;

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
    bikoraBleStatusChar->setValue(reinterpret_cast<const uint8_t*>(text + offset), chunkLen);
    for (uint8_t tries = 0; !bikoraBleStatusChar->notify() && tries < 4; tries++) delay(5); // Antrean radio penuh: jangan biarkan potongan status hilang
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
  char challengeBuf[200];
  int len = snprintf(
    challengeBuf,
    sizeof(challengeBuf),
    "{\"type\":\"challenge\",\"vehicleType\":\"motor\",\"alg\":\"hmac-sha256\",\"nonce\":\"%s\",\"phoneLock\":%s,\"phonePairMode\":%u,\"cmdSig\":true}",
    nonceCopy,
    phoneLockActive() ? "true" : "false",
    (unsigned int)phoneActivePairMode(millis())
  );
  if (len > 0 && len < (int)sizeof(challengeBuf)) {
    sendBleRawText(challengeBuf, (size_t)len);
  }
}

static unsigned long bleStatusSentMs = 0;

void notifyBleStatus(const char* ackId) {
  bool ok = false;
  portENTER_CRITICAL(&bleMux);
  ok = bleClientConnected && bleClientAuthed;
  portEXIT_CRITICAL(&bleMux);
  if (!ok) return;
  static char bleStatusBuf[1280];
  const size_t len = formatWsStatusJson(bleStatusBuf, sizeof(bleStatusBuf), ackId, (int)bleLastRssi);
  if (len == 0) return;
  bleStatusSentMs = millis();
  sendBleRawText(bleStatusBuf, len);
}

void startBleService() {
  char bleName[24];
  snprintf(bleName, sizeof(bleName), "%s%04X", BLE_NAME_PREFIX, (unsigned int)(getDeviceChipId32() & 0xFFFFU));
  NimBLEDevice::init(bleName);
  NimBLEDevice::setPower(9); // +9 dBm (NimBLE v2.x dBm) untuk jangkauan kuat menembus bodi motor
  NimBLEDevice::setMTU(512);
  NimBLEDevice::setSecurityIOCap(BLE_HS_IO_NO_INPUT_OUTPUT);
  NimBLEDevice::setSecurityAuth(true, false, true); // Bonding + LE Secure Connections (Just-Works tanpa MITM; HMAC aplikasi aktif)

  bikoraBleServer = NimBLEDevice::createServer();
  bikoraBleServer->setCallbacks(new BikoraBleServerCallbacks());

  NimBLEService* service = bikoraBleServer->createService(BIKORA_BLE_SERVICE_UUID);
  NimBLECharacteristic* cmdChar = service->createCharacteristic(
    BIKORA_BLE_CMD_CHAR_UUID,
    NIMBLE_PROPERTY::WRITE | NIMBLE_PROPERTY::WRITE_ENC
  );
  cmdChar->setCallbacks(new BikoraBleCmdCallbacks());

  bikoraBleStatusChar = service->createCharacteristic(
    BIKORA_BLE_STATUS_CHAR_UUID,
    NIMBLE_PROPERTY::READ | NIMBLE_PROPERTY::READ_ENC | NIMBLE_PROPERTY::NOTIFY
  );

  service->start();
  NimBLEAdvertising* adv = NimBLEDevice::getAdvertising();
  adv->addServiceUUID(BIKORA_BLE_SERVICE_UUID);
  adv->setName(bleName);
  adv->setMinInterval(BLE_ADV_MIN_ACTIVE); // 100 ms (0.625 ms * 160) — koneksi instan namun hemat aki
  adv->setMaxInterval(BLE_ADV_MAX_ACTIVE); // 200 ms (0.625 ms * 320)
  adv->start();

  SARAMA_LOG(F("[BLE] BLE 5.0 aktif & mengiklankan diri sebagai: "));
  SARAMA_LOGLN(bleName);
}

void processBleCommand(String cmd, unsigned long now) {
  cmd.trim();
  const bool isAuth2Attempt = startsWithIgnoreCase(cmd, "auth2:");
  if (isAuthLocked(AUTH_PEER_BLE, now) && !isAuth2Attempt) {
    const char* err = "{\"type\":\"error\",\"code\":\"RATE_LIMITED\",\"message\":\"Tunggu 20 detik.\"}";
    sendBleRawText(err, strlen(err));
    return;
  }
  if (startsWithIgnoreCase(cmd, "challenge") || startsWithIgnoreCase(cmd, "hello")) {
    sendBleChallenge();
    return;
  }

  const char* serialActive = activeSerialPrefix();
  const bool wajibKode = REQUIRE_SERIAL_LOCK && strlen(serialActive) > 0;
  if (startsWithIgnoreCase(cmd, "auth2:")) {
    String arg = cmd.substring(6);
    arg.trim();
    char nonceSnap[33];
    bool stillConnected = false;
    portENTER_CRITICAL(&bleMux);
    stillConnected = bleClientConnected;
    memcpy(nonceSnap, bleClientNonce, sizeof(nonceSnap));
    portEXIT_CRITICAL(&bleMux);

    uint8_t slot = 0;
    const bool sah = stillConnected && phoneVerifyAuth2(serialActive, nonceSnap, arg.c_str(), slot);
    if (sah) {
      resetAuthFailures(AUTH_PEER_BLE);
      char skBuf[31] = {0};
      if (wajibKode) sessionDeriveKey(serialActive, slot, nonceSnap, skBuf);
      portENTER_CRITICAL(&bleMux);
      if (bleClientConnected) {
        bleClientAuthed = true;
        bleClientPhoneSlot = slot;
        bleClientNonce[0] = '\0';
        memcpy(bleClientSessionKey, skBuf, sizeof(bleClientSessionKey));
        bleClientCmdSeq = 0;
        bleDisconnectAutoLockArmed = false;
        bleAntiBegalArmed = false;
        bleDisconnectedAtMs = 0;
      }
      portEXIT_CRITICAL(&bleMux);
      memset(skBuf, 0, sizeof(skBuf));
      lastConnectedActivityMs = now;
      notifyBleStatus();
      return;
    }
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
    if (bikoraBleServer != nullptr && failHandle != 0xFFFF) bikoraBleServer->disconnect(failHandle);
    return;
  }

  if (startsWithIgnoreCase(cmd, "bind:")) {
    String arg = cmd.substring(5);
    arg.trim();
    char nonceSnap[33];
    bool stillConnected = false;
    portENTER_CRITICAL(&bleMux);
    stillConnected = bleClientConnected;
    memcpy(nonceSnap, bleClientNonce, sizeof(nonceSnap));
    portEXIT_CRITICAL(&bleMux);

    uint8_t slot = 0;
    const uint8_t bindRes = stillConnected ? phoneProcessBind(serialActive, nonceSnap, arg.c_str(), now, slot) : 2;
    if (bindRes == 0) {
      resetAuthFailures(AUTH_PEER_BLE);
      char skBuf[31] = {0};
      if (wajibKode) sessionDeriveKey(serialActive, slot, nonceSnap, skBuf);
      portENTER_CRITICAL(&bleMux);
      if (bleClientConnected) {
        bleClientAuthed = true;
        bleClientPhoneSlot = slot;
        bleClientNonce[0] = '\0';
        memcpy(bleClientSessionKey, skBuf, sizeof(bleClientSessionKey));
        bleClientCmdSeq = 0;
        bleDisconnectAutoLockArmed = false;
        bleAntiBegalArmed = false;
        bleDisconnectedAtMs = 0;
      }
      portEXIT_CRITICAL(&bleMux);
      memset(skBuf, 0, sizeof(skBuf));
      lastConnectedActivityMs = now;
      if (slot == 1) disconnectPhoneSlotClients(1, -1, true);
      char boundBuf[48];
      snprintf(boundBuf, sizeof(boundBuf), "{\"type\":\"phone_bound\",\"slot\":%u}", (unsigned int)slot);
      sendBleRawText(boundBuf, strlen(boundBuf));
      notifyBleStatus();
      return;
    }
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
    if (bikoraBleServer != nullptr && failHandle != 0xFFFF) bikoraBleServer->disconnect(failHandle);
    return;
  }

  if (startsWithIgnoreCase(cmd, "auth:")) {
    String token = cmd.substring(5);
    token.trim();
    if (!wajibKode) {
      resetAuthFailures(AUTH_PEER_BLE);
      portENTER_CRITICAL(&bleMux);
      if (bleClientConnected) {
        bleClientAuthed = true;
        bleClientSessionKey[0] = '\0';
        bleClientCmdSeq = 0;
      }
      portEXIT_CRITICAL(&bleMux);
      notifyBleStatus();
      return;
    }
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
      if (bikoraBleServer != nullptr && failHandle != 0xFFFF) bikoraBleServer->disconnect(failHandle);
      return;
    }
    char nonceSnap[33];
    bool stillConnected = false;
    portENTER_CRITICAL(&bleMux);
    stillConnected = bleClientConnected;
    memcpy(nonceSnap, bleClientNonce, sizeof(nonceSnap));
    portEXIT_CRITICAL(&bleMux);

    char expectedHex[65];
    computeHmacSha256HexUpperKey(serialActive, nonceSnap, expectedHex);
    if (stillConnected &&
        nonceSnap[0] != '\0' &&
        token.length() == 64 &&
        constantTimeEqualsIgnoreCaseHex(token.c_str(), expectedHex, 64)) {
      resetAuthFailures(AUTH_PEER_BLE);
      char skBuf[31] = {0};
      sessionDeriveKey(serialActive, 0, nonceSnap, skBuf);
      portENTER_CRITICAL(&bleMux);
      if (bleClientConnected) {
        bleClientAuthed = true;
        bleClientNonce[0] = '\0';
        memcpy(bleClientSessionKey, skBuf, sizeof(bleClientSessionKey));
        bleClientCmdSeq = 0;
        bleDisconnectAutoLockArmed = false;
        bleAntiBegalArmed = false;
        bleDisconnectedAtMs = 0;
      }
      portEXIT_CRITICAL(&bleMux);
      memset(skBuf, 0, sizeof(skBuf));
      lastConnectedActivityMs = now;
      notifyBleStatus();
      return;
    }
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
    if (bikoraBleServer != nullptr && failHandle != 0xFFFF) {
      bikoraBleServer->disconnect(failHandle);
    }
    return;
  }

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
  if (!isAuthedNow) {
    recordAuthFailure(AUTH_PEER_BLE, now);
    const char* err = "{\"type\":\"error\",\"code\":\"AUTH_REQUIRED\",\"message\":\"Autentikasi BLE diperlukan.\"}";
    sendBleRawText(err, strlen(err));
    return;
  }

  if (wajibKode) {
    const bool sigOk = sessionVerifyAndUnwrapCmd(skSnap, seqSnap, cmd);
    memset(skSnap, 0, sizeof(skSnap));
    if (!sigOk) {
      recordAuthFailure(AUTH_PEER_BLE, now);
      const char* err = "{\"type\":\"error\",\"code\":\"CMD_SIG_INVALID\",\"message\":\"Tanda tangan perintah tidak valid.\"}";
      sendBleRawText(err, strlen(err));
      return;
    }
    portENTER_CRITICAL(&bleMux);
    bleClientCmdSeq = seqSnap;
    portEXIT_CRITICAL(&bleMux);
    cmd.trim();
  } else {
    memset(skSnap, 0, sizeof(skSnap));
  }

  // Sesi BLE sudah terautentikasi HMAC -> perbarui aktivitas terakhir & eksekusi perintah
  lastConnectedActivityMs = now;
  const String ackId = pisahkanAckId(cmd);
  const char* ackCStr = ackId.length() > 0 ? ackId.c_str() : nullptr;
  if (cmd.equalsIgnoreCase("sistem/info")) {
    String infoJson = buildHandshakeJson();
    sendBleRawText(infoJson.c_str(), infoJson.length());
    return;
  }
  if (cmd.equalsIgnoreCase("status")) cmd = "sistem/status";
  if (sleepModeActive && cmd.length() > 0 && !cmd.equalsIgnoreCase("sistem/status") &&
      !cmd.equalsIgnoreCase("daya/hemat")) {
    sleepModeActive = false;
    if (!cmd.equalsIgnoreCase("wifi/on") && WiFi.getMode() == WIFI_OFF) {
      wifiRadioParkedOff = true; // Tetap di mode BLE-utama sampai wifi/on memanggil startWifiServices()
    }
  }
  // Status yang disiarkan selama perintah berjalan langsung membawa ackId, jadi tidak perlu dikirim dua kali
  bleActiveReplyAckId = ackCStr;
  bleAckReplySent = false;
  cmdCallerPhoneSlot = bleClientPhoneSlot;
  const MotorCmdStatus hasil = jalankanPerintahMotor(cmd, "ble", -1);
  cmdCallerPhoneSlot = 0;
  bleActiveReplyAckId = nullptr;
  if (hasil == MOTOR_CMD_STATUS || (hasil == MOTOR_CMD_OK && ackCStr != nullptr && !bleAckReplySent)) {
    notifyBleStatus(ackCStr);
  } else if (hasil != MOTOR_CMD_OK) {
    const char* err = motorCmdErrorJson(hasil);
    sendBleRawText(err, strlen(err));
  }
}

void updateBleService(unsigned long now) {
  bool needChallenge = false;
  bool needStopStarter = false;
  portENTER_CRITICAL(&bleMux);
  if (blePendingChallenge) {
    needChallenge = true;
    blePendingChallenge = false;
  }
  if (bleDisconnectStopStarter) {
    needStopStarter = true;
    bleDisconnectStopStarter = false;
  }
  portEXIT_CRITICAL(&bleMux);

  if (needStopStarter &&
      !physicalStarterOwnsCrank &&
      dsPhase == DS_IDLE &&
      (starterOn || starterPreDelayActive) &&
      starterOwnerWsClient < 0) {
    SARAMA_LOGLN(F("[BLE] Koneksi putus saat starter aktif -> hentikan starter segera."));
    actionStarterRelease();
  }
  if (needChallenge) {
    sendBleChallenge();
  }

  for (uint8_t processed = 0; processed < BLE_CMD_QUEUE_SIZE; processed++) {
    char incomingBuf[224] = {0};
    portENTER_CRITICAL(&bleMux);
    if (bleCmdCount > 0) {
      strncpy(incomingBuf, bleCmdQueue[bleCmdHead], sizeof(incomingBuf) - 1);
      incomingBuf[sizeof(incomingBuf) - 1] = '\0';
      bleCmdQueue[bleCmdHead][0] = '\0';
      bleCmdHead = (uint8_t)((bleCmdHead + 1U) % BLE_CMD_QUEUE_SIZE);
      bleCmdCount--;
    }
    portEXIT_CRITICAL(&bleMux);
    if (incomingBuf[0] == '\0') break;
    processBleCommand(String(incomingBuf), now);
  }

  // Kiriman Bluetooth bisa hilang di udara: status diulang berkala agar tombol di HP tidak pernah tertinggal dari kondisi motor
  const unsigned long bleRefreshMs = (kontakOn || starterOn || alarmTriggered) ? BLE_STATUS_REFRESH_ACTIVE_MS : BLE_STATUS_REFRESH_IDLE_MS;
  if (elapsedSince(millis(), bleStatusSentMs) >= bleRefreshMs) {
    notifyBleStatus();
  }

  // Auto-Lock bila BLE terputus total >= 5 detik saat parkir (jalan cepat/tembok tebal/BT mati)
  bool discArmed = false;
  bool antiBegalArmed = false;
  bool bleAuthedNow = false;
  bool bleUnauthConnected = false;
  uint16_t unauthConnHandle = 0xFFFF;
  unsigned long connAt = 0;
  unsigned long discAt = 0;
  portENTER_CRITICAL(&bleMux);
  discArmed = bleDisconnectAutoLockArmed;
  antiBegalArmed = bleAntiBegalArmed;
  bleAuthedNow = bleClientConnected && bleClientAuthed;
  bleUnauthConnected = bleClientConnected && !bleClientAuthed && REQUIRE_SERIAL_LOCK;
  unauthConnHandle = bleConnHandle;
  connAt = bleConnectedAtMs;
  discAt = bleDisconnectedAtMs;
  portEXIT_CRITICAL(&bleMux);

  if (bleAuthedNow) {
    lastConnectedActivityMs = now;
  }

  if (bleUnauthConnected && connAt != 0 && elapsedSince(now, connAt) >= 6000UL && bikoraBleServer != nullptr && unauthConnHandle != 0xFFFF) {
    const char* err = "{\"type\":\"error\",\"code\":\"AUTH_TIMEOUT\",\"message\":\"Waktu verifikasi BLE habis.\"}";
    sendBleRawText(err, strlen(err));
    bikoraBleServer->disconnect(unauthConnHandle);
  }

  if (discArmed) {
    // Auto-Start aktif: keyless_motor.h yang mengunci. Di sini hanya untuk pemilik yang memakai anti-begal tanpa Auto-Start.
    if (bleAuthedNow || cfg.autoStartOn || antiBegalKeySec == 0 || cfg.modeAman || kontakOn || bengkelModeActive ||
        (WiFi.status() == WL_CONNECTED && (hasAuthenticatedWsClient() || wifiSessionVerified))) {
      portENTER_CRITICAL(&bleMux);
      bleDisconnectAutoLockArmed = false;
      portEXIT_CRITICAL(&bleMux);
    } else if (elapsedSince(now, discAt) >= 5000UL) {
      portENTER_CRITICAL(&bleMux);
      bleDisconnectAutoLockArmed = false;
      portEXIT_CRITICAL(&bleMux);
      kunciOtomatis(true);
      SARAMA_LOGLN(F("[BLE] Terputus 5 dtk saat parkir -> kunci otomatis."));
    }
  }

  // BLE Anti-Begal Failsafe saat motor menyala via BLE (bukan Kunci Fisik, bukan RF, bukan Mode Bengkel, Wi-Fi tidak terhubung):
  // - Default: 15 dtk (peringatan detik 10..15). Jika pengguna memilih 10 dtk cepat -> 10 dtk (peringatan detik 6..10).
  const unsigned long bleKeylessTimeoutMs = (antiBegalKeySec == 10) ? 10000UL : BLE_ANTIBEGAL_TIMEOUT_MS;
  const unsigned long bleKeylessWarnMs    = (antiBegalKeySec == 10) ? 6000UL  : BLE_ANTIBEGAL_WARN_START_MS;
  const bool bleOwnedIgnition = kontakOn && !physicalKeyOwnsKontak && !rfTripExempt() && !bengkelModeActive && (WiFi.status() != WL_CONNECTED) &&
                                (antiBegalJalan() || !motorMungkinDikendarai());
  if (antiBegalArmed && !bleAuthedNow && bleOwnedIgnition && !keylessSedangMemutus()) {
    unsigned long lostMs = elapsedSince(now, discAt);
    if (lostMs >= bleKeylessTimeoutMs) {
      portENTER_CRITICAL(&bleMux);
      bleAntiBegalArmed = false;
      portEXIT_CRITICAL(&bleMux);
      bleAntiBegalWarnActive = false;
      bleAntiBegalWarnPulse  = false;
      if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() && !hotspotCountdownWarnActive && !keyAntiBegalWarnActive) {
        setRelay(PIN_RELAY_BEEP, false);
      }
      onOwnerLost(now); // Sirine menyala; mesin tidak diputus di jalan, terkunci saat kontak OFF
      SARAMA_LOGLN(F("[BLE ANTI-BEGAL] BLE terputus saat mesin hidup -> sirine aktif, terkunci saat kontak OFF."));
    } else if (lostMs >= bleKeylessWarnMs) {
      if (!bleAntiBegalWarnActive) {
        bleAntiBegalWarnActive = true;
        bleAntiBegalWarnLastMs = now;
        bleAntiBegalWarnPulse  = true;
        if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() && !hotspotCountdownWarnActive && !keyAntiBegalWarnActive) {
          setRelay(PIN_RELAY_BEEP, true);
        }
      } else if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() && !hotspotCountdownWarnActive && !keyAntiBegalWarnActive &&
                 elapsedSince(now, bleAntiBegalWarnLastMs) >= BLE_ANTIBEGAL_WARN_BLINK_MS) {
        bleAntiBegalWarnLastMs = now;
        bleAntiBegalWarnPulse  = !bleAntiBegalWarnPulse;
        setRelay(PIN_RELAY_BEEP, bleAntiBegalWarnPulse);
      }
    }
  } else {
    if (antiBegalArmed && (bleAuthedNow || !bleOwnedIgnition)) {
      portENTER_CRITICAL(&bleMux);
      bleAntiBegalArmed = false;
      portEXIT_CRITICAL(&bleMux);
    }
    if (bleAntiBegalWarnActive) {
      bleAntiBegalWarnActive = false;
      bleAntiBegalWarnPulse  = false;
      if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() && !hotspotCountdownWarnActive && !keyAntiBegalWarnActive) {
        setRelay(PIN_RELAY_BEEP, false);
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
  const bool bleVehicleActive = bleConnectedSnap || kontakOn || starterOn || alarmTriggered || inSetupApMode || (rfLearnTarget != RF_LEARN_NONE);
  if (bleVehicleActive) {
    bleLastActivityMs = now;
    if (bleAdvPowerLevel != 0 && !bleConnectedSnap) {
      applyBleAdvertisingInterval(0);
    }
  } else if (!bleConnectedSnap) {
    const unsigned long idleMs = elapsedSince(now, bleLastActivityMs);
    const uint8_t targetLevel = (idleMs >= BLE_ADV_DEEP_IDLE_MS) ? 3
      : ((sleepModeActive || idleMs >= BLE_ADV_SLEEP_IDLE_MS) ? 2
      : ((idleMs >= BLE_ADV_ECO_IDLE_MS) ? 1 : 0));
    if (targetLevel != bleAdvPowerLevel) {
      applyBleAdvertisingInterval(targetLevel);
    }
  }

  // Rata-rata sinyal Bluetooth (Median-3 + EMA anti-pantulan multipath), dipakai keyless_motor.h dan ownerPhoneNear()
  static unsigned long lastBleRssiCheckMs = 0;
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
    lastBleRssiCheckMs = 0;
    rssiBuf[0] = rssiBuf[1] = rssiBuf[2] = -127;
    rssiBufIdx = 0;
    return;
  }
  if (lastBleRssiCheckMs == 0 || elapsedSince(now, lastBleRssiCheckMs) >= 250UL) {
    lastBleRssiCheckMs = now;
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
