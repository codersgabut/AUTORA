#pragma once
#include <Arduino.h>
#include <WiFi.h>
#include <WebSocketsServer.h>
#include "config.h"
#include "crypto_auth.h"
#include "state_globals.h"
#include "car_storage.h"
#include "car_actions.h"

static const unsigned long CAR_WS_AUTH_TIMEOUT_MS = 4000UL;

static inline void enforceWsUnauthTimeout(unsigned long now) {
  if (!REQUIRE_SERIAL_LOCK) return;
  for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
    if (!wsClientAuthed[i] && wsClientConnectedMs[i] != 0 && elapsedSince(now, wsClientConnectedMs[i]) >= CAR_WS_AUTH_TIMEOUT_MS) {
      wsClientConnectedMs[i] = 0;
      wsClientNonce[i][0] = '\0';
      webSocket.sendTXT(i, "{\"type\":\"error\",\"code\":\"AUTH_TIMEOUT\",\"message\":\"Waktu verifikasi Kode Perangkat habis.\"}");
      webSocket.disconnect(i);
    }
  }
}

static inline bool verifyCarHmacChallenge(const char* secretKey, char nonceBuf[33], const String& tokenHex, uint32_t peerIp, unsigned long now) {
  if (nonceBuf[0] == '\0' || tokenHex.length() != 64) {
    recordAuthFailure(peerIp, now);
    return false;
  }
  char expectedHex[65];
  computeHmacSha256HexUpperKey(secretKey, nonceBuf, expectedHex);
  bool ok = constantTimeEqualsIgnoreCaseHex(tokenHex.c_str(), expectedHex, 64);
  nonceBuf[0] = '\0';
  if (ok) {
    resetAuthFailures(peerIp);
  } else {
    recordAuthFailure(peerIp, now);
  }
  return ok;
}

void disconnectCarPhoneSlotClients(uint8_t targetSlot, int8_t exceptWsNum, bool exceptBle) {
  for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
    if ((int8_t)i == exceptWsNum) continue;
    if (wsClientAuthed[i] && wsClientPhoneSlot[i] == targetSlot) {
      wsClientAuthed[i] = false;
      wsClientPhoneSlot[i] = 0;
      wsClientSessionKey[i][0] = '\0';
      wsClientCmdSeq[i] = 0;
      webSocket.sendTXT(i, "{\"type\":\"error\",\"code\":\"PHONE_LOCKED\",\"message\":\"Akses ponsel ini telah dicabut atau diganti.\"}");
      webSocket.disconnect(i);
    }
  }
  if (!exceptBle && bleClientConnected && bleClientAuthed && bleClientPhoneSlot == targetSlot) {
    uint16_t h = bleConnHandle;
    bleClientAuthed = false;
    bleClientPhoneSlot = 0;
    bleClientSessionKey[0] = '\0';
    bleClientCmdSeq = 0;
    const char* err = "{\"type\":\"error\",\"code\":\"PHONE_LOCKED\",\"message\":\"Akses ponsel ini telah dicabut atau diganti.\"}";
    sendBleRawText(err, strlen(err));
    if (carBleServer != nullptr && h != 0xFFFF) {
      carBleServer->disconnect(h);
    }
  }
}

void webSocketEvent(uint8_t num, WStype_t type, uint8_t* payload, size_t length) {
  if (num >= WEBSOCKETS_SERVER_CLIENT_MAX) return;
  if (type == WStype_CONNECTED) {
    wsClientAuthed[num] = !REQUIRE_SERIAL_LOCK;
    wsClientPhoneSlot[num] = 0;
    wsClientSessionKey[num][0] = '\0';
    wsClientCmdSeq[num] = 0;
    unsigned long now = millis();
    wsClientConnectedMs[num] = (now == 0) ? 1UL : now;
    generateRandomNonceHex(wsClientNonce[num]);
    char buf[200];
    snprintf(
      buf,
      sizeof(buf),
      "{\"type\":\"challenge\",\"vehicleType\":\"" VEHICLE_TYPE "\",\"alg\":\"hmac-sha256\",\"nonce\":\"%s\",\"phoneLock\":%s,\"phonePairMode\":%u,\"cmdSig\":true}",
      wsClientNonce[num],
      phoneLockActive() ? "true" : "false",
      (unsigned int)phoneActivePairMode(now)
    );
    webSocket.sendTXT(num, buf);
  } else if (type == WStype_DISCONNECTED) {
    bool wasAuthed = wsClientAuthed[num];
    wsClientAuthed[num] = false;
    wsClientPhoneSlot[num] = 0;
    wsClientNonce[num][0] = '\0';
    wsClientSessionKey[num][0] = '\0';
    wsClientCmdSeq[num] = 0;
    wsClientConnectedMs[num] = 0;
    if (wasAuthed && startState == START_CRANKING && manualCrankActive) {
      SARAMA_LOGLN(F("[WS] Koneksi putus saat starter aktif -> hentikan starter segera."));
      aksiLepasStarter();
    }
  } else if (type == WStype_TEXT) {
    String msg((const char*)payload, length);
    msg.trim();
    unsigned long now = millis();
    const uint32_t peerIp = (uint32_t)webSocket.remoteIP(num);
    if (!wsClientAuthed[num] && isAuthLocked(peerIp, now)) {
      webSocket.sendTXT(num, "{\"type\":\"error\",\"code\":\"RATE_LIMITED\",\"message\":\"Tunggu 20 detik.\"}");
      wsClientAuthed[num] = false;
      wsClientSessionKey[num][0] = '\0';
      wsClientCmdSeq[num] = 0;
      wsClientConnectedMs[num] = 0;
      webSocket.disconnect(num);
      return;
    }

    if (startsWithIgnoreCase(msg, "auth2:")) {
      String arg = msg.substring(6);
      arg.trim();
      char nonceSnap[33];
      memcpy(nonceSnap, wsClientNonce[num], sizeof(nonceSnap));
      uint8_t slot = 0;
      const bool sah = phoneVerifyAuth2(cfg.deviceSerial, nonceSnap, arg.c_str(), slot);
      wsClientNonce[num][0] = '\0';
      if (sah) {
        resetAuthFailures(peerIp);
        wsClientAuthed[num] = true;
        wsClientPhoneSlot[num] = slot;
        sessionDeriveKey(cfg.deviceSerial, slot, nonceSnap, wsClientSessionKey[num]);
        wsClientCmdSeq[num] = 0;
        wifiSessionVerified = true;
        String st = buildStatusJson();
        webSocket.sendTXT(num, st);
      } else {
        recordAuthFailure(peerIp, now);
        wsClientAuthed[num] = false;
        wsClientPhoneSlot[num] = 0;
        wsClientSessionKey[num][0] = '\0';
        wsClientCmdSeq[num] = 0;
        wsClientConnectedMs[num] = 0;
        webSocket.sendTXT(num, phoneLockActive()
          ? "{\"type\":\"error\",\"code\":\"PHONE_LOCKED\",\"message\":\"Kendaraan terkunci ke ponsel terdaftar. Izinkan ponsel baru dari Ponsel Utama atau buka pakai PIN Darurat.\"}"
          : "{\"type\":\"error\",\"code\":\"UNAUTHORIZED\",\"message\":\"Verifikasi keamanan koneksi gagal.\"}");
        webSocket.disconnect(num);
      }
      return;
    }

    if (startsWithIgnoreCase(msg, "bind:")) {
      String arg = msg.substring(5);
      arg.trim();
      char nonceSnap[33];
      memcpy(nonceSnap, wsClientNonce[num], sizeof(nonceSnap));
      uint8_t slot = 0;
      const uint8_t bindRes = phoneProcessBind(cfg.deviceSerial, nonceSnap, arg.c_str(), now, slot);
      wsClientNonce[num][0] = '\0';
      if (bindRes == 0) {
        resetAuthFailures(peerIp);
        wsClientAuthed[num] = true;
        wsClientPhoneSlot[num] = slot;
        sessionDeriveKey(cfg.deviceSerial, slot, nonceSnap, wsClientSessionKey[num]);
        wsClientCmdSeq[num] = 0;
        wifiSessionVerified = true;
        if (slot == 1) disconnectCarPhoneSlotClients(1, (int8_t)num, false);
        char boundBuf[48];
        snprintf(boundBuf, sizeof(boundBuf), "{\"type\":\"phone_bound\",\"slot\":%u}", (unsigned int)slot);
        webSocket.sendTXT(num, boundBuf);
        String st = buildStatusJson();
        webSocket.sendTXT(num, st);
      } else {
        recordAuthFailure(peerIp, now);
        wsClientAuthed[num] = false;
        wsClientPhoneSlot[num] = 0;
        wsClientSessionKey[num][0] = '\0';
        wsClientCmdSeq[num] = 0;
        wsClientConnectedMs[num] = 0;
        webSocket.sendTXT(num, (bindRes == 1)
          ? "{\"type\":\"error\",\"code\":\"PHONE_LOCKED\",\"message\":\"Kendaraan terkunci ke ponsel terdaftar. Izinkan ponsel baru dari Ponsel Utama atau buka pakai PIN Darurat.\"}"
          : "{\"type\":\"error\",\"code\":\"UNAUTHORIZED\",\"message\":\"Pendaftaran ponsel gagal. Periksa Kode Perangkat.\"}");
        webSocket.disconnect(num);
      }
      return;
    }

    if (startsWithIgnoreCase(msg, "auth:")) {
      String token = msg.substring(5);
      token.trim();
      if (phoneLockActive()) {
        wsClientNonce[num][0] = '\0';
        recordAuthFailure(peerIp, now);
        wsClientAuthed[num] = false;
        wsClientPhoneSlot[num] = 0;
        wsClientSessionKey[num][0] = '\0';
        wsClientCmdSeq[num] = 0;
        wsClientConnectedMs[num] = 0;
        webSocket.sendTXT(num, "{\"type\":\"error\",\"code\":\"PHONE_LOCKED\",\"message\":\"Kendaraan terkunci ke ponsel terdaftar. Izinkan ponsel baru dari Ponsel Utama atau buka pakai PIN Darurat.\"}");
        webSocket.disconnect(num);
        return;
      }
      char nonceSnap[33];
      memcpy(nonceSnap, wsClientNonce[num], sizeof(nonceSnap));
      if (verifyCarHmacChallenge(cfg.deviceSerial, wsClientNonce[num], token, peerIp, now)) {
        wsClientAuthed[num] = true;
        wsClientPhoneSlot[num] = 0;
        sessionDeriveKey(cfg.deviceSerial, 0, nonceSnap, wsClientSessionKey[num]);
        wsClientCmdSeq[num] = 0;
        wifiSessionVerified = true;
        String st = buildStatusJson();
        webSocket.sendTXT(num, st);
      } else {
        wsClientAuthed[num] = false;
        wsClientSessionKey[num][0] = '\0';
        wsClientCmdSeq[num] = 0;
        wsClientConnectedMs[num] = 0;
        webSocket.sendTXT(num, "{\"type\":\"error\",\"code\":\"UNAUTHORIZED\",\"message\":\"Verifikasi keamanan koneksi gagal.\"}");
        webSocket.disconnect(num);
      }
      return;
    }

    if (!wsClientAuthed[num]) {
      recordAuthFailure(peerIp, now);
      webSocket.sendTXT(num, "{\"type\":\"error\",\"code\":\"AUTH_REQUIRED\",\"message\":\"Autentikasi diperlukan.\"}");
      return;
    }

    if (REQUIRE_SERIAL_LOCK && !sessionVerifyAndUnwrapCmd(wsClientSessionKey[num], wsClientCmdSeq[num], msg)) {
      recordAuthFailure(peerIp, now);
      webSocket.sendTXT(num, "{\"type\":\"error\",\"code\":\"CMD_SIG_INVALID\",\"message\":\"Tanda tangan perintah tidak valid.\"}");
      return;
    }
    msg.trim();

    const String ackId = pisahkanAckId(msg);

    if (msg.length() == 0 || msg.equalsIgnoreCase("sistem/status")) {
      String st = buildStatusJson(ackId.length() > 0 ? ackId.c_str() : nullptr);
      webSocket.sendTXT(num, st);
      return;
    }

    if (msg.equalsIgnoreCase("sistem/info")) {
      String hs = buildCarHandshakeJson();
      webSocket.sendTXT(num, hs);
      return;
    }

    wsActiveReplyClient = (int8_t)num;
    wsActiveReplyAckId  = (ackId.length() > 0) ? ackId.c_str() : nullptr;
    wsAckReplySent      = false;
    cmdCallerPhoneSlot  = wsClientPhoneSlot[num];
    CarCmdStatus cmdRes = eksekusiPerintah(msg, "ws");
    cmdCallerPhoneSlot  = 0;
    wsActiveReplyClient = -1;
    wsActiveReplyAckId  = nullptr;
    if (cmdRes != CAR_CMD_OK) {
      String err = buildCarCmdErrorJson(cmdRes);
      webSocket.sendTXT(num, err);
      return;
    }
    if (ackId.length() > 0 && !wsAckReplySent) {
      String reply = buildStatusJson(ackId.c_str());
      webSocket.sendTXT(num, reply);
    }
  }
}

void prosesUdpDiscovery() {
  if (inSetupApMode || WiFi.status() != WL_CONNECTED) return;
  int packetSize = udp.parsePacket();
  if (packetSize <= 0) return;
  char buf[64];
  int len = udp.read(buf, sizeof(buf) - 1);
  if (len <= 0) return;
  buf[len] = '\0';

  if (strstr(buf, "DISCOVER") != nullptr || strstr(buf, UDP_DISCOVERY_MAGIC) != nullptr) {
    String resp = "{\"ok\":true,\"device\":\"" + String(DEVICE_NAME) +
                  "\",\"host\":\"" + String(DEVICE_HOSTNAME) +
                  "\",\"port\":" + String((unsigned int)HTTP_PORT) +
                  ",\"wsPort\":" + String((unsigned int)WS_PORT) +
                  ",\"setupMode\":false,\"vehicleType\":\"" VEHICLE_TYPE
                  "\",\"firmware\":\"" FIRMWARE_VERSION
                  "\",\"ip\":\"" + WiFi.localIP().toString() +
                  "\",\"mac\":\"" + WiFi.macAddress() + "\"}";
    udp.beginPacket(udp.remoteIP(), udp.remotePort());
    udp.write((const uint8_t*)resp.c_str(), resp.length());
    udp.endPacket();
  }
}

void kirimUdpAnnounce() {
  if (inSetupApMode || WiFi.status() != WL_CONNECTED) return;
  String resp = "{\"ok\":true,\"device\":\"" + String(DEVICE_NAME) +
                "\",\"host\":\"" + String(DEVICE_HOSTNAME) +
                "\",\"port\":" + String((unsigned int)HTTP_PORT) +
                ",\"wsPort\":" + String((unsigned int)WS_PORT) +
                ",\"setupMode\":false,\"vehicleType\":\"" VEHICLE_TYPE
                "\",\"firmware\":\"" FIRMWARE_VERSION
                "\",\"ip\":\"" + WiFi.localIP().toString() +
                "\",\"mac\":\"" + WiFi.macAddress() + "\"}";
  IPAddress gw = WiFi.gatewayIP();
  if ((uint32_t)gw != 0) {
    udp.beginPacket(gw, UDP_ANNOUNCE_PORT);
    udp.write((const uint8_t*)resp.c_str(), resp.length());
    udp.endPacket();
  }
  udp.beginPacket(IPAddress(255, 255, 255, 255), UDP_ANNOUNCE_PORT);
  udp.write((const uint8_t*)resp.c_str(), resp.length());
  udp.endPacket();
}
