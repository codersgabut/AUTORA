#pragma once

// ============================================================================
// KUNCI PONSEL ANTI-KLONING (berkas ini identik di ketiga firmware)
// ============================================================================
// Kode Perangkat hanya dipakai untuk aktivasi awal / jendela ganti HP.
// Setelah Slot 1 (Ponsel Utama) terisi, seluruh koneksi harian BLE, WebSocket,
// dan HTTP wajib membuktikan kepemilikan kunci unik 120-bit milik ponsel terdaftar.
// Maksimal 2 ponsel: Slot 1 (Utama) & Slot 2 (Cadangan).
// Sebelum #include, definisikan PHN_PREFS dan PHN_READY.

static const uint8_t       PHONE_STORE_MAGIC        = 0x50; // 'P'
static const uint8_t       PHONE_STORE_VER          = 1;
static const uint8_t       PHONE_SLOTS              = 2;
static const uint8_t       PHONE_ID_BYTES           = 4;    // 8 hex chars
static const uint8_t       PHONE_KEY_BYTES          = 15;   // 30 hex chars (muat utuh di upperKey[32])
static const unsigned long PHONE_PAIR_WINDOW_MS     = 60000UL;  // 60 dtk jendela dari Ponsel Utama
static const unsigned long PHONE_RECOVERY_WINDOW_MS = 180000UL; // 3 mnt jendela dari PIN Darurat Pemilik

struct PhoneSlot {
  uint8_t used;
  uint8_t id[PHONE_ID_BYTES];
  uint8_t key[PHONE_KEY_BYTES];
}; // 20 bytes

struct PhoneStore {
  uint8_t   magic;
  uint8_t   ver;
  PhoneSlot slot[PHONE_SLOTS];
}; // 42 bytes

static PhoneStore    phoneStore         = { PHONE_STORE_MAGIC, PHONE_STORE_VER, {} };
static uint8_t       phonePairMode      = 0;  // 0=tutup, 1=ganti Utama, 2=tambah Cadangan
static unsigned long phonePairUntilMs   = 0;
static uint8_t       cmdCallerPhoneSlot = 0;  // 0=legacy/unlocked, 1=Utama, 2=Cadangan

static inline int8_t phnHexNibble(char c) {
  if (c >= '0' && c <= '9') return (int8_t)(c - '0');
  if (c >= 'a' && c <= 'f') return (int8_t)(c - 'a' + 10);
  if (c >= 'A' && c <= 'F') return (int8_t)(c - 'A' + 10);
  return -1;
}

static bool phnParseHexBytes(const char* hex, uint8_t* out, size_t byteLen) {
  if (hex == nullptr || out == nullptr) return false;
  for (size_t i = 0; i < byteLen; i++) {
    int8_t hi = phnHexNibble(hex[i * 2]);
    int8_t lo = phnHexNibble(hex[i * 2 + 1]);
    if (hi < 0 || lo < 0) return false;
    out[i] = (uint8_t)((hi << 4) | lo);
  }
  return true;
}

static void phnFormatHexUpper(const uint8_t* data, size_t byteLen, char* outHex) {
  static const char HEX_U[] = "0123456789ABCDEF";
  for (size_t i = 0; i < byteLen; i++) {
    outHex[i * 2]     = HEX_U[(data[i] >> 4) & 0x0F];
    outHex[i * 2 + 1] = HEX_U[data[i] & 0x0F];
  }
  outHex[byteLen * 2] = '\0';
}

static void phnFormatHexLower(const uint8_t* data, size_t byteLen, char* outHex) {
  static const char HEX_L[] = "0123456789abcdef";
  for (size_t i = 0; i < byteLen; i++) {
    outHex[i * 2]     = HEX_L[(data[i] >> 4) & 0x0F];
    outHex[i * 2 + 1] = HEX_L[data[i] & 0x0F];
  }
  outHex[byteLen * 2] = '\0';
}

static void phnFormatUpperSerial(const char* rawSerial, char outBuf[32]) {
  size_t i = 0;
  if (rawSerial != nullptr) {
    while (rawSerial[i] != '\0' && i < 31) {
      char c = rawSerial[i];
      if (c >= 'a' && c <= 'z') c = (char)(c - 32);
      outBuf[i++] = c;
    }
  }
  outBuf[i] = '\0';
}

static bool phnIsAllZero(const uint8_t* data, size_t len) {
  uint8_t acc = 0;
  for (size_t i = 0; i < len; i++) acc |= data[i];
  return acc == 0;
}

static void phoneKeysSave() {
  phoneStore.magic = PHONE_STORE_MAGIC;
  phoneStore.ver   = PHONE_STORE_VER;
  if (!PHN_READY) return;
  PHN_PREFS.putBytes("phn", &phoneStore, sizeof(phoneStore));
}

static void phoneKeysLoad() {
  memset(&phoneStore, 0, sizeof(phoneStore));
  phoneStore.magic = PHONE_STORE_MAGIC;
  phoneStore.ver   = PHONE_STORE_VER;
  if (!PHN_READY) return;
  if (PHN_PREFS.getBytesLength("phn") == sizeof(phoneStore)) {
    PhoneStore tmp;
    if (PHN_PREFS.getBytes("phn", &tmp, sizeof(tmp)) == sizeof(tmp) &&
        tmp.magic == PHONE_STORE_MAGIC && tmp.ver == PHONE_STORE_VER) {
      for (uint8_t i = 0; i < PHONE_SLOTS; i++) {
        if (tmp.slot[i].used != 1 ||
            phnIsAllZero(tmp.slot[i].id, PHONE_ID_BYTES) ||
            phnIsAllZero(tmp.slot[i].key, PHONE_KEY_BYTES)) {
          memset(&tmp.slot[i], 0, sizeof(PhoneSlot));
        }
      }
      phoneStore = tmp;
    }
  }
}

static inline bool phoneLockActive() {
  return phoneStore.slot[0].used == 1;
}

static inline uint8_t phoneMask() {
  uint8_t m = 0;
  if (phoneStore.slot[0].used == 1) m |= 1U;
  if (phoneStore.slot[1].used == 1) m |= 2U;
  return m;
}

static inline bool phonePairWindowOpen(unsigned long now) {
  return phonePairMode != 0 && phonePairUntilMs != 0 && (long)(phonePairUntilMs - now) > 0;
}

static inline uint8_t phoneActivePairMode(unsigned long now) {
  return phonePairWindowOpen(now) ? phonePairMode : 0;
}

static inline uint16_t phonePairRemainingSec(unsigned long now) {
  if (!phonePairWindowOpen(now)) return 0;
  const unsigned long remMs = (unsigned long)(phonePairUntilMs - now);
  return (uint16_t)((remMs + 999UL) / 1000UL);
}

static void phoneOpenPairWindow(uint8_t mode, unsigned long now) {
  if (mode != 1 && mode != 2) return;
  phonePairMode    = mode;
  phonePairUntilMs = now + PHONE_PAIR_WINDOW_MS;
  if (phonePairUntilMs == 0) phonePairUntilMs = 1;
}

static void phoneOpenRecoveryWindow(unsigned long now) {
  phonePairMode    = 1;
  phonePairUntilMs = now + PHONE_RECOVERY_WINDOW_MS;
  if (phonePairUntilMs == 0) phonePairUntilMs = 1;
}

static void phoneCancelPairWindow() {
  phonePairMode    = 0;
  phonePairUntilMs = 0;
}

static void phoneRevokeBackup() {
  memset(&phoneStore.slot[1], 0, sizeof(PhoneSlot));
  if (phonePairMode == 2) phoneCancelPairWindow();
  phoneKeysSave();
}

static void phoneClearAll() {
  memset(&phoneStore, 0, sizeof(phoneStore));
  phoneStore.magic = PHONE_STORE_MAGIC;
  phoneStore.ver   = PHONE_STORE_VER;
  phoneCancelPairWindow();
  phoneKeysSave();
}

static inline bool phoneCallerIsPrimary() {
  return !phoneLockActive() || cmdCallerPhoneSlot == 1;
}

// Mengembalikan true jika jendela pairing baru saja habis masa berlakunya.
static bool phoneKeysLoop(unsigned long now) {
  if (phonePairMode != 0 && !phonePairWindowOpen(now)) {
    phoneCancelPairWindow();
    return true;
  }
  return false;
}

static int8_t phoneFindSlotById(const uint8_t idBytes[PHONE_ID_BYTES]) {
  for (uint8_t i = 0; i < PHONE_SLOTS; i++) {
    if (phoneStore.slot[i].used != 1) continue;
    uint8_t diff = 0;
    for (uint8_t b = 0; b < PHONE_ID_BYTES; b++) {
      diff |= (uint8_t)(phoneStore.slot[i].id[b] ^ idBytes[b]);
    }
    if (diff == 0) return (int8_t)i;
  }
  return -1;
}

// Memverifikasi argumen setelah "auth2:" -> "<phoneIdHex8>:<sigHex64>"
// outSlot menerima 1 (Utama) atau 2 (Cadangan) jika sah.
static bool phoneVerifyAuth2(const char* serialActive, const char* nonce, const char* arg, uint8_t& outSlot) {
  outSlot = 0;
  if (!phoneLockActive() || serialActive == nullptr || nonce == nullptr || nonce[0] == '\0' || arg == nullptr) {
    return false;
  }
  if (strlen(arg) != 73 || arg[8] != ':') return false;
  uint8_t idBytes[PHONE_ID_BYTES];
  if (!phnParseHexBytes(arg, idBytes, PHONE_ID_BYTES)) return false;
  const int8_t idx = phoneFindSlotById(idBytes);
  if (idx < 0) return false;

  char serialUpper[32];
  phnFormatUpperSerial(serialActive, serialUpper);
  char msg[80];
  int mLen = snprintf(msg, sizeof(msg), "%s:%s", serialUpper, nonce);
  if (mLen <= 0 || mLen >= (int)sizeof(msg)) return false;

  char keyHex[PHONE_KEY_BYTES * 2 + 1];
  phnFormatHexUpper(phoneStore.slot[idx].key, PHONE_KEY_BYTES, keyHex);
  char expectedHex[65];
  computeHmacSha256HexUpperKey(keyHex, msg, expectedHex);
  if (!constantTimeEqualsIgnoreCaseHex(arg + 9, expectedHex, 64)) return false;
  outSlot = (uint8_t)(idx + 1);
  return true;
}

// Memverifikasi & menyimpan pendaftaran kunci ponsel setelah "bind:" -> "<slotMode>:<phoneIdHex8>:<maskedKeyHex30>:<proofHex64>"
// Mengembalikan 0=sah, 1=jendela tertutup / ditolak (PHONE_LOCKED), 2=bukti salah / format tidak valid (UNAUTHORIZED)
static uint8_t phoneProcessBind(const char* serialActive, const char* nonce, const char* arg, unsigned long now, uint8_t& outSlot) {
  outSlot = 0;
  if (serialActive == nullptr || serialActive[0] == '\0' || nonce == nullptr || nonce[0] == '\0' || arg == nullptr) {
    return 2;
  }
  if (strlen(arg) != 106 || arg[1] != ':' || arg[10] != ':' || arg[41] != ':') return 2;
  if (arg[0] != '1' && arg[0] != '2') return 2;
  const uint8_t slotMode = (uint8_t)(arg[0] - '0');

  const bool windowOpen = phonePairWindowOpen(now);
  const bool allowed = (slotMode == 1 && !phoneLockActive()) ||
                       (slotMode == 1 && phonePairMode == 1 && windowOpen) ||
                       (slotMode == 2 && phonePairMode == 2 && windowOpen && phoneLockActive());
  if (!allowed) return 1;

  uint8_t idBytes[PHONE_ID_BYTES];
  uint8_t maskedBytes[PHONE_KEY_BYTES];
  if (!phnParseHexBytes(arg + 2, idBytes, PHONE_ID_BYTES)) return 2;
  if (!phnParseHexBytes(arg + 11, maskedBytes, PHONE_KEY_BYTES)) return 2;
  if (phnIsAllZero(idBytes, PHONE_ID_BYTES)) return 2;

  // Slot 2 tidak boleh memakai ID yang sama dengan Slot 1
  if (slotMode == 2 && phoneFindSlotById(idBytes) == 0) return 2;

  char idUpper[PHONE_ID_BYTES * 2 + 1];
  char maskedLower[PHONE_KEY_BYTES * 2 + 1];
  phnFormatHexUpper(idBytes, PHONE_ID_BYTES, idUpper);
  phnFormatHexLower(maskedBytes, PHONE_KEY_BYTES, maskedLower);

  char proofMsg[128];
  int pLen = snprintf(proofMsg, sizeof(proofMsg), "bind:%s:%u:%s:%s", nonce, (unsigned int)slotMode, idUpper, maskedLower);
  if (pLen <= 0 || pLen >= (int)sizeof(proofMsg)) return 2;

  char expectedProof[65];
  computeHmacSha256HexUpperKey(serialActive, proofMsg, expectedProof);
  if (!constantTimeEqualsIgnoreCaseHex(arg + 42, expectedProof, 64)) return 2;

  char maskMsg[64];
  int mkLen = snprintf(maskMsg, sizeof(maskMsg), "bind:%s", nonce);
  if (mkLen <= 0 || mkLen >= (int)sizeof(maskMsg)) return 2;
  char maskHex[65];
  computeHmacSha256HexUpperKey(serialActive, maskMsg, maskHex);
  uint8_t maskBytes[PHONE_KEY_BYTES];
  if (!phnParseHexBytes(maskHex, maskBytes, PHONE_KEY_BYTES)) return 2;

  uint8_t rawKey[PHONE_KEY_BYTES];
  for (size_t i = 0; i < PHONE_KEY_BYTES; i++) {
    rawKey[i] = (uint8_t)(maskedBytes[i] ^ maskBytes[i]);
  }
  if (phnIsAllZero(rawKey, PHONE_KEY_BYTES)) return 2;

  const uint8_t idx = (uint8_t)(slotMode - 1);
  phoneStore.slot[idx].used = 1;
  memcpy(phoneStore.slot[idx].id, idBytes, PHONE_ID_BYTES);
  memcpy(phoneStore.slot[idx].key, rawKey, PHONE_KEY_BYTES);
  memset(rawKey, 0, sizeof(rawKey));
  phoneCancelPairWindow();
  phoneKeysSave();
  outSlot = slotMode;
  return 0;
}

// Memverifikasi tanda tangan HTTP per-ponsel saat phoneLockActive().
// msg = UPPER(serial) + ":" + LOWER(nonce) + ":" + LOWER(normCmd)
static bool phoneVerifyHttpHmac(const char* serialActive, const char* nonceLower, const char* normCmdLower, const char* phoneIdHeader, const char* sigHex, uint8_t& outSlot) {
  outSlot = 0;
  if (serialActive == nullptr || nonceLower == nullptr || normCmdLower == nullptr ||
      phoneIdHeader == nullptr || sigHex == nullptr) {
    return false;
  }
  if (strlen(phoneIdHeader) != 8 || strlen(sigHex) != 64) return false;
  uint8_t idBytes[PHONE_ID_BYTES];
  if (!phnParseHexBytes(phoneIdHeader, idBytes, PHONE_ID_BYTES)) return false;
  const int8_t idx = phoneFindSlotById(idBytes);
  if (idx < 0) return false;

  char serialUpper[32];
  phnFormatUpperSerial(serialActive, serialUpper);
  String msg;
  msg.reserve(strlen(serialUpper) + strlen(nonceLower) + strlen(normCmdLower) + 4);
  msg += serialUpper;
  msg += ':';
  msg += nonceLower;
  msg += ':';
  msg += normCmdLower;

  char keyHex[PHONE_KEY_BYTES * 2 + 1];
  phnFormatHexUpper(phoneStore.slot[idx].key, PHONE_KEY_BYTES, keyHex);
  char expectedHex[65];
  computeHmacSha256HexUpperKey(keyHex, msg.c_str(), expectedHex);
  if (!constantTimeEqualsIgnoreCaseHex(sigHex, expectedHex, 64)) return false;
  outSlot = (uint8_t)(idx + 1);
  return true;
}

// Menurunkan kunci sesi 120-bit (30 karakter hex huruf BESAR) untuk tanda tangan per perintah.
// Rumus identik dengan ProtocolAuthUtils.deriveSessionKey() di aplikasi Android.
static bool sessionDeriveKey(const char* serialActive, uint8_t phoneSlot, const char* nonce, char outSessionKey[31]) {
  outSessionKey[0] = '\0';
  if (nonce == nullptr || nonce[0] == '\0') return false;

  char baseKey[32];
  if (phoneSlot >= 1 && phoneSlot <= PHONE_SLOTS && phoneStore.slot[phoneSlot - 1].used == 1) {
    phnFormatHexUpper(phoneStore.slot[phoneSlot - 1].key, PHONE_KEY_BYTES, baseKey);
  } else if (serialActive != nullptr && serialActive[0] != '\0') {
    phnFormatUpperSerial(serialActive, baseKey);
  } else {
    return false;
  }

  char msg[48];
  msg[0] = 's';
  msg[1] = 'k';
  msg[2] = ':';
  size_t i = 0;
  while (nonce[i] != '\0' && i < 40) {
    char c = nonce[i];
    if (c >= 'A' && c <= 'Z') c = (char)(c + 32);
    msg[3 + i] = c;
    i++;
  }
  msg[3 + i] = '\0';

  char fullHex[65];
  computeHmacSha256HexUpperKey(baseKey, msg, fullHex);
  for (size_t j = 0; j < 30; j++) {
    char c = fullHex[j];
    if (c >= 'a' && c <= 'z') c = (char)(c - 32);
    outSessionKey[j] = c;
  }
  outSessionKey[30] = '\0';

  memset(baseKey, 0, sizeof(baseKey));
  memset(fullHex, 0, sizeof(fullHex));
  return true;
}

// Memverifikasi & membuka bungkus perintah "sig:<seq>:<macHex32>:<payload>".
// Menolak perintah polos, urutan mundur/duplikat (anti-replay), dan MAC tidak cocok.
static bool sessionVerifyAndUnwrapCmd(const char sessionKey[31], uint32_t& lastSeq, String& inOutCmd) {
  if (sessionKey == nullptr || sessionKey[0] == '\0') return false;
  if (!startsWithIgnoreCase(inOutCmd, "sig:")) return false;

  const int c1 = inOutCmd.indexOf(':', 4);
  if (c1 <= 4) return false;
  const int c2 = inOutCmd.indexOf(':', c1 + 1);
  if (c2 != c1 + 33) return false;
  if (c2 + 1 >= (int)inOutCmd.length()) return false;

  unsigned long long seqVal = 0;
  char seqBuf[12];
  const int seqLen = c1 - 4;
  if (seqLen <= 0 || seqLen > 10) return false;
  for (int i = 0; i < seqLen; i++) {
    const char c = inOutCmd[4 + i];
    if (c < '0' || c > '9') return false;
    seqVal = (seqVal * 10ULL) + (unsigned long long)(c - '0');
    if (seqVal > 0xFFFFFFFFULL) return false;
    seqBuf[i] = c;
  }
  seqBuf[seqLen] = '\0';
  if (seqVal == 0ULL || (uint32_t)seqVal <= lastSeq) return false;

  char macBuf[33];
  for (int i = 0; i < 32; i++) {
    const char c = inOutCmd[c1 + 1 + i];
    if (phnHexNibble(c) < 0) return false;
    macBuf[i] = c;
  }
  macBuf[32] = '\0';

  String payload = inOutCmd.substring(c2 + 1);
  String macInput;
  macInput.reserve(18 + payload.length());
  macInput += "cmd:";
  macInput += seqBuf;
  macInput += ':';
  macInput += payload;

  char expectedFull[65];
  computeHmacSha256HexUpperKey(sessionKey, macInput.c_str(), expectedFull);
  expectedFull[32] = '\0';
  if (!constantTimeEqualsIgnoreCaseHex(macBuf, expectedFull, 32)) return false;

  lastSeq = (uint32_t)seqVal;
  inOutCmd = payload;
  return true;
}

