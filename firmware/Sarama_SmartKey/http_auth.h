#pragma once

// ============================================================================
// TANDA TANGAN HTTP HMAC-SHA256 ANTI-REPLAY (berkas ini identik di ketiga firmware)
// GET /auth/nonce memberi nonce sekali pakai; perintah membawa X-Auth-Nonce dan X-Auth-Sig.
// Saat Kunci Ponsel aktif, X-Auth-Phone wajib cocok dengan ponsel terdaftar.
// Kode Perangkat adalah kunci aktivasi/HMAC, tidak pernah muncul di URL.
// ============================================================================

static const uint8_t       HTTP_NONCE_SLOTS  = 8;
static const unsigned long HTTP_NONCE_TTL_MS = 60000UL;
struct HttpNonceSlot {
  char          nonce[33];
  unsigned long issuedAtMs;
};
static HttpNonceSlot httpNonceRing[HTTP_NONCE_SLOTS] = {};
static uint8_t       httpNonceWriteIdx = 0;
static uint8_t       httpLastAuthedPhoneSlot = 0;

static void sendHttpJson(int code, const String& json) {
  server.sendHeader(F("Connection"), F("close"));
  server.send(code, F("application/json"), json);
}

static void issueHttpNonce(char outHex[33]) {
  generateRandomNonceHex(outHex);
  uint8_t idx = httpNonceWriteIdx % HTTP_NONCE_SLOTS;
  httpNonceWriteIdx = (uint8_t)((idx + 1) % HTTP_NONCE_SLOTS);
  memcpy(httpNonceRing[idx].nonce, outHex, 33);
  httpNonceRing[idx].issuedAtMs = millis();
}

static void handleHttpAuthNonce() {
  unsigned long now = millis();
  if (isAuthLocked(httpPeerIp(), now)) {
    sendHttpJson(429, F("{\"error\":\"RATE_LIMITED\",\"message\":\"Tunggu 20 detik.\"}"));
    return;
  }
  static uint32_t lastNonceIp = 0;
  static unsigned long lastNonceAtMs = 0;
  const uint32_t callerIp = httpPeerIp();
  if (lastNonceAtMs != 0 && callerIp == lastNonceIp && elapsedSince(now, lastNonceAtMs) < 250UL) {
    sendHttpJson(429, F("{\"error\":\"RATE_LIMITED\",\"message\":\"Terlalu cepat.\"}"));
    return;
  }
  lastNonceIp = callerIp;
  lastNonceAtMs = (now == 0) ? 1UL : now;
  char nonceHex[33];
  issueHttpNonce(nonceHex);
  server.sendHeader(F("X-Next-Nonce"), nonceHex);
  String body;
  body.reserve(112);
  body += F("{\"nonce\":\"");
  body += nonceHex;
  body += F("\",\"phoneLock\":");
  body += phoneLockActive() ? F("true") : F("false");
  body += F(",\"phonePairMode\":");
  body += String((unsigned int)phoneActivePairMode(now));
  body += '}';
  sendHttpJson(200, body);
}

// Hasil verifikasi tanda tangan HTTP: 0=sah, 1=terkunci rate-limit, 2=header kurang, 3=nonce tidak berlaku,
// 4=tanda tangan salah, 5=ponsel tidak terdaftar (PHONE_LOCKED).
// Tidak mengirim respons, sehingga aman dipanggil dari callback upload OTA.
static uint8_t cekHttpHmac(const String& rawCmdPath, char freshNonce[33]) {
  freshNonce[0] = '\0';
  httpLastAuthedPhoneSlot = 0;
  unsigned long now = millis();
  const uint32_t peerIp = httpPeerIp();
  if (isAuthLocked(peerIp, now)) return 1;
  const char* serialActive = activeSerialPrefix();
  if (!REQUIRE_SERIAL_LOCK || strlen(serialActive) == 0) return 0;
  String nonceStr = server.header("X-Auth-Nonce");
  String sigStr   = server.header("X-Auth-Sig");
  String phoneHdr = server.header("X-Auth-Phone");
  nonceStr.trim();
  sigStr.trim();
  phoneHdr.trim();
  if (nonceStr.length() != 32 || sigStr.length() != 64) {
    recordAuthFailure(peerIp, now);
    return 2;
  }
  int matchedSlot = -1;
  for (uint8_t i = 0; i < HTTP_NONCE_SLOTS; i++) {
    if (httpNonceRing[i].nonce[0] != '\0' &&
        elapsedSince(now, httpNonceRing[i].issuedAtMs) <= HTTP_NONCE_TTL_MS &&
        constantTimeEqualsIgnoreCaseHex(httpNonceRing[i].nonce, nonceStr.c_str(), 32)) {
      matchedSlot = (int)i;
      break;
    }
  }
  if (matchedSlot < 0) {
    issueHttpNonce(freshNonce);
    return 3;
  }
  String normCmd = rawCmdPath;
  while (normCmd.startsWith("/")) normCmd.remove(0, 1);
  normCmd.trim();
  normCmd.toLowerCase();
  String nonceLower = nonceStr;
  nonceLower.toLowerCase();

  if (phoneLockActive()) {
    uint8_t authedSlot = 0;
    if (phoneHdr.length() != 8 || !phoneVerifyHttpHmac(serialActive, nonceLower.c_str(), normCmd.c_str(), phoneHdr.c_str(), sigStr.c_str(), authedSlot)) {
      recordAuthFailure(peerIp, now);
      return 5;
    }
    httpLastAuthedPhoneSlot = authedSlot;
  } else {
    String msg = nonceLower;
    msg += ':';
    msg += normCmd;
    char expectedHex[65];
    computeHmacSha256HexUpperKey(serialActive, msg.c_str(), expectedHex);
    if (!constantTimeEqualsIgnoreCaseHex(sigStr.c_str(), expectedHex, 64)) {
      recordAuthFailure(peerIp, now);
      return 4;
    }
  }
  httpNonceRing[matchedSlot].nonce[0] = '\0';
  httpNonceRing[matchedSlot].issuedAtMs = 0;
  resetAuthFailures(peerIp);
  issueHttpNonce(freshNonce);
  return 0;
}

static bool verifyAndConsumeHttpHmac(const String& rawCmdPath) {
  char freshNonce[33];
  const uint8_t res = cekHttpHmac(rawCmdPath, freshNonce);
  if (freshNonce[0] != '\0') server.sendHeader(F("X-Next-Nonce"), freshNonce);
  switch (res) {
    case 0:  return true;
    case 1:  sendHttpJson(429, F("{\"error\":\"RATE_LIMITED\",\"message\":\"Tunggu 20 detik.\"}")); break;
    case 2:  sendHttpJson(401, F("{\"error\":\"HMAC_REQUIRED\",\"message\":\"Header X-Auth-Nonce & X-Auth-Sig wajib valid.\"}")); break;
    case 3:  sendHttpJson(401, F("{\"error\":\"NONCE_INVALID\",\"message\":\"Nonce kedaluwarsa atau sudah terpakai.\"}")); break;
    case 5:  sendHttpJson(403, F("{\"error\":\"PHONE_LOCKED\",\"message\":\"Kendaraan terkunci ke ponsel terdaftar.\"}")); break;
    default: sendHttpJson(401, F("{\"error\":\"HMAC_INVALID\",\"message\":\"Tanda tangan HMAC tidak valid.\"}")); break;
  }
  return false;
}

// POST setup/wifi/<digest>: digest = HMAC(Kode Perangkat, ssid \n pass \n newSerial) ikut ditandatangani sebagai bagian path,
// sehingga isi form tidak bisa diganti di tengah jalan.
static bool signedWifiBodyMatches(const String& digestHex) {
  if (digestHex.length() != 64) return false;
  String msg = server.arg("ssid");
  msg += '\n';
  msg += server.arg("pass");
  msg += '\n';
  msg += server.arg("newSerial");
  char expectedHex[65];
  computeHmacSha256HexUpperKey(activeSerialPrefix(), msg.c_str(), expectedHex);
  return constantTimeEqualsIgnoreCaseHex(digestHex.c_str(), expectedHex, 64);
}

// Upload OTA hanya sah bila MD5 berkas ikut ditandatangani (path bertanda tangan: ota/<md5>)
static bool otaUploadSah(String& md5Hex) {
  md5Hex = server.header("X-Firmware-MD5");
  md5Hex.trim();
  md5Hex.toLowerCase();
  char freshNonce[33];
  return isValidMd5Hex32(md5Hex) && cekHttpHmac(String(F("ota/")) + md5Hex, freshNonce) == 0;
}
