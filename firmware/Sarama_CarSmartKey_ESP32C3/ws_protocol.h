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

void webSocketEvent(uint8_t num, WStype_t type, uint8_t* payload, size_t length) {
  if (num >= WEBSOCKETS_SERVER_CLIENT_MAX) return;
  if (type == WStype_CONNECTED) {
    wsClientAuthed[num] = !REQUIRE_SERIAL_LOCK;
    unsigned long now = millis();
    wsClientConnectedMs[num] = (now == 0) ? 1UL : now;
    generateRandomNonceHex(wsClientNonce[num]);
    char buf[140];
    snprintf(buf, sizeof(buf), "{\"type\":\"challenge\",\"vehicleType\":\"" VEHICLE_TYPE "\",\"alg\":\"hmac-sha256\",\"nonce\":\"%s\"}", wsClientNonce[num]);
    webSocket.sendTXT(num, buf);
  } else if (type == WStype_DISCONNECTED) {
    bool wasAuthed = wsClientAuthed[num];
    wsClientAuthed[num] = false;
    wsClientNonce[num][0] = '\0';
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
      wsClientConnectedMs[num] = 0;
      webSocket.disconnect(num);
      return;
    }

    if (startsWithIgnoreCase(msg, "auth:")) {
      String token = msg.substring(5);
      token.trim();
      if (verifyCarHmacChallenge(cfg.deviceSerial, wsClientNonce[num], token, peerIp, now)) {
        wsClientAuthed[num] = true;
        wifiSessionVerified = true;
        String st = buildStatusJson();
        webSocket.sendTXT(num, st);
      } else {
        wsClientAuthed[num] = false;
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
    CarCmdStatus cmdRes = eksekusiPerintah(msg, "ws");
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
