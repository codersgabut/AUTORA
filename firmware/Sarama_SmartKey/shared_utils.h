#pragma once
#include <Arduino.h>

// ============================================================================
// FUNGSI BANTU BERSAMA (berkas ini identik di ketiga firmware)
// ============================================================================

// Tahan terhadap startMs yang dicatat sesaat setelah "now" diambil: hasilnya 0, bukan angka raksasa yang memicu timer seketika
inline unsigned long elapsedSince(unsigned long now, unsigned long startMs) {
  const unsigned long futureSkew = (unsigned long)(startMs - now);
  if (futureSkew > 0UL && futureSkew <= 60000UL) return 0UL;
  return (unsigned long)(now - startMs);
}

inline uint16_t computeCrc16Ccitt(const uint8_t* data, size_t len) {
  uint16_t crc = 0xFFFFU;
  for (size_t i = 0; i < len; i++) {
    crc ^= (uint16_t)data[i] << 8;
    for (uint8_t bit = 0; bit < 8; bit++) {
      crc = (crc & 0x8000U) ? (uint16_t)((crc << 1) ^ 0x1021U) : (uint16_t)(crc << 1);
    }
  }
  return crc;
}

inline void copySafeCString(char* dst, size_t dstSize, const char* src) {
  if (dstSize == 0) return;
  if (src == nullptr) {
    dst[0] = '\0';
    return;
  }
  strncpy(dst, src, dstSize - 1);
  dst[dstSize - 1] = '\0';
}

inline bool isAsciiAlnum(char c) {
  return (c >= '0' && c <= '9') || (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z');
}

inline bool startsWithIgnoreCase(const String& text, const char* prefix) {
  const size_t n = strlen(prefix);
  if (text.length() < n) return false;
  for (size_t i = 0; i < n; i++) {
    char a = text[i];
    char b = prefix[i];
    if (a >= 'A' && a <= 'Z') a = (char)(a + 32);
    if (b >= 'A' && b <= 'Z') b = (char)(b + 32);
    if (a != b) return false;
  }
  return true;
}

inline bool constantTimeEqualsIgnoreCaseHex(const char* a, const char* b, size_t len) {
  if (a == nullptr || b == nullptr) return false;
  uint8_t diff = 0;
  for (size_t i = 0; i < len; i++) {
    char ca = a[i];
    char cb = b[i];
    if (ca == '\0' || cb == '\0') return false;
    if (ca >= 'A' && ca <= 'F') ca = (char)(ca + 32);
    if (cb >= 'A' && cb <= 'F') cb = (char)(cb + 32);
    diff |= (uint8_t)(ca ^ cb);
  }
  return (diff == 0) && (a[len] == '\0') && (b[len] == '\0');
}

inline bool isValidMd5Hex32(const String& s) {
  if (s.length() != 32) return false;
  for (size_t i = 0; i < 32; i++) {
    const char c = s[i];
    if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F'))) return false;
  }
  return true;
}

inline String sanitizeAckIdToken(const String& raw) {
  String clean;
  clean.reserve(16);
  for (size_t i = 0; i < raw.length() && clean.length() < 16; i++) {
    const char c = raw[i];
    if (isAsciiAlnum(c) || c == '_' || c == '-') clean += c;
  }
  return clean;
}

// Memisahkan "perintah|ackId": cmd menjadi perintah saja, hasilnya ackId yang sudah dibersihkan
inline String pisahkanAckId(String& cmd) {
  const int sep = cmd.indexOf('|');
  if (sep < 0) return String();
  const String ackId = sanitizeAckIdToken(cmd.substring(sep + 1));
  cmd = cmd.substring(0, sep);
  cmd.trim();
  return ackId;
}

inline bool isValidSerialString(const char* s) {
  if (s == nullptr) return false;
  const size_t len = strlen(s);
  if (len < 8 || len > 20) return false;
  for (size_t i = 0; i < len; i++) {
    if (!isAsciiAlnum(s[i])) return false;
  }
  return true;
}

inline void formatMaskedSerialHint(const char* sn, char* outBuf, size_t outSize) {
  const size_t len = (sn != nullptr) ? strlen(sn) : 0;
  if (len == 0 || outSize < 2) {
    if (outSize > 0) outBuf[0] = '\0';
    return;
  }
  if (len <= 3) snprintf(outBuf, outSize, "%c***", sn[0]);
  else          snprintf(outBuf, outSize, "%c%c***%c", sn[0], sn[1], sn[len - 1]);
}

inline String jsonEscapeSimple(const String& src) {
  String out;
  out.reserve(src.length() + 8);
  for (size_t i = 0; i < src.length(); i++) {
    const char c = src[i];
    if (c == '\\' || c == '"') {
      out += '\\';
      out += c;
    } else if (c >= 0x20) {
      out += c;
    }
  }
  return out;
}
