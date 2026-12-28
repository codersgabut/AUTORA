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

size_t formatWsStatusJson(char* outBuf, size_t outSize, const char* ackId) {
  char codeBuf[6];
  if (alarmTriggered) {
    codeBuf[0] = '2';
    codeBuf[1] = '\0';
  } else {
    formatStatusCode5Bit(codeBuf);
  }
  const int rssiVal = (WiFi.status() == WL_CONNECTED)
    ? ((cfg.autoStartOn && autoRssiInit) ? roundRssiFloat(autoRssiFiltered) : WiFi.RSSI())
    : 0;
  unsigned long nowMs = millis();
  const bool hasAck = (ackId != nullptr && ackId[0] != '\0');
  int written = snprintf_P(
    outBuf,
    outSize,
    PSTR("{\"type\":\"status\",\"protoVer\":2,\"stateSeq\":%lu,\"src\":\"%s\",\"wsAck\":true,\"vehicleType\":\"motor\",\"device\":\"%s\",\"code\":\"%s\",\"alert\":%s,\"kontak\":%s,\"engineOn\":%s,\"modeAman\":%s,\"remot\":%s,\"autoStart\":%s,\"silent\":%s,\"vibrationSensor\":%s,\"vibLevel\":%u,\"antiBegalKeySec\":%u,\"cutSec\":%u,\"loanMin\":%u,\"rfAllowNoPhone\":%s,\"emergPinSet\":%s,\"guestPinMin\":%u,\"rfNoPhoneMin\":%u,\"rollCount\":%u,\"rollLearn\":%u,\"rollBattLow\":%s,\"rfSetara\":%s,\"physicalKeyOn\":%s,\"bengkel\":%s,\"warmup\":%s,\"warmupRemSec\":%u,\"rssi\":%d,\"rssiThreshold\":%d,\"starterCrankMs\":%u,\"fuelPumpDelayMs\":%u,\"lastAlarm\":\"%s\",\"starterCooldownSec\":%u,\"autoEvent\":\"%s\",\"autoEventSeq\":%lu,\"smartClicks\":%d,\"smartProcessing\":%s,\"resetReason\":\"%s\",\"bootCount\":%lu"),
    (unsigned long)stateSeq,
    lastStateSource,
    DEVICE_NAME,
    codeBuf,
    alarmTriggered ? "true" : "false",
    kontakOn ? "true" : "false",
    (kontakOn && engineStartedInCycle) ? "true" : "false",
    cfg.modeAman ? "true" : "false",
    cfg.remoteFisikOn ? "true" : "false",
    cfg.autoStartOn ? "true" : "false",
    cfg.silentMode ? "true" : "false",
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
    RF_STATIC_SAMA_ROLLING ? "true" : "false",
    physicalKeyStable ? "true" : "false",
    bengkelModeActive ? "true" : "false",
    warmupActive ? "true" : "false",
    (unsigned int)getWarmupRemainingSec(nowMs),
    rssiVal,
    (int)cfg.rssiThreshold,
    (unsigned int)cfg.starterCrankMs,
    (unsigned int)cfg.fuelPumpDelayMs,
    lastAlarmReason,
    (unsigned int)getStarterCooldownRemainingSec(nowMs),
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

static uint32_t httpPeerIp() { return (uint32_t)server.client().remoteIP(); }

static AuthPeer* findAuthPeer(uint32_t ip) {
  for (uint8_t i = 0; i < 4; i++) if (authPeers[i].fails != 0 && authPeers[i].ip == ip) return &authPeers[i];
  return nullptr;
}

bool isAuthLocked(uint32_t ip, unsigned long now) {
  AuthPeer* p = findAuthPeer(ip);
  if (p == nullptr || p->fails < AUTH_MAX_FAILS) return false;
  if ((long)(now - p->lockedUntilMs) >= 0) {
    p->fails = 0;
    return false;
  }
  return true;
}

void recordAuthFailure(uint32_t ip, unsigned long now) {
  AuthPeer* p = findAuthPeer(ip);
  if (p == nullptr) { // Alamat baru: pakai tempat kosong, atau gantikan yang paling lama tidak terlihat
    p = &authPeers[0];
    for (uint8_t i = 0; i < 4; i++) {
      if (authPeers[i].fails == 0) { p = &authPeers[i]; break; }
      if ((long)(authPeers[i].seenMs - p->seenMs) < 0) p = &authPeers[i];
    }
    p->ip = ip;
    p->fails = 0;
  }
  p->seenMs = now;
  if (p->fails < 255) p->fails++;
  if (p->fails >= AUTH_MAX_FAILS) {
    p->lockedUntilMs = now + AUTH_LOCKOUT_MS;
    Serial.println(F("[AUTH] Terlalu banyak Kode Perangkat salah dari satu perangkat — perangkat itu dikunci 20 detik."));
  }
}

void resetAuthFailures(uint32_t ip) {
  AuthPeer* p = findAuthPeer(ip);
  if (p != nullptr) p->fails = 0;
}

bool checkHttpNotLocked() {
  if (isAuthLocked(httpPeerIp(), millis())) {
    server.sendHeader(F("Connection"), F("close"));
    server.send(429, F("text/plain"), F("Terlalu banyak percobaan Kode Perangkat salah. Tunggu 20 detik."));
    return false;
  }
  return true;
}

bool checkHttpAuthAllowed() {
  if (!checkHttpNotLocked()) {
    return false;
  }
  resetAuthFailures(httpPeerIp());
  return true;
}

String buildHandshakeJson() {
  char portBuf[8];
  snprintf(portBuf, sizeof(portBuf), "%u", (unsigned int)WS_PORT);

  String json;
  json.reserve(600);
  json += F("{\"signal\":\"handshake\",\"protoVer\":2,\"device\":\"");
  json += DEVICE_NAME;
  json += F("\",\"target\":\"esp8266_motor\",\"pcb\":\"V3.1_X1\",\"mcu\":\"ESP8266\",\"vehicleType\":\"motor\",\"board\":\"Wemos D1 Mini\",\"firmware\":\"" FIRMWARE_VERSION "\",\"wsAck\":true,\"wsChallengeAuth\":true,\"requireSerial\":");
  json += (REQUIRE_SERIAL_LOCK ? F("true") : F("false"));
  json += F(",\"provisioned\":");
  json += (cfg.wifiProvisioned ? F("true") : F("false"));
  json += F(",\"setupMode\":");
  json += (inSetupApMode ? F("true") : F("false"));
  json += F(",\"wsPort\":");
  json += portBuf;
  json += F(",\"capabilities\":{\"ignition\":true,\"starter\":true,\"seat\":true,\"alarm\":false,\"autoStart\":true,\"sleep\":true,\"silence\":true,\"remoteFisik\":true,\"vibrationSensor\":true,\"findMotor\":true,\"valet\":true,\"warmup\":true,\"ota\":true},\"features\":[]}");
  return json;
}

// Penjaga tombol di HP: sidik kondisi yang tampil di aplikasi. Bila berubah tanpa ada kiriman status (mis. alarm berhenti sendiri),
// status dikirim saat itu juga, siapa pun atau apa pun yang mengubahnya.
static uint32_t lastSentStateMark = 0;
static uint32_t stateMark() {
  const uint8_t v[] = {
    kontakOn, engineStartedInCycle, starterOn, cfg.modeAman, alarmTriggered, warmupActive, physicalKeyStable, bengkelModeActive,
    cfg.remoteFisikOn, cfg.autoStartOn, cfg.silentMode, cfg.vibrationSensorOn, rfAllowNoPhone, emergencyPinEnabled,
    vibSensitivityLevel, antiBegalKeySec, (uint8_t)cutoffBegalSec, (uint8_t)loanMin, (uint8_t)(loanMin >> 8),
    (uint8_t)accessPass.guestMin, (uint8_t)(accessPass.guestMin >> 8), (uint8_t)accessPass.rfMin, (uint8_t)(accessPass.rfMin >> 8),
    rollCount(), rollLearnStep, rollBattLow, (uint8_t)starterClickCount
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
      if (wsClientVerified[i]) {
        hasVerifiedClient = true;
        break;
      }
    }
    if (hasVerifiedClient) {
      static char wsBroadcastBuf[1024];
      size_t payloadLen = formatWsStatusJson(wsBroadcastBuf, sizeof(wsBroadcastBuf), nullptr);
      if (payloadLen > 0) {
        for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
          if (wsClientVerified[i]) {
            webSocket.sendTXT(i, (const char*)wsBroadcastBuf, payloadLen);
          }
        }
        lastTelemetryPushMs = millis();
        yield(); // Langsung dorong paket TCP WebSocket ke WiFi tanpa jeda
      }
    }
  }
  updateBeepTimer(millis());
}

void sendWsStatusTo(uint8_t num, const String& ackId) {
  if (!wsServerRunning || num >= WEBSOCKETS_SERVER_CLIENT_MAX || !wsClientVerified[num]) return;
  static char wsReplyBuf[1024];
  String safeAck = sanitizeAckIdToken(ackId);
  size_t payloadLen = formatWsStatusJson(wsReplyBuf, sizeof(wsReplyBuf), safeAck.length() > 0 ? safeAck.c_str() : nullptr);
  if (payloadLen > 0) {
    webSocket.sendTXT(num, (const char*)wsReplyBuf, payloadLen);
  }
}

bool startsWithIgnoreCase(const String& text, const String& prefix) {
  if (text.length() < prefix.length()) return false;
  for (size_t i = 0; i < prefix.length(); i++) {
    char a = text[i];
    char b = prefix[i];
    if (a >= 'A' && a <= 'Z') a = (char)(a + 32);
    if (b >= 'A' && b <= 'Z') b = (char)(b + 32);
    if (a != b) return false;
  }
  return true;
}

void sendWsChallengeTo(uint8_t num) {
  if (!wsServerRunning || num >= WEBSOCKETS_SERVER_CLIENT_MAX) return;
  generateRandomNonceHex(wsClientNonce[num]);
  char challengeBuf[140];
  int len = snprintf_P(
    challengeBuf,
    sizeof(challengeBuf),
    PSTR("{\"type\":\"challenge\",\"vehicleType\":\"motor\",\"alg\":\"hmac-sha256\",\"nonce\":\"%s\"}"),
    wsClientNonce[num]
  );
  if (len > 0 && len < (int)sizeof(challengeBuf)) {
    webSocket.sendTXT(num, (const char*)challengeBuf, (size_t)len);
  }
}

bool executeModuleCommandToken(String cmd, uint8_t wsClientNum, bool fromWebSocket) {
  unsigned long now = millis();
  const uint32_t peerIp = fromWebSocket ? (uint32_t)webSocket.remoteIP(wsClientNum) : httpPeerIp();
  const bool sudahTerverifikasi = fromWebSocket && wsClientNum < WEBSOCKETS_SERVER_CLIENT_MAX && wsClientSessionAuthed[wsClientNum];
  if (!sudahTerverifikasi && isAuthLocked(peerIp, now)) {
    if (fromWebSocket) {
      webSocket.sendTXT(wsClientNum, "{\"type\":\"error\",\"code\":\"RATE_LIMITED\",\"message\":\"Terlalu banyak percobaan Kode Perangkat salah. Tunggu 20 detik.\"}");
      if (wsClientNum < WEBSOCKETS_SERVER_CLIENT_MAX) {
        wsClientVerified[wsClientNum] = false;
        wsClientSessionAuthed[wsClientNum] = false;
      }
      webSocket.disconnect(wsClientNum);
    }
    return false;
  }

  cmd.trim();
  while (cmd.startsWith("/")) cmd.remove(0, 1);
  cmd.replace("%20", " ");

  const char* serialActive = activeSerialPrefix();
  const bool slotValid = fromWebSocket && (wsClientNum < WEBSOCKETS_SERVER_CLIENT_MAX);

  // 1) Autentikasi Challenge-Response HMAC-SHA256: "auth:<64-hex-hmac>"
  if (slotValid && startsWithIgnoreCase(cmd, "auth:")) {
    String token = cmd.substring(5);
    token.trim();
    if (!REQUIRE_SERIAL_LOCK || strlen(serialActive) == 0) {
      resetAuthFailures(peerIp);
      wsClientVerified[wsClientNum] = true;
      wsClientSessionAuthed[wsClientNum] = true;
      lastConnectedActivityMs = now;
      sendWsStatusTo(wsClientNum, "");
      return true;
    }
    char expectedHex[65];
    computeHmacSha256HexUpperKey(serialActive, wsClientNonce[wsClientNum], expectedHex);
    if (wsClientNonce[wsClientNum][0] != '\0' &&
        token.length() == 64 &&
        constantTimeEqualsIgnoreCaseHex(token.c_str(), expectedHex, 64)) {
      resetAuthFailures(peerIp);
      wsClientVerified[wsClientNum] = true;
      wsClientSessionAuthed[wsClientNum] = true;
      wsClientNonce[wsClientNum][0] = '\0'; // Nonce sekali pakai (anti replay)
      lastConnectedActivityMs = now;
      sendWsStatusTo(wsClientNum, "");
      return true;
    }
    recordAuthFailure(peerIp, now);
    wsClientNonce[wsClientNum][0] = '\0';
    wsClientVerified[wsClientNum] = false;
    wsClientSessionAuthed[wsClientNum] = false;
    webSocket.sendTXT(wsClientNum, "{\"type\":\"error\",\"code\":\"UNAUTHORIZED\",\"message\":\"Verifikasi keamanan koneksi gagal.\"}");
    webSocket.disconnect(wsClientNum);
    return false;
  }

  // 2) Verifikasi sesi (WebSocket wajib menyelesaikan challenge-response HMAC-SHA256)
  if (REQUIRE_SERIAL_LOCK && strlen(serialActive) > 0) {
    String prefix = String(serialActive);
    bool hasSerialPrefix = startsWithIgnoreCase(cmd, prefix);
    bool sessionAuthed = slotValid && wsClientSessionAuthed[wsClientNum];

    if (fromWebSocket) {
      if (!sessionAuthed) {
        recordAuthFailure(peerIp, now);
        if (wsClientNum < WEBSOCKETS_SERVER_CLIENT_MAX) {
          wsClientVerified[wsClientNum] = false;
          wsClientSessionAuthed[wsClientNum] = false;
        }
        webSocket.sendTXT(wsClientNum, "{\"type\":\"error\",\"code\":\"UNAUTHORIZED\",\"message\":\"Verifikasi HMAC diperlukan.\"}");
        webSocket.disconnect(wsClientNum);
        return false;
      }
      if (hasSerialPrefix) {
        cmd.remove(0, prefix.length());
        while (cmd.startsWith(":") || cmd.startsWith("/")) {
          cmd.remove(0, 1);
        }
        cmd.trim();
      }
    } else if (hasSerialPrefix) {
      cmd.remove(0, prefix.length());
      while (cmd.startsWith(":") || cmd.startsWith("/")) {
        cmd.remove(0, 1);
      }
      cmd.trim();
    } else if (!sessionAuthed) {
      recordAuthFailure(peerIp, now);
      return false;
    }
  }

  String ackId = "";
  int sepIdx = cmd.indexOf('|');
  if (sepIdx >= 0) {
    ackId = sanitizeAckIdToken(cmd.substring(sepIdx + 1));
    cmd = cmd.substring(0, sepIdx);
    cmd.trim();
  }

  resetAuthFailures(peerIp);
  if (slotValid) {
    wsClientVerified[wsClientNum] = true;
  }
  lastConnectedActivityMs = now;

  if (cmd.length() == 0 || cmd.equalsIgnoreCase("sistem/status")) {
    if (fromWebSocket) sendWsStatusTo(wsClientNum, ackId);
    return true;
  }
  if (cmd.equalsIgnoreCase("sistem/info")) {
    if (fromWebSocket) {
      String hs = buildHandshakeJson();
      webSocket.sendTXT(wsClientNum, hs);
    }
    return true;
  }

  static unsigned long lastMotorWsCmdMs = 0UL;
  static char lastMotorWsCmd[32] = "";
  bool isSafetyCmd = cmd.equalsIgnoreCase("kontak/off") ||
                     cmd.equalsIgnoreCase("mesin/stop") ||
                     cmd.equalsIgnoreCase("starter/tekan") ||
                     cmd.equalsIgnoreCase("starter/lepas") ||
                     cmd.equalsIgnoreCase("keamanan/aman") ||
                     cmd.equalsIgnoreCase("mesin/pemanasan/batal");
  if (!isSafetyCmd) {
    bool isSameCmd = (lastMotorWsCmd[0] != '\0') && cmd.equalsIgnoreCase(lastMotorWsCmd);
    if (isSameCmd && lastMotorWsCmdMs != 0UL && (unsigned long)(now - lastMotorWsCmdMs) < 100UL) {
      if (fromWebSocket) sendWsStatusTo(wsClientNum, ackId);
      return true; // Debounce per-perintah identik (100ms) tanpa menahan tombol berbeda
    }
    if ((dsPhase != DS_IDLE || starterPreDelayActive) && !cmd.equalsIgnoreCase("pencarian/bunyi")) {
      if (fromWebSocket) sendWsStatusTo(wsClientNum, ackId);
      return true; // Transisi starter sedang berjalan (senyap)
    }
    copySafeCString(lastMotorWsCmd, sizeof(lastMotorWsCmd), cmd.c_str());
    lastMotorWsCmdMs = now;
  }

  setStateSource("ws");
  bool handled = true;
  if      (cmd.equalsIgnoreCase("kontak/on"))              { actionKontakOn(); }
  else if (cmd.equalsIgnoreCase("kontak/off"))             { actionKontakOff(); }
  else if (cmd.equalsIgnoreCase("starter/tekan"))          { actionStarterPress(fromWebSocket ? (int8_t)wsClientNum : (int8_t)-1); }
  else if (cmd.equalsIgnoreCase("starter/lepas"))          { actionStarterRelease(); }
  else if (cmd.equalsIgnoreCase("mesin/start"))            { actionLangsungHidup(); }
  else if (cmd.equalsIgnoreCase("mesin/stop"))             { actionKontakOff(); }
  else if (cmd.equalsIgnoreCase("keamanan/aman"))          { actionModeAman(); }
  else if (cmd.equalsIgnoreCase("keamanan/normal"))        { actionModeNormal(); }
  else if (cmd.equalsIgnoreCase("jok/buka"))               { actionBukaJok(); }
  else if (cmd.equalsIgnoreCase("fitur/proximity/on"))     { actionAutoStartOn(); }
  else if (cmd.equalsIgnoreCase("fitur/proximity/off"))    { actionAutoStartOff(); }
  else if (cmd.equalsIgnoreCase("fitur/proximity/jauh"))   { actionJarakPlus(); }
  else if (cmd.equalsIgnoreCase("fitur/proximity/dekat"))  { actionJarakMin(); }
  else if (cmd.equalsIgnoreCase("fitur/senyap/on"))        { actionModeSenyap(); }
  else if (cmd.equalsIgnoreCase("fitur/senyap/off"))       { actionModeBunyi(); }
  else if (cmd.equalsIgnoreCase("fitur/remote_rf/on"))     { actionRemotOn(); }
  else if (cmd.equalsIgnoreCase("fitur/remote_rf/off"))    { actionRemotOff(); }
  else if (cmd.equalsIgnoreCase("fitur/getar/on"))         { actionGetarOn(); }
  else if (cmd.equalsIgnoreCase("fitur/getar/off"))        { actionGetarOff(); }
  else if (startsWithIgnoreCase(cmd, "fitur/getar/level/")) {
    int lv = cmd.substring(18).toInt();
    if (lv >= 1 && lv <= 3) actionSetGetarLevel((uint8_t)lv);
    else handled = false;
  }
  else if (startsWithIgnoreCase(cmd, "fitur/cutoff_begal/")) {
    const long sec = cmd.substring(19).toInt();
    if (cmd.length() > 19 && isDigit(cmd.charAt(19)) && validCutoffSec(sec)) actionSetCutoffBegalSec((uint8_t)sec);
    else handled = false;
  }
  else if (startsWithIgnoreCase(cmd, "fitur/anti_begal_kunci/")) {
    int sec = cmd.substring(23).toInt();
    if (sec == 0 || sec == 10 || sec == 15 || sec == 20) actionSetAntiBegalKeySec((uint8_t)sec);
    else handled = false;
  }
  else if (cmd.equalsIgnoreCase("fitur/rf_tanpa_hp/on"))   { actionSetRfAllowNoPhone(true); }
  else if (startsWithIgnoreCase(cmd, "fitur/rf_tanpa_hp/on/")) {
    const long hours = cmd.substring(21).toInt();
    if (validPassHours(hours)) actionSetRfAllowNoPhone(true, (uint16_t)hours);
    else handled = false;
  }
  else if (startsWithIgnoreCase(cmd, "fitur/pinjam/")) {
    if (setLoanHours(cmd.substring(13).c_str())) { queueBeep(loanMin > 0 ? 2 : 1); broadcastWsStatus(); }
    else handled = false;
  }
  else if (startsWithIgnoreCase(cmd, "fitur/pin_tamu/set/")) {
    if (setGuestPin(cmd.substring(19).c_str())) { queueBeep(2); broadcastWsStatus(); }
    else handled = false;
  }
  else if (cmd.equalsIgnoreCase("fitur/pin_tamu/off"))     { clearGuestPin(); queueBeep(1); broadcastWsStatus(); }
  else if (startsWithIgnoreCase(cmd, "rolling/daftar/")) {
    if (!cfg.modeAman && !kontakOn && rollStartLearn(cmd.substring(15).c_str(), now)) { forceBeepCount(1); broadcastWsStatus(); }
    else handled = false;
  }
  else if (cmd.equalsIgnoreCase("rolling/batal"))          { rollLearnStep = 0; broadcastWsStatus(); }
  else if (cmd.equalsIgnoreCase("rolling/hapus"))          { rollEraseAll(); queueBeep(1); broadcastWsStatus(); }
  else if (cmd.equalsIgnoreCase("fitur/rf_tanpa_hp/off"))  { actionSetRfAllowNoPhone(false); }
  else if (startsWithIgnoreCase(cmd, "fitur/pin_darurat/set/")) {
    String pinArg = cmd.substring(22);
    pinArg.trim();
    if (pinArg.length() == 4) {
      if (!actionSetEmergencyPin(pinArg.c_str())) handled = false;
    } else {
      handled = false;
    }
  }
  else if (cmd.equalsIgnoreCase("fitur/pin_darurat/off"))  { actionDisableEmergencyPin(); }
  else if (cmd.equalsIgnoreCase("fitur/bengkel/on"))       { actionModeBengkelOn(); }
  else if (cmd.equalsIgnoreCase("fitur/bengkel/off"))      { actionModeBengkelOff(); }
  else if (cmd.equalsIgnoreCase("mesin/pemanasan"))        { actionPemanasanStart(WARMUP_DEFAULT_MS); }
  else if (cmd.equalsIgnoreCase("mesin/pemanasan/batal"))  { actionPemanasanBatal(); }
  else if (startsWithIgnoreCase(cmd, "mesin/pemanasan/") || startsWithIgnoreCase(cmd, "mesin/pemanasan ")) {
    long sec = cmd.substring(16).toInt();
    unsigned long durMs = (sec > 0) ? ((unsigned long)sec * 1000UL) : WARMUP_DEFAULT_MS;
    actionPemanasanStart(durMs);
  }
  else if (cmd.equalsIgnoreCase("pencarian/bunyi"))        { actionCariMotor(); }
  else if (startsWithIgnoreCase(cmd, "startercal ")) {
    String args = cmd.substring(11);
    args.trim();
    int sep = args.indexOf(' ');
    if (sep < 0) sep = args.indexOf(',');
    if (sep > 0) {
      int crankVal = args.substring(0, sep).toInt();
      int pumpVal  = args.substring(sep + 1).toInt();
      bool saved = actionSetStarterCalibration(
        (uint16_t)constrain(crankVal, (int)STARTER_CRANK_MIN_MS, (int)STARTER_CRANK_MAX_MS),
        (uint16_t)constrain(pumpVal, (int)FUEL_PUMP_MIN_MS, (int)FUEL_PUMP_MAX_MS)
      );
      if (!saved) {
        if (fromWebSocket) {
          webSocket.sendTXT(wsClientNum, "{\"type\":\"error\",\"code\":\"STARTER_BUSY\",\"message\":\"Tunggu proses starter selesai terlebih dahulu.\"}");
        }
        return false;
      }
    } else {
      handled = false;
    }
  }
  else if (cmd.equalsIgnoreCase("daya/hemat")) {
    if (kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
      if (fromWebSocket) {
        webSocket.sendTXT(wsClientNum, "{\"type\":\"error\",\"code\":\"SLEEP_REJECTED\",\"message\":\"Matikan kontak dan mesin motor terlebih dahulu.\"}");
      }
      return false;
    }
    if (!cfg.modeAman) {
      cfg.modeAman = true;
      saveConfig();
    }
    flushConfigNow();
    allRelaysOffSafe();
    if (fromWebSocket) sendWsStatusTo(wsClientNum, ackId);
    sleepPending = true;
    sleepPendingAtMs = millis() + 80UL;
    return true;
  } else {
    handled = false;
  }

  if (handled) {
    if (fromWebSocket && ackId.length() > 0) {
      sendWsStatusTo(wsClientNum, ackId);
    }
    return true;
  }

  if (fromWebSocket) {
    webSocket.sendTXT(wsClientNum, "{\"type\":\"error\",\"code\":\"UNKNOWN_CMD\",\"message\":\"Perintah tidak dikenali.\"}");
  }
  return false;
}

void onWebSocketEvent(uint8_t num, WStype_t type, uint8_t* payload, size_t length) {
  switch (type) {
    case WStype_CONNECTED:
      lastConnectedActivityMs = millis();
      if (num < WEBSOCKETS_SERVER_CLIENT_MAX) {
        // Wajib terverifikasi Serial / HMAC terlebih dahulu sebelum menerima status/kontrol WebSocket
        wsClientVerified[num] = !REQUIRE_SERIAL_LOCK;
        wsClientSessionAuthed[num] = !REQUIRE_SERIAL_LOCK;
        wsClientNonce[num][0] = '\0';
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
        wsClientVerified[num] = false;
        wsClientSessionAuthed[num] = false;
        wsClientNonce[num][0] = '\0';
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
      executeModuleCommandToken(msg, num, true);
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
    if (!wsClientVerified[i] && wsClientConnectedMs[i] > 0 &&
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
