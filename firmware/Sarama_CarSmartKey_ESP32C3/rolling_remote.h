#pragma once

// ============================================================================
// REMOTE ROLLING CODE HCS300/HCS301 (KEELOQ, 433,92 MHz) — berdampingan dengan rc-switch di pin yang sama
// ============================================================================
// Setiap tekan mengirim kode baru yang terenkripsi, jadi kode yang direkam lalu diputar ulang selalu ditolak.
// Kunci 64-bit TIDAK ditanam di firmware (berkas .bin bisa dibongkar): tiap set remote punya kunci acak sendiri yang
// dimasukkan pemilik lewat aplikasi saat pendaftaran, lalu disimpan di NVS modul.
// Berkas ini identik untuk motor dan mobil. Sebelum #include, definisikan ROLL_PIN, ROLL_RC, ROLL_PREFS, ROLL_READY.

static const uint8_t       ROLL_SLOTS            = 2;
static const unsigned long ROLL_HOLD_GAP_MS      = 450UL;   // Paket sama yang berulang = tombol masih ditahan
static const unsigned long ROLL_LEARN_TIMEOUT_MS = 45000UL;
static const uint16_t      ROLL_WINDOW           = 16;      // Selisih hitungan yang langsung diterima
static const unsigned long ROLL_RESYNC_TIMEOUT_MS = 10000UL; // 2 tekan resync wajib berurutan dalam 10 dtk
static const uint16_t      ROLL_RESYNC_MAX_JUMP   = 512U;    // Batasi lompatan counter anti-RollJam
static const uint32_t      ROLL_CODE_BASE        = 0xF0A1C300UL; // Kode semu untuk logika tombol; dari udara selalu ditolak

struct RollSlot {
  uint64_t key;
  uint32_t serial;
  uint16_t counter;
  uint16_t disc;
  uint8_t  btn[4]; // Kode tombol 1 LOCK, 2 UNLOCK, 3 CARI, 4 START
  uint8_t  used;
};

static RollSlot rollSlot[ROLL_SLOTS] = {};
static bool     rollBattLow  = false;
static uint8_t  rollLearnStep = 0;           // 0 = tidak mendaftar, 1..4 = menunggu tombol ke-n
static RollSlot rollLearn     = {};
static unsigned long rollLearnMs = 0;

static inline uint32_t rollCode(uint8_t button)  { return ROLL_CODE_BASE + button; }
static inline bool     isRollCode(uint32_t code) { return (code & 0xFFFFFF00UL) == ROLL_CODE_BASE; }

static uint8_t rollCount() {
  uint8_t n = 0;
  for (uint8_t i = 0; i < ROLL_SLOTS; i++) if (rollSlot[i].used) n++;
  return n;
}

// Bit 0 = remote Utama, bit 1 = remote Cadangan
static uint8_t rollMask() {
  uint8_t mask = 0;
  for (uint8_t i = 0; i < ROLL_SLOTS; i++) if (rollSlot[i].used) mask |= (uint8_t)(1U << i);
  return mask;
}

// --- KeeLoq ---
static inline uint32_t klNlf(uint32_t x, uint8_t a, uint8_t b, uint8_t c, uint8_t d, uint8_t e) {
  const uint32_t i = ((x >> a) & 1U) | (((x >> b) & 1U) << 1) | (((x >> c) & 1U) << 2) | (((x >> d) & 1U) << 3) | (((x >> e) & 1U) << 4);
  return (0x3A5C742EUL >> i) & 1U;
}

static uint32_t keeloqDecrypt(uint32_t data, uint64_t key) {
  for (uint16_t r = 0; r < 528; r++) {
    const uint32_t k = (uint32_t)(key >> ((15U - r) & 63U)) & 1U;
    data = (data << 1) ^ (((data >> 31) ^ (data >> 15) ^ k ^ klNlf(data, 0, 8, 19, 25, 30)) & 1U);
  }
  return data;
}

// Remote yang diprogram pabrik dengan "normal learning" memakai kunci turunan dari nomor serinya
static uint64_t keeloqDeriveKey(uint32_t serial, uint64_t manufacturerKey) {
  const uint32_t lo = keeloqDecrypt((serial & 0x0FFFFFFFUL) | 0x20000000UL, manufacturerKey);
  const uint32_t hi = keeloqDecrypt((serial & 0x0FFFFFFFUL) | 0x60000000UL, manufacturerKey);
  return ((uint64_t)hi << 32) | lo;
}

// --- Penerima pulsa: preamble 50% -> header 10 TE LOW -> 66 bit (HIGH 1 TE = 1, HIGH 2 TE = 0, LSB dulu) ---
struct RollFrame { uint32_t hop; uint32_t fix; uint8_t stat; };
static volatile RollFrame rollQueue[4];
static volatile uint8_t   rollHead = 0, rollTail = 0;
static volatile uint32_t  rollLastUs = 0, rollTe = 0, rollPreSum = 0, rollWord[3] = {0, 0, 0};
static volatile uint16_t  rollPre = 0;
static volatile int8_t    rollBit = -1;

static void IRAM_ATTR rollEdge() {
  const uint32_t t = micros();
  const uint32_t d = t - rollLastUs; // Lama level SEBELUM tepi ini
  rollLastUs = t;
  const bool high = digitalRead(ROLL_PIN) == HIGH;

  if (rollBit < 0) {
    if (d >= 130U && d <= 700U) {
      rollPre = rollPre + 1;
      rollPreSum = rollPreSum + d;
      return;
    }
    const uint32_t te = (rollPre >= 16U) ? rollPreSum / rollPre : 0U;
    if (high && te != 0U && d >= te * 7U && d <= te * 14U) {
      rollTe = d / 10U;
      rollWord[0] = 0; rollWord[1] = 0; rollWord[2] = 0;
      rollBit = 0;
    }
    rollPre = 0;
    rollPreSum = 0;
    return;
  }

  if (d < rollTe / 2U || d > (rollTe * 11U) / 4U) { // Pulsa rusak -> buang seluruh paket
    rollBit = -1;
    return;
  }
  if (high) return;
  const uint8_t bit = (uint8_t)rollBit;
  if (d < (rollTe * 3U) / 2U) rollWord[bit >> 5] = rollWord[bit >> 5] | (1UL << (bit & 31U));
  if (bit < 65U) {
    rollBit = (int8_t)(bit + 1U);
    return;
  }
  rollBit = -1;
  const uint8_t next = (uint8_t)((rollHead + 1U) & 3U);
  if (next == rollTail) return;
  rollQueue[rollHead].hop  = rollWord[0];
  rollQueue[rollHead].fix  = rollWord[1];
  rollQueue[rollHead].stat = (uint8_t)rollWord[2];
  rollHead = next;
}

// rc-switch hanya mengizinkan satu interrupt per pin dan menyembunyikan fungsinya. Instansiasi templat eksplisit adalah cara
// C++ yang sah untuk mengambil alamatnya, sehingga satu interrupt bisa melayani remote lama dan rolling code.
typedef void (*RfIsr)();
RfIsr rcSwitchIsr();
template <RfIsr F> struct RcIsrAccess { friend RfIsr rcSwitchIsr() { return F; } };
template struct RcIsrAccess<&RCSwitch::handleInterrupt>;
static RfIsr rcIsr = nullptr;

static void IRAM_ATTR rfEdgeIsr() {
  rollEdge();
  if (rcIsr != nullptr) rcIsr();
}

static void rfAttachReceiver() {
  rcIsr = rcSwitchIsr();
  ROLL_RC.enableReceive(digitalPinToInterrupt(ROLL_PIN));
  attachInterrupt(digitalPinToInterrupt(ROLL_PIN), rfEdgeIsr, CHANGE);
}

// --- Penyimpanan ---
static void rollSave() {
  if (ROLL_READY) ROLL_PREFS.putBytes("roll", rollSlot, sizeof(rollSlot));
}

static void rollLoad() {
  if (ROLL_READY && ROLL_PREFS.getBytesLength("roll") == sizeof(rollSlot)) {
    ROLL_PREFS.getBytes("roll", rollSlot, sizeof(rollSlot));
  }
}

// nullptr = semua remote, "1" = Utama, "2" = Cadangan
static bool rollErase(const char* pilihan) {
  if (pilihan == nullptr) memset(rollSlot, 0, sizeof(rollSlot));
  else if ((pilihan[0] == '1' || pilihan[0] == '2') && pilihan[1] == '\0') memset(&rollSlot[pilihan[0] - '1'], 0, sizeof(RollSlot));
  else return false;
  rollLearnStep = 0;
  rollBattLow = false;
  rollSave();
  return true;
}

// "0123456789ABCDEF" -> mulai pendaftaran. false = kunci salah format atau slot penuh.
static bool rollStartLearn(const char* hex16, unsigned long now) {
  if (hex16 == nullptr || strlen(hex16) != 16 || rollCount() >= ROLL_SLOTS) return false;
  uint64_t key = 0;
  for (uint8_t i = 0; i < 16; i++) {
    const char c = hex16[i];
    uint8_t v;
    if (c >= '0' && c <= '9') v = (uint8_t)(c - '0');
    else if (c >= 'A' && c <= 'F') v = (uint8_t)(c - 'A' + 10);
    else if (c >= 'a' && c <= 'f') v = (uint8_t)(c - 'a' + 10);
    else return false;
    key = (key << 4) | v;
  }
  if (key == 0ULL || key == 0xFFFFFFFFFFFFFFFFULL) return false; // Remote kosong yang belum diprogram
  memset(&rollLearn, 0, sizeof(rollLearn));
  rollLearn.key = key;
  rollLearnStep = 1;
  rollLearnMs   = now;
  return true;
}

enum RollResult : uint8_t { ROLL_NONE = 0, ROLL_BTN1, ROLL_BTN2, ROLL_BTN3, ROLL_BTN4, ROLL_LEARN_OK, ROLL_LEARN_DONE, ROLL_LEARN_FAIL, ROLL_REPLAY };

static bool rollMatches(uint32_t dec, uint32_t fix) { return (dec >> 28) == (fix >> 28); }

static RollResult rollLearnFrame(uint32_t hop, uint32_t fix, unsigned long now) {
  const uint32_t serial = fix & 0x0FFFFFFFUL;
  const uint8_t  btn    = (uint8_t)(fix >> 28);
  if (rollLearnStep == 1) {
    for (uint8_t i = 0; i < ROLL_SLOTS; i++) if (rollSlot[i].used && rollSlot[i].serial == serial) return ROLL_NONE;
    const uint64_t derived = keeloqDeriveKey(serial, rollLearn.key);
    uint32_t dec = keeloqDecrypt(hop, rollLearn.key);
    const uint16_t low10 = (uint16_t)(serial & 0x3FFU);
    if (!rollMatches(dec, fix) || ((dec >> 16) & 0x3FFU) != low10) {
      const uint32_t dec2 = keeloqDecrypt(hop, derived);
      if (rollMatches(dec2, fix) && ((dec2 >> 16) & 0x3FFU) == low10) {
        rollLearn.key = derived;
        dec = dec2;
      } else if (!rollMatches(dec, fix)) {
        return ROLL_NONE; // Kunci tidak cocok dengan remote ini
      }
    }
    rollLearn.serial  = serial;
    rollLearn.disc    = (uint16_t)((dec >> 16) & 0x3FFU);
    rollLearn.counter = (uint16_t)dec;
  } else {
    if (serial != rollLearn.serial) return ROLL_NONE;
    const uint32_t dec = keeloqDecrypt(hop, rollLearn.key);
    const uint16_t diff = (uint16_t)((uint16_t)dec - rollLearn.counter);
    if (diff == 0) return ROLL_NONE; // Tombol sebelumnya masih ditahan
    if (!rollMatches(dec, fix) || ((dec >> 16) & 0x3FFU) != rollLearn.disc || diff > 64U) {
      rollLearnStep = 0;             // Kecocokan pertama hanya kebetulan: kunci salah
      return ROLL_LEARN_FAIL;
    }
    rollLearn.counter = (uint16_t)dec;
    for (uint8_t i = 0; i + 1 < rollLearnStep; i++) if (rollLearn.btn[i] == btn) return ROLL_NONE;
  }
  rollLearn.btn[rollLearnStep - 1] = btn;
  rollLearnMs = now;
  if (rollLearnStep < 4) {
    rollLearnStep++;
    return ROLL_LEARN_OK;
  }
  for (uint8_t i = 0; i < ROLL_SLOTS; i++) {
    if (rollSlot[i].used) continue;
    rollSlot[i] = rollLearn;
    rollSlot[i].used = 1;
    break;
  }
  rollLearnStep = 0;
  rollSave();
  return ROLL_LEARN_DONE;
}

// Dipanggil tiap loop. ROLL_BTN1..4 = tombol sah (berulang selama ditahan).
static RollResult rollPoll(unsigned long now) {
  static uint8_t       lastSlot = 255, resyncSlot = 255;
  static uint16_t      resyncCounter = 0;
  static unsigned long resyncMs = 0;
  static unsigned long lastOkMs = 0;
  if (rollLearnStep != 0 && (unsigned long)(now - rollLearnMs) >= ROLL_LEARN_TIMEOUT_MS) {
    rollLearnStep = 0;
    return ROLL_LEARN_FAIL;
  }
  if (rollTail == rollHead) return ROLL_NONE;
  const uint32_t hop = rollQueue[rollTail].hop, fix = rollQueue[rollTail].fix;
  const uint8_t  stat = rollQueue[rollTail].stat;
  rollTail = (uint8_t)((rollTail + 1U) & 3U);

  if (rollLearnStep != 0) return rollLearnFrame(hop, fix, now);

  for (uint8_t s = 0; s < ROLL_SLOTS; s++) {
    RollSlot& slot = rollSlot[s];
    if (!slot.used || slot.serial != (fix & 0x0FFFFFFFUL)) continue;
    const uint32_t dec = keeloqDecrypt(hop, slot.key);
    if (!rollMatches(dec, fix) || ((dec >> 16) & 0x3FFU) != slot.disc) return ROLL_NONE;
    const uint16_t counter = (uint16_t)dec;
    const uint16_t diff = (uint16_t)(counter - slot.counter);
    if (diff == 0) {
      if (lastSlot != s || (unsigned long)(now - lastOkMs) > ROLL_HOLD_GAP_MS) return ROLL_REPLAY;
    } else {
      if (diff > ROLL_WINDOW) {
        if (diff >= 0x8000U || diff > ROLL_RESYNC_MAX_JUMP) return ROLL_REPLAY;
        // Remote sering ditekan di luar jangkauan: butuh dua tekan berurutan dalam 10 dtk untuk menyamakan hitungan
        const bool withinTime = (resyncMs != 0 && (unsigned long)(now - resyncMs) <= ROLL_RESYNC_TIMEOUT_MS);
        const bool confirmed = withinTime && (resyncSlot == s && counter == (uint16_t)(resyncCounter + 1U));
        resyncSlot = s;
        resyncCounter = counter;
        resyncMs = (now == 0) ? 1UL : now;
        if (!confirmed) return ROLL_NONE;
      }
      resyncSlot = 255;
      resyncMs = 0;
      slot.counter = counter;
      rollSave(); // Disimpan SEBELUM aksi dijalankan, agar cabut aki tidak membuat kode lama berlaku lagi
    }
    rollBattLow = (stat & 1U) != 0;
    lastSlot = s;
    lastOkMs = now;
    for (uint8_t b = 0; b < 4; b++) if (slot.btn[b] == (uint8_t)(fix >> 28)) return (RollResult)(ROLL_BTN1 + b);
    return ROLL_NONE;
  }
  return ROLL_NONE;
}
