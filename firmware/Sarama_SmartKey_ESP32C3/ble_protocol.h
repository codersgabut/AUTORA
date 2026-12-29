#pragma once

// ============================================================================
// BLE 5.0 GATT SERVER (NimBLE-Arduino) — KONEKSI KEYLESS TANPA HOTSPOT HP
// Menggunakan Challenge-Response HMAC-SHA256 yang sama persis dengan WebSocket
// ============================================================================

#include <NimBLEDevice.h>

static NimBLEServer*         bikoraBleServer            = nullptr;
static NimBLECharacteristic* bikoraBleStatusChar        = nullptr;
static const uint8_t         BLE_CMD_QUEUE_SIZE         = 8;
static char                  bleCmdQueue[BLE_CMD_QUEUE_SIZE][168] = {{0}};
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

static unsigned long bleConnectedAtMs = 0;
static bool          bleAdvEcoMode     = false;
static unsigned long bleLastActivityMs = 0;

static void applyBleAdvertisingInterval(bool eco) {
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
    bleConnHandle = 0xFFFF;
    bleLastRssi = -127;
    bleClientNonce[0] = '\0';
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
  char challengeBuf[140];
  int len = snprintf(
    challengeBuf,
    sizeof(challengeBuf),
    "{\"type\":\"challenge\",\"vehicleType\":\"motor\",\"alg\":\"hmac-sha256\",\"nonce\":\"%s\"}",
    nonceCopy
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
  if (isAuthLocked(AUTH_PEER_BLE, now)) {
    const char* err = "{\"type\":\"error\",\"code\":\"RATE_LIMITED\",\"message\":\"Tunggu 20 detik.\"}";
    sendBleRawText(err, strlen(err));
    return;
  }

  cmd.trim();
  if (startsWithIgnoreCase(cmd, "challenge") || startsWithIgnoreCase(cmd, "hello")) {
    sendBleChallenge();
    return;
  }

  const char* serialActive = activeSerialPrefix();
  if (startsWithIgnoreCase(cmd, "auth:")) {
    String token = cmd.substring(5);
    token.trim();
    if (!REQUIRE_SERIAL_LOCK || strlen(serialActive) == 0) {
      resetAuthFailures(AUTH_PEER_BLE);
      portENTER_CRITICAL(&bleMux);
      if (bleClientConnected) bleClientAuthed = true;
      portEXIT_CRITICAL(&bleMux);
      notifyBleStatus();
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
      portENTER_CRITICAL(&bleMux);
      if (bleClientConnected) {
        bleClientAuthed = true;
        bleClientNonce[0] = '\0';
        bleDisconnectAutoLockArmed = false;
        bleAntiBegalArmed = false;
        bleDisconnectedAtMs = 0;
      }
      portEXIT_CRITICAL(&bleMux);
      lastConnectedActivityMs = now;
      notifyBleStatus();
      return;
    }
    recordAuthFailure(AUTH_PEER_BLE, now);
    uint16_t failHandle = 0xFFFF;
    portENTER_CRITICAL(&bleMux);
    bleClientAuthed = false;
    bleClientNonce[0] = '\0';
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
  portENTER_CRITICAL(&bleMux);
  isAuthedNow = bleClientConnected && bleClientAuthed;
  portEXIT_CRITICAL(&bleMux);
  if (!isAuthedNow) {
    recordAuthFailure(AUTH_PEER_BLE, now);
    const char* err = "{\"type\":\"error\",\"code\":\"AUTH_REQUIRED\",\"message\":\"Autentikasi BLE diperlukan.\"}";
    sendBleRawText(err, strlen(err));
    return;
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
      !cmd.equalsIgnoreCase("daya/hemat") && !cmd.equalsIgnoreCase("wifi/off")) {
    sleepModeActive = false;
    if (!cmd.equalsIgnoreCase("wifi/on") && WiFi.getMode() == WIFI_OFF) {
      wifiRadioParkedOff = true; // Tetap di mode BLE-utama sampai wifi/on memanggil startWifiServices()
    }
  }
  // Status yang disiarkan selama perintah berjalan langsung membawa ackId, jadi tidak perlu dikirim dua kali
  bleActiveReplyAckId = ackCStr;
  bleAckReplySent = false;
  const MotorCmdStatus hasil = jalankanPerintahMotor(cmd, "ble", -1);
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
    char incomingBuf[168] = {0};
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
    const bool allowBleAutoLock = cfg.autoStartOn || (antiBegalKeySec > 0);
    const bool needManualAwayArm = cfg.autoStartOn && cfg.modeAman && !autoStartLockedAway && !autoStartRelocked && !manualLockAwayArmed;
    if (bleAuthedNow || !allowBleAutoLock || (cfg.modeAman && !autoStartRelocked && !needManualAwayArm) || kontakOn || bengkelModeActive || WiFi.status() == WL_CONNECTED) {
      portENTER_CRITICAL(&bleMux);
      bleDisconnectAutoLockArmed = false;
      portEXIT_CRITICAL(&bleMux);
    } else if (elapsedSince(now, discAt) >= 5000UL) {
      portENTER_CRITICAL(&bleMux);
      bleDisconnectAutoLockArmed = false;
      portEXIT_CRITICAL(&bleMux);
      if (needManualAwayArm) {
        // 2A: Mode Aman manual & HP menjauh sampai BLE putus -> siap buka otomatis tanpa start saat kembali
        manualLockAwayArmed = true;
        SARAMA_LOGLN(F("[BLE PROX] Mode Aman manual + BLE putus 5 dtk -> 2A siap buka saat kembali."));
      } else if (!cfg.modeAman && unlockedByManualProx) {
        // 2A: sempat terbuka oleh proximity tapi tidak dipakai -> kunci kembali tetap di mode 2A
        unlockedByManualProx = false;
        applyModeAman(true);
        flushConfigNow();
        manualLockAwayArmed = true;
        SARAMA_LOGLN(F("[BLE PROX] 2A tidak dipakai + BLE putus 5 dtk -> kembali Mode Aman 2A."));
      } else {
        if (!cfg.modeAman) {
          applyModeAman(true);
          flushConfigNow();
        }
        markAutoStartAway(now);
        SARAMA_LOGLN(F("[BLE PROX] BLE terputus 5 dtk saat parkir -> Auto-Lock Mode Aman!"));
      }
    }
  }

  // BLE Anti-Begal Failsafe saat motor menyala via BLE (bukan Kunci Fisik, bukan RF, bukan Mode Bengkel, Wi-Fi tidak terhubung):
  // - Default: 15 dtk (peringatan detik 10..15). Jika pengguna memilih 10 dtk cepat -> 10 dtk (peringatan detik 6..10).
  const unsigned long bleKeylessTimeoutMs = (antiBegalKeySec == 10) ? 10000UL : BLE_ANTIBEGAL_TIMEOUT_MS;
  const unsigned long bleKeylessWarnMs    = (antiBegalKeySec == 10) ? 6000UL  : BLE_ANTIBEGAL_WARN_START_MS;
  const bool bleOwnedIgnition = kontakOn && !physicalKeyOwnsKontak && !rfTripExempt() && !bengkelModeActive && (WiFi.status() != WL_CONNECTED) &&
                                (antiBegalJalan() || !motorMungkinDikendarai());
  if (antiBegalArmed && !bleAuthedNow && bleOwnedIgnition) {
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
      onOwnerLost(now); // Sirine menyala, lalu mesin diputus setelah cutoffBegalSec
      if (cfg.modeAman) markAutoStartAway(now);
      SARAMA_LOGLN(F("[BLE ANTI-BEGAL] BLE terputus saat mesin hidup -> sirine, lalu mesin diputus otomatis."));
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
    if (bleAdvEcoMode && !bleConnectedSnap) {
      applyBleAdvertisingInterval(false);
    }
  } else if (!bleConnectedSnap && !bleAdvEcoMode && elapsedSince(now, bleLastActivityMs) >= BLE_ADV_ECO_IDLE_MS) {
    applyBleAdvertisingInterval(true);
  }

  // BLE 5.0 RSSI Telemetry + Proximity Keyless (1A Mode Normal: mendekat hidup, menjauh buzzer 5 dtk -> mati & kunci; 2A Mode Aman manual: mendekat buka saja)
  static unsigned long lastBleRssiCheckMs = 0;
  static uint8_t bleNearTicks = 0;
  static uint8_t bleAwayTicks = 0;
  bool rssiReady = false;
  uint16_t connHandleSnap = 0xFFFF;
  portENTER_CRITICAL(&bleMux);
  rssiReady = bleClientConnected && bleClientAuthed && (bleConnHandle != 0xFFFF);
  connHandleSnap = bleConnHandle;
  portEXIT_CRITICAL(&bleMux);
  if (!rssiReady) {
    bleRssiSamples = 0;
    bleNearTicks = 0;
    bleAwayTicks = 0;
    return;
  }
  const bool proximityActive = cfg.autoStartOn && !bengkelModeActive;
  if (!proximityActive) {
    bleNearTicks = 0;
    bleAwayTicks = 0;
    cancelAutoOffWarning();
  }
  if (elapsedSince(now, lastBleRssiCheckMs) >= 1000UL) {
    lastBleRssiCheckMs = now;
    int8_t rssi = -127;
    if (ble_gap_conn_rssi(connHandleSnap, &rssi) == 0 && rssi < 0 && rssi > -120) {
      bleLastRssi = rssi;
      bleRssiAvg = (bleRssiSamples == 0) ? (float)rssi : (bleRssiAvg * 0.6f + (float)rssi * 0.4f);
      if (bleRssiSamples < 255) bleRssiSamples++;
      if (proximityActive) {
        const int8_t bleUnlockRssi = (int8_t)constrain((int)cfg.rssiThreshold - 3, -84, -48);
        const int8_t bleLockRssi   = (int8_t)constrain((int)bleUnlockRssi - 14, -96, -62);
        if (kontakOn) {
          // 1A: Mesin hidup -> menjauh konsisten 5 dtk memulai peringatan buzzer 5 dtk sebelum mati & terkunci
          bleNearTicks = 0;
          if (canAutoOffByDistance()) {
            if (rssi <= bleLockRssi) {
              if (!autoOffWarnActive && ++bleAwayTicks >= AUTO_OFF_AWAY_TICKS_BLE) {
                bleAwayTicks = 0;
                startAutoOffWarning(now);
              }
            } else {
              bleAwayTicks = 0;
              cancelAutoOffWarning();
            }
          } else {
            bleAwayTicks = 0;
            cancelAutoOffWarning();
          }
        } else if (cfg.modeAman && autoStartLockedAway && rssi >= bleUnlockRssi) {
          // 1A: Kembali mendekat setelah terkunci otomatis -> buka + langsung hidup
          bleAwayTicks = 0;
          if (++bleNearTicks >= 2) {
            bleNearTicks = 0;
            const bool bolehHidup = !alarmTriggered && !autoStartTampered && !robberyLock && !theftLockPending &&
                                    !physicalKeyStable && !readPhysicalKontakOn() && autoStartAwayMs != 0 &&
                                    elapsedSince(now, autoStartAwayMs) >= AUTO_START_MIN_AWAY_MS;
            autoStartLockedAway = false;
            if (sleepModeActive) { // Mode Hemat setelah 12 jam: Bluetooth cukup, radio Wi-Fi tetap mati
              sleepModeActive = false;
              if (WiFi.getMode() == WIFI_OFF) wifiRadioParkedOff = true;
            }
            actionModeNormal();
            if (keylessStart && bolehHidup && dsPhase == DS_IDLE) { // Sama dengan jalur Hotspot: sekali menyala untuk setiap kedatangan
              autoStartReady = false;
              lastAutoEvent = "auto_on";
              autoEventSeq++;
              actionLangsungHidup();
            }
            SARAMA_LOG(F("[BLE PROX] HP dekat (RSSI="));
            SARAMA_LOG((int)rssi);
            SARAMA_LOGLN(F(" dBm) -> Auto-Unlock Mode Normal!"));
          }
        } else if (cfg.modeAman && !autoStartLockedAway && manualLockAwayArmed && rssi >= bleUnlockRssi) {
          // 2A: Mode Aman manual & HP sempat menjauh -> mendekat hanya membuka kunci (mesin tetap mati)
          bleAwayTicks = 0;
          if (++bleNearTicks >= 2) {
            bleNearTicks = 0;
            if (!alarmTriggered && !robberyLock && !theftLockPending &&
                !physicalKeyStable && !readPhysicalKontakOn()) {
              manualLockAwayArmed = false;
              if (sleepModeActive) {
                sleepModeActive = false;
                if (WiFi.getMode() == WIFI_OFF) wifiRadioParkedOff = true;
              }
              actionModeNormal();
              unlockedByManualProx = true;
              SARAMA_LOG(F("[BLE PROX 2A] HP dekat (RSSI="));
              SARAMA_LOG((int)rssi);
              SARAMA_LOGLN(F(" dBm) -> Buka Kunci saja (tanpa start)."));
            }
          }
        } else if (rssi <= bleLockRssi) {
          bleNearTicks = 0;
          if (++bleAwayTicks >= 3) {
            bleAwayTicks = 0;
            if (cfg.modeAman && !autoStartLockedAway && !autoStartRelocked) {
              // 2A: pengguna mengunci manual lalu berjalan menjauh -> aktifkan siap-buka 2A
              manualLockAwayArmed = true;
              SARAMA_LOGLN(F("[BLE PROX 2A] HP menjauh setelah kunci manual -> siap buka saat kembali."));
            } else if (!cfg.modeAman && unlockedByManualProx) {
              // 2A: dibuka oleh proximity tapi tidak dinyalakan lalu pergi lagi -> kunci lagi tetap di 2A
              unlockedByManualProx = false;
              applyModeAman(true);
              manualLockAwayArmed = true;
              SARAMA_LOGLN(F("[BLE PROX 2A] HP menjauh tanpa start -> kunci ulang Mode Aman 2A."));
            } else if (!cfg.modeAman || autoStartRelocked) {
              if (!cfg.modeAman) applyModeAman(true);
              markAutoStartAway(now);
              SARAMA_LOG(F("[BLE PROX] HP menjauh (RSSI="));
              SARAMA_LOG((int)rssi);
              SARAMA_LOGLN(F(" dBm) -> Auto-Lock Mode Aman!"));
            }
          }
        } else {
          bleNearTicks = 0;
          bleAwayTicks = 0;
        }
      }
    }
  }
}
