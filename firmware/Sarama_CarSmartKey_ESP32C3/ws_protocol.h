#pragma once
#include <Arduino.h>
#include <WiFi.h>
#include <WebSocketsServer.h>
#include "config.h"
#include "crypto_auth.h"
#include "state_globals.h"
#include "car_storage.h"
#include "car_actions.h"

static inline void enforceWsUnauthTimeout(unsigned long now) {
  if (!REQUIRE_SERIAL_LOCK) return;
  for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
    if (!wsClientAuthed[i] && wsClientConnectedMs[i] != 0 && elapsedSince(now, wsClientConnectedMs[i]) >= 8000UL) {
      wsClientConnectedMs[i] = 0;
      wsClientNonce[i][0] = '\0';
      webSocket.disconnect(i);
    }
  }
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
      Serial.println(F("[WS] Koneksi putus saat starter aktif -> hentikan starter segera."));
      aksiLepasStarter();
    }
  } else if (type == WStype_TEXT) {
    String msg((const char*)payload, length);
    msg.trim();
    unsigned long now = millis();
    if (isAuthLocked(now)) {
      webSocket.sendTXT(num, "{\"type\":\"error\",\"code\":\"RATE_LIMITED\",\"message\":\"Tunggu 20 detik.\"}");
      wsClientAuthed[num] = false;
      webSocket.disconnect(num);
      return;
    }

    if (msg.startsWith("auth:") || msg.startsWith("AUTH:")) {
      String token = msg.substring(5);
      token.trim();
      char expectedHex[65];
      computeHmacSha256Hex(cfg.deviceSerial, wsClientNonce[num], expectedHex);
      if (wsClientNonce[num][0] != '\0' && token.length() == 64 && constantTimeEqualsHex(token.c_str(), expectedHex, 64)) {
        resetAuthFailures();
        wsClientAuthed[num] = true;
        wsClientNonce[num][0] = '\0';
        String st = buildStatusJson();
        webSocket.sendTXT(num, st);
      } else {
        recordAuthFailure(now);
        webSocket.sendTXT(num, "{\"type\":\"error\",\"code\":\"UNAUTHORIZED\"}");
      }
      return;
    }

    if (!wsClientAuthed[num]) {
      recordAuthFailure(now);
      webSocket.sendTXT(num, "{\"type\":\"error\",\"code\":\"AUTH_REQUIRED\"}");
      return;
    }

    String ackId = "";
    int sepIdx = msg.indexOf('|');
    if (sepIdx >= 0) {
      ackId = sanitizeAckIdToken(msg.substring(sepIdx + 1));
      msg = msg.substring(0, sepIdx);
      msg.trim();
    }

    if (msg.equalsIgnoreCase("sistem/info")) {
      String hs = buildCarHandshakeJson();
      webSocket.sendTXT(num, hs);
      return;
    }

    wsActiveReplyClient = (int8_t)num;
    wsActiveReplyAckId  = (ackId.length() > 0) ? ackId.c_str() : nullptr;
    wsAckReplySent      = false;
    eksekusiPerintah(msg);
    wsActiveReplyClient = -1;
    wsActiveReplyAckId  = nullptr;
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
