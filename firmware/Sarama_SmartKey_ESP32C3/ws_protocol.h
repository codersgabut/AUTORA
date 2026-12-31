#pragma once

// ============================================================================
// STATUS 5-BIT, AUTENTIKASI SERIAL LOCK, HANDSHAKE JSON & WEBSOCKET
// ============================================================================

void formatStatusCode5Bit(char outBuf[6]) {
  outBuf[0] = (kontakOn          ? '1' : '0'); // Bit 0: Kontak
  outBuf[1] = (cfg.modeAman      ? '1' : '0'); // Bit 1: Mode Aman
  outBuf[2] = '0';                             // Bit 2: Reserved (alert tamper dikirim via code="2")
  outBuf[3] = (cfg.remoteFisikOn ? '1' : '0'); // Bit 3: Remote Fisik
  outBuf[4] = (cfg.autoStartOn   ? '1' : '0'); // Bit 4: Auto Start
  outBuf[5] = '\0';
}

String buildStatusCode5Bit() {
  char codeBuf[6];
  formatStatusCode5Bit(codeBuf);
  return String(codeBuf);
}

int lastWifiRssi() {
  if (WiFi.status() != WL_CONNECTED) return 0;
  return (cfg.autoStartOn && autoRssiInit) ? roundRssiFloat(autoRssiFiltered) : WiFi.RSSI();
}

// Satu-satunya penyusun status motor: dipakai WebSocket, Bluetooth, dan HTTP
size_t formatWsStatusJson(char* outBuf, size_t outSize, const char* ackId, int rssiVal) {
  char codeBuf[6];
  if (alarmTriggered) {
    codeBuf[0] = '2';
    codeBuf[1] = '\0';
  } else {
    formatStatusCode5Bit(codeBuf);
  }
  unsigned long nowMs = millis();
  const bool hasAck = (ackId != nullptr && ackId[0] != '\0');
  int written = snprintf_P(
    outBuf,
    outSize,
    PSTR("{\"type\":\"status\",\"protoVer\":2,\"stateSeq\":%lu,\"src\":\"%s\",\"wsAck\":true,\"vehicleType\":\"motor\",\"device\":\"%s\",\"code\":\"%s\",\"alert\":%s,\"kontak\":%s,\"engineOn\":%s,\"modeAman\":%s,\"remot\":%s,\"autoStart\":%s%s,\"silent\":%s,\"sein\":%s,\"vibrationSensor\":%s,\"vibLevel\":%u,\"antiBegalKeySec\":%u,\"cutSec\":%u,\"loanMin\":%u,\"rfAllowNoPhone\":%s,\"emergPinSet\":%s,\"guestPinMin\":%u,\"rfNoPhoneMin\":%u,\"rollCount\":%u,\"rollLearn\":%u,\"rollBattLow\":%s,\"rfMask\":%u,\"rfLearn\":%u,\"rfSaveSeq\":%u,\"rfSetara\":true,\"rfBiasaBebas\":%s,\"rollMask\":%u,\"phoneLock\":%s,\"phoneMask\":%u,\"phonePairMode\":%u,\"phonePairRemSec\":%u,\"physicalKeyOn\":%s,\"bengkel\":%s,\"warmup\":%s,\"warmupRemSec\":%u,\"standTest\":%u,\"rssi\":%d,\"rssiThreshold\":%d,\"starterCrankMs\":%u,\"fuelPumpDelayMs\":%u,\"battV\":%.2f,\"batOffsetMv\":%d,\"crankMinV\":%.2f,\"tempC\":%.1f,\"tempHigh\":%s,\"lastAlarm\":\"%s\",\"battLow\":%s,\"battHigh\":%s,\"starterCooldownSec\":%u,\"ble\":%s,\"autoEvent\":\"%s\",\"autoEventSeq\":%lu,\"smartClicks\":%d,\"smartProcessing\":%s,\"resetReason\":\"%s\",\"bootCount\":%lu"),
    (unsigned long)stateSeq,
    lastStateSource,
    DEVICE_NAME,
    codeBuf,
    alarmTriggered ? "true" : "false",
    kontakOn ? "true" : "false",
    (kontakOn && (engineStartedInCycle || engineRunningDetectedByVolt)) ? "true" : "false",
    cfg.modeAman ? "true" : "false",
    cfg.remoteFisikOn ? "true" : "false",
    cfg.autoStartOn ? "true" : "false",
    keylessStart ? ",\"keylessStart\":true" : ",\"keylessStart\":false",
    cfg.silentMode ? "true" : "false",
    hazardActive ? "true" : "false",
    cfg.vibrationSensorOn ? "true" : "false",
    (unsigned int)vibSensitivityLevel,
    (unsigned int)antiBegalKeySec,
    (unsigned int)cutoffBegalSec,
    (unsigned int)loanMin,
    rfAllowNoPhone ? "true" : "false",
    emergencyPinEnabled ? "true" : "false",
    (unsigned int)accessPass.guestMin,
    (unsigned int)accessPass.rfMin,
    (unsigned int)rollCount(),
    (unsigned int)rollLearnStep,
    rollBattLow ? "true" : "false",
    (unsigned int)rfSlotMask(),
    (unsigned int)rfLearnTarget,
    (unsigned int)rfSaveSeq,
    rfBiasaTanpaHp ? "true" : "false",
    (unsigned int)rollMask(),
    phoneLockActive() ? "true" : "false",
    (unsigned int)phoneMask(),
    (unsigned int)phoneActivePairMode(nowMs),
    (unsigned int)phonePairRemainingSec(nowMs),
    physicalKeyStable ? "true" : "false",
    bengkelModeActive ? "true" : "false",
    warmupActive ? "true" : "false",
    (unsigned int)getWarmupRemainingSec(nowMs),
    (unsigned int)standarUji,
    rssiVal,
    (int)cfg.rssiThreshold,
    (unsigned int)cfg.starterCrankMs,
    (unsigned int)cfg.fuelPumpDelayMs,
    cachedBatteryVolts,
    (int)batOffsetMv,
    lastCrankMinVolts,
    cachedTempC,
    moduleTempHighActive ? "true" : "false",
    lastAlarmReason,
    batteryLowActive ? "true" : "false",
    batteryOverchargeActive ? "true" : "false",
    (unsigned int)getStarterCooldownRemainingSec(nowMs),
    bleClientConnected ? "true" : "false",
    lastAutoEvent,
    (unsigned long)autoEventSeq,
    (int)starterClickCount,
    (starterClickCount > 0) ? "true" : "false",
    lastResetReasonCode,
    (unsigned long)deviceBootCount
  );
  if (written <= 0) {
    if (outSize > 0) outBuf[0] = '\0';
    return 0;
  }
  size_t len = ((size_t)written >= outSize) ? (outSize - 1) : (size_t)written;
  if (len < outSize - 1) {
    int tail = hasAck
      ? snprintf_P(outBuf + len, outSize - len, PSTR(",\"ackId\":\"%s\"}"), ackId)
      : snprintf_P(outBuf + len, outSize - len, PSTR("}"));
    if (tail > 0) {
      size_t total = len + (size_t)tail;
      len = (total >= outSize) ? (outSize - 1) : total;
    }
  }
  return len;
}

bool checkHttpNotLocked() {
  if (!isAuthLocked(httpPeerIp(), millis())) return true;
  server.sendHeader(F("Connection"), F("close"));
  server.send(429, F("text/plain"), F("Terlalu banyak percobaan Kode Perangkat salah. Tunggu 20 detik."));
  return false;
}

void notifyBleStatus(const char* ackId = nullptr);
void sendBleRawText(const char* text, size_t len);

String buildHandshakeJson() {
  char portBuf[8];
  snprintf(portBuf, sizeof(portBuf), "%u", (unsigned int)WS_PORT);

  String json;
  json.reserve(640);
  json += F("{\"signal\":\"handshake\",\"protoVer\":2,\"device\":\"");
  json += DEVICE_NAME;
  json += F("\",\"target\":\"esp32c3_motor\",\"pcb\":\"V4.0_X1\",\"mcu\":\"ESP32-C3\",\"vehicleType\":\"motor\",\"board\":\"ESP32-C3 SuperMini\",\"firmware\":\"" FIRMWARE_VERSION "\",\"wsAck\":true,\"wsChallengeAuth\":true,\"ble\":true,\"requireSerial\":");
  json += (REQUIRE_SERIAL_LOCK ? F("true") : F("false"));
  json += F(",\"provisioned\":");
  json += (cfg.wifiProvisioned ? F("true") : F("false"));
  json += F(",\"setupMode\":");
  json += (inSetupApMode ? F("true") : F("false"));
  json += F(",\"wsPort\":");
  json += portBuf;
  json += F(",\"capabilities\":{\"ignition\":true,\"starter\":true,\"hazard\":true,\"alarm\":false,\"autoStart\":true,\"sleep\":true,\"silence\":true,\"remoteFisik\":true,\"vibrationSensor\":true,\"findMotor\":true,\"valet\":true,\"warmup\":true,\"ota\":true,\"ble\":true,\"batteryAdc\":true,\"signedUtil\":true},\"features\":[]}");
  return json;
}

// Penjaga tombol di HP: sidik kondisi yang tampil di aplikasi. Bila berubah tanpa ada kiriman status (mis. alarm berhenti sendiri),
// status dikirim saat itu juga, siapa pun atau apa pun yang mengubahnya.
static uint32_t lastSentStateMark = 0;
static uint32_t stateMark() {
  const uint8_t v[] = {
    kontakOn, engineStartedInCycle, starterOn, cfg.modeAman, alarmTriggered, warmupActive, physicalKeyStable, bengkelModeActive,
    cfg.remoteFisikOn, cfg.autoStartOn, keylessStart, (uint8_t)standarUji, cfg.silentMode, cfg.vibrationSensorOn, rfAllowNoPhone, emergencyPinEnabled,
    vibSensitivityLevel, antiBegalKeySec, (uint8_t)cutoffBegalSec, (uint8_t)loanMin, (uint8_t)(loanMin >> 8),
    (uint8_t)accessPass.guestMin, (uint8_t)(accessPass.guestMin >> 8), (uint8_t)accessPass.rfMin, (uint8_t)(accessPass.rfMin >> 8),
    rollMask(), rollLearnStep, rollBattLow, (uint8_t)starterClickCount, rfSlotMask(), (uint8_t)rfLearnTarget, rfSaveSeq, rfBiasaTanpaHp
  };
  uint32_t h = 2166136261UL;
  for (uint8_t i = 0; i < sizeof(v); i++) h = (h ^ v[i]) * 16777619UL;
  return h;
}

void broadcastWsStatus() {
  bumpStateSeq();
  lastSentStateMark = stateMark();
  if (wsServerRunning) {
    bool hasVerifiedClient = false;
    for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
      if (wsClientSessionAuthed[i]) {
        hasVerifiedClient = true;
        break;
      }
    }
    if (hasVerifiedClient) {
      static char wsBroadcastBuf[1280];
      size_t payloadLen = formatWsStatusJson(wsBroadcastBuf, sizeof(wsBroadcastBuf), nullptr, lastWifiRssi());
      if (payloadLen > 0) {
        for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
          if (wsClientSessionAuthed[i]) {
            webSocket.sendTXT(i, (const char*)wsBroadcastBuf, payloadLen);
          }
        }
        lastTelemetryPushMs = millis();
        yield();
      }
    }
  }
  if (bleActiveReplyAckId != nullptr && bleActiveReplyAckId[0] != '\0') {
    notifyBleStatus(bleActiveReplyAckId);
    bleAckReplySent = true;
  } else {
    notifyBleStatus();
  }
  updateBeepTimer(millis());
  updateSeinTimer(millis());
}

void sendWsStatusTo(uint8_t num, const String& ackId) {
  if (!wsServerRunning || num >= WEBSOCKETS_SERVER_CLIENT_MAX || !wsClientSessionAuthed[num]) return;
  static char wsReplyBuf[1280];
  String safeAck = sanitizeAckIdToken(ackId);
  size_t payloadLen = formatWsStatusJson(wsReplyBuf, sizeof(wsReplyBuf), safeAck.length() > 0 ? safeAck.c_str() : nullptr, lastWifiRssi());
  if (payloadLen > 0) {
    webSocket.sendTXT(num, (const char*)wsReplyBuf, payloadLen);
  }
}

void sendWsChallengeTo(uint8_t num) {
  if (!wsServerRunning || num >= WEBSOCKETS_SERVER_CLIENT_MAX) return;
  generateRandomNonceHex(wsClientNonce[num]);
  char challengeBuf[200];
  int len = snprintf_P(
    challengeBuf,
    sizeof(challengeBuf),
    PSTR("{\"type\":\"challenge\",\"vehicleType\":\"motor\",\"alg\":\"hmac-sha256\",\"nonce\":\"%s\",\"phoneLock\":%s,\"phonePairMode\":%u,\"cmdSig\":true}"),
    wsClientNonce[num],
    phoneLockActive() ? "true" : "false",
    (unsigned int)phoneActivePairMode(millis())
  );
  if (len > 0 && len < (int)sizeof(challengeBuf)) {
    webSocket.sendTXT(num, (const char*)challengeBuf, (size_t)len);
  }
}

void disconnectBlePhoneSlotClient(uint8_t targetSlot);

void disconnectPhoneSlotClients(uint8_t targetSlot, int8_t exceptWsNum, bool exceptBle) {
  if (wsServerRunning) {
    for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
      if ((int8_t)i == exceptWsNum) continue;
      if (wsClientSessionAuthed[i] && wsClientPhoneSlot[i] == targetSlot) {
        wsClientSessionAuthed[i] = false;
        wsClientPhoneSlot[i] = 0;
        wsClientSessionKey[i][0] = '\0';
        wsClientCmdSeq[i] = 0;
        webSocket.sendTXT(i, "{\"type\":\"error\",\"code\":\"PHONE_LOCKED\",\"message\":\"Akses ponsel ini telah dicabut atau diganti.\"}");
        webSocket.disconnect(i);
      }
    }
  }
  if (!exceptBle) {
    disconnectBlePhoneSlotClient(targetSlot);
  }
}

// Pesan WebSocket: verifikasi challenge-response HMAC-SHA256, lalu jalankan lewat jalankanPerintahMotor()
static void tolakKlienWs(uint8_t num, const char* errJson) {
  wsClientSessionAuthed[num] = false;
  wsClientPhoneSlot[num] = 0;
  wsClientSessionKey[num][0] = '\0';
  wsClientCmdSeq[num] = 0;
  webSocket.sendTXT(num, errJson);
  webSocket.disconnect(num);
}

static void prosesPesanWs(uint8_t num, String msg) {
  if (num >= WEBSOCKETS_SERVER_CLIENT_MAX) return;
  const unsigned long now = millis();
  const uint32_t peerIp = (uint32_t)webSocket.remoteIP(num);
  if (!wsClientSessionAuthed[num] && isAuthLocked(peerIp, now)) {
    tolakKlienWs(num, "{\"type\":\"error\",\"code\":\"RATE_LIMITED\",\"message\":\"Terlalu banyak percobaan Kode Perangkat salah. Tunggu 20 detik.\"}");
    return;
  }

  msg.trim();
  while (msg.startsWith("/")) msg.remove(0, 1);
  msg.replace("%20", " ");
  const char* serialActive = activeSerialPrefix();
  const bool wajibKode = REQUIRE_SERIAL_LOCK && strlen(serialActive) > 0;

  if (startsWithIgnoreCase(msg, "auth2:")) {
    String arg = msg.substring(6);
    arg.trim();
    char nonceSnap[33];
    memcpy(nonceSnap, wsClientNonce[num], sizeof(nonceSnap));
    uint8_t slot = 0;
    const bool sah = !wajibKode ? true : phoneVerifyAuth2(serialActive, nonceSnap, arg.c_str(), slot);
    wsClientNonce[num][0] = '\0';
    if (!sah) {
      recordAuthFailure(peerIp, now);
      tolakKlienWs(num, phoneLockActive()
        ? "{\"type\":\"error\",\"code\":\"PHONE_LOCKED\",\"message\":\"Kendaraan terkunci ke ponsel terdaftar. Izinkan ponsel baru dari Ponsel Utama atau buka pakai PIN Darurat.\"}"
        : "{\"type\":\"error\",\"code\":\"UNAUTHORIZED\",\"message\":\"Verifikasi keamanan koneksi gagal.\"}");
      return;
    }
    resetAuthFailures(peerIp);
    wsClientSessionAuthed[num] = true;
    wsClientPhoneSlot[num] = slot;
    if (wajibKode) sessionDeriveKey(serialActive, slot, nonceSnap, wsClientSessionKey[num]);
    else wsClientSessionKey[num][0] = '\0';
    wsClientCmdSeq[num] = 0;
    wifiSessionVerified = true;
    lastConnectedActivityMs = now;
    sendWsStatusTo(num);
    return;
  }

  if (startsWithIgnoreCase(msg, "bind:")) {
    String arg = msg.substring(5);
    arg.trim();
    char nonceSnap[33];
    memcpy(nonceSnap, wsClientNonce[num], sizeof(nonceSnap));
    uint8_t slot = 0;
    const uint8_t bindRes = phoneProcessBind(serialActive, nonceSnap, arg.c_str(), now, slot);
    wsClientNonce[num][0] = '\0';
    if (bindRes == 1) {
      recordAuthFailure(peerIp, now);
      tolakKlienWs(num, "{\"type\":\"error\",\"code\":\"PHONE_LOCKED\",\"message\":\"Kendaraan terkunci ke ponsel terdaftar. Izinkan ponsel baru dari Ponsel Utama atau buka pakai PIN Darurat.\"}");
      return;
    }
    if (bindRes != 0) {
      recordAuthFailure(peerIp, now);
      tolakKlienWs(num, "{\"type\":\"error\",\"code\":\"UNAUTHORIZED\",\"message\":\"Pendaftaran ponsel gagal. Periksa Kode Perangkat.\"}");
      return;
    }
    resetAuthFailures(peerIp);
    wsClientSessionAuthed[num] = true;
    wsClientPhoneSlot[num] = slot;
    if (wajibKode) sessionDeriveKey(serialActive, slot, nonceSnap, wsClientSessionKey[num]);
    else wsClientSessionKey[num][0] = '\0';
    wsClientCmdSeq[num] = 0;
    wifiSessionVerified = true;
    lastConnectedActivityMs = now;
    if (slot == 1) disconnectPhoneSlotClients(1, (int8_t)num, false);
    char boundBuf[48];
    snprintf(boundBuf, sizeof(boundBuf), "{\"type\":\"phone_bound\",\"slot\":%u}", (unsigned int)slot);
    webSocket.sendTXT(num, boundBuf);
    sendWsStatusTo(num);
    return;
  }

  if (startsWithIgnoreCase(msg, "auth:")) {
    String token = msg.substring(5);
    token.trim();
    if (wajibKode && phoneLockActive()) {
      wsClientNonce[num][0] = '\0';
      recordAuthFailure(peerIp, now);
      tolakKlienWs(num, "{\"type\":\"error\",\"code\":\"PHONE_LOCKED\",\"message\":\"Kendaraan terkunci ke ponsel terdaftar. Izinkan ponsel baru dari Ponsel Utama atau buka pakai PIN Darurat.\"}");
      return;
    }
    char nonceSnap[33];
    memcpy(nonceSnap, wsClientNonce[num], sizeof(nonceSnap));
    bool sah = !wajibKode;
    if (wajibKode && nonceSnap[0] != '\0' && token.length() == 64) {
      char expectedHex[65];
      computeHmacSha256HexUpperKey(serialActive, nonceSnap, expectedHex);
      sah = constantTimeEqualsIgnoreCaseHex(token.c_str(), expectedHex, 64);
    }
    wsClientNonce[num][0] = '\0'; // Nonce sekali pakai (anti replay)
    if (!sah) {
      recordAuthFailure(peerIp, now);
      tolakKlienWs(num, "{\"type\":\"error\",\"code\":\"UNAUTHORIZED\",\"message\":\"Verifikasi keamanan koneksi gagal.\"}");
      return;
    }
    resetAuthFailures(peerIp);
    wsClientSessionAuthed[num] = true;
    wsClientPhoneSlot[num] = 0;
    if (wajibKode) sessionDeriveKey(serialActive, 0, nonceSnap, wsClientSessionKey[num]);
    else wsClientSessionKey[num][0] = '\0';
    wsClientCmdSeq[num] = 0;
    wifiSessionVerified = true;
    lastConnectedActivityMs = now;
    sendWsStatusTo(num);
    return;
  }

  if (wajibKode && !wsClientSessionAuthed[num]) {
    recordAuthFailure(peerIp, now);
    tolakKlienWs(num, "{\"type\":\"error\",\"code\":\"UNAUTHORIZED\",\"message\":\"Verifikasi HMAC diperlukan.\"}");
    return;
  }
  if (wajibKode && !sessionVerifyAndUnwrapCmd(wsClientSessionKey[num], wsClientCmdSeq[num], msg)) {
    recordAuthFailure(peerIp, now);
    webSocket.sendTXT(num, "{\"type\":\"error\",\"code\":\"CMD_SIG_INVALID\",\"message\":\"Tanda tangan perintah tidak valid.\"}");
    return;
  }
  msg.trim();
  if (wajibKode && startsWithIgnoreCase(msg, serialActive)) { // Aplikasi lama masih menulis Kode Perangkat di depan perintah
    msg.remove(0, strlen(serialActive));
    while (msg.startsWith(":") || msg.startsWith("/")) msg.remove(0, 1);
    msg.trim();
  }

  const String ackId = pisahkanAckId(msg);
  lastConnectedActivityMs = now;
  if (msg.equalsIgnoreCase("sistem/info")) {
    String hs = buildHandshakeJson();
    webSocket.sendTXT(num, hs);
    return;
  }
  cmdCallerPhoneSlot = wsClientPhoneSlot[num];
  const MotorCmdStatus hasil = jalankanPerintahMotor(msg, "ws", (int8_t)num);
  cmdCallerPhoneSlot = 0;
  if (hasil == MOTOR_CMD_STATUS || (hasil == MOTOR_CMD_OK && ackId.length() > 0)) {
    sendWsStatusTo(num, ackId);
  } else if (hasil != MOTOR_CMD_OK) {
    webSocket.sendTXT(num, motorCmdErrorJson(hasil));
  }
}

void onWebSocketEvent(uint8_t num, WStype_t type, uint8_t* payload, size_t length) {
  switch (type) {
    case WStype_CONNECTED:
      lastConnectedActivityMs = millis();
      if (num < WEBSOCKETS_SERVER_CLIENT_MAX) {
        // Wajib terverifikasi Serial / HMAC terlebih dahulu sebelum menerima status/kontrol WebSocket
        wsClientSessionAuthed[num] = !REQUIRE_SERIAL_LOCK;
        wsClientPhoneSlot[num] = 0;
        wsClientNonce[num][0] = '\0';
        wsClientSessionKey[num][0] = '\0';
        wsClientCmdSeq[num] = 0;
        wsClientConnectedMs[num] = millis();
      }
      if (!REQUIRE_SERIAL_LOCK) {
        sendWsStatusTo(num);
      } else {
        sendWsChallengeTo(num);
      }
      break;
    case WStype_DISCONNECTED:
      if (num < WEBSOCKETS_SERVER_CLIENT_MAX) {
        wsClientSessionAuthed[num] = false;
        wsClientPhoneSlot[num] = 0;
        wsClientNonce[num][0] = '\0';
        wsClientSessionKey[num][0] = '\0';
        wsClientCmdSeq[num] = 0;
        wsClientConnectedMs[num] = 0;
      }
      if (starterOwnerWsClient == (int8_t)num) {
        starterOwnerWsClient = -1;
        if (!physicalStarterOwnsCrank && dsPhase == DS_IDLE && (starterOn || starterPreDelayActive)) {
          stopStarterOutputKeepKontak();
          broadcastWsStatus();
        }
      }
      break;
    case WStype_TEXT: {
      String msg;
      msg.reserve(length + 1);
      for (size_t i = 0; i < length; i++) {
        msg += (char)payload[i];
      }
      prosesPesanWs(num, msg);
      break;
    }
    default:
      break;
  }
}

void startWebSocketService() {
  if (!wsServerRunning) {
    webSocket.begin();
    webSocket.onEvent(onWebSocketEvent);
    webSocket.enableHeartbeat(25000, 6000, 3);
    wsServerRunning = true;
  }
}

void updatePeriodicWsTelemetry(unsigned long now) {
  if (!wsServerRunning) return;

  // Putus klien WebSocket yang gagal/tidak memverifikasi Serial dalam 4 detik
  for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
    if (!wsClientSessionAuthed[i] && wsClientConnectedMs[i] > 0 &&
        (elapsedSince(now, wsClientConnectedMs[i]) >= WS_AUTH_TIMEOUT_MS)) {
      wsClientConnectedMs[i] = 0;
      String errPayload = F("{\"type\":\"error\",\"code\":\"AUTH_TIMEOUT\",\"message\":\"Waktu verifikasi Kode Perangkat habis.\"}");
      webSocket.sendTXT(i, errPayload);
      webSocket.disconnect(i);
    }
  }

  if (inSetupApMode || WiFi.status() != WL_CONNECTED) return;
  if (webSocket.connectedClients() == 0) return;

  int currentRssi = (cfg.autoStartOn && autoRssiInit) ? roundRssiFloat(autoRssiFiltered) : WiFi.RSSI();
  bool timerDue = (elapsedSince(now, lastTelemetryPushMs) >= WS_TELEMETRY_PUSH_MS);
  bool deltaSignificant = (elapsedSince(now, lastTelemetryPushMs) >= WS_TELEMETRY_MIN_GAP_MS) &&
                          (abs(currentRssi - lastPushedRssi) >= 2);
  if (timerDue || deltaSignificant) {
    lastTelemetryPushMs = now;
    lastPushedRssi = currentRssi;
    sumberStatusBerkala();
    broadcastWsStatus();
  }
}

void updateStatusGuard(unsigned long now) {
  static unsigned long lastCheckMs = 0;
  if (elapsedSince(now, lastCheckMs) < 150UL) return;
  lastCheckMs = now;
  if (stateMark() == lastSentStateMark) return;
  sumberStatusBerkala();
  broadcastWsStatus();
}
