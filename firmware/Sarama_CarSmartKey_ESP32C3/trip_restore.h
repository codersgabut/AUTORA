#pragma once

// ============================================================================
// PEMULIHAN PERJALANAN SETELAH RESTART TAK TERDUGA (WATCHDOG / PANIC / BROWNOUT)
// ============================================================================
// Semua relay OFF saat boot. Tanpa pemulihan, modul yang restart di jalan mematikan mesin. Status kontak dicatat di
// memori RTC (bertahan selama restart, hilang bila daya benar-benar putus lama), lalu kontak dinyalakan kembali saat boot.
// Batasan keamanan:
// - Starter TIDAK PERNAH diputar otomatis, hanya kontak yang dipulihkan.
// - Daya hilang lama (aki dicabut lalu dipasang) -> memori RTC acak -> checksum gagal -> kontak tetap OFF.
// - Kendaraan parkir dalam pemanasan / remote start tidak dipulihkan.
// - Lebih dari 3 restart beruntun tanpa jeda stabil 60 dtk -> berhenti memulihkan (modul bermasalah).
static const uint32_t      TRIP_SNAPSHOT_MAGIC  = 0x41545250UL; // "ATRP"
static const uint32_t      TRIP_MAX_RESTORES    = 3;
static const unsigned long TRIP_STABLE_RESET_MS = 60000UL;

struct TripSnapshot {
  uint32_t magic;
  uint32_t flags;
  uint32_t restores;
  uint32_t check;
};

enum : uint32_t {
  TRIP_KONTAK = 1U << 0, TRIP_AC = 1U << 1, TRIP_MESIN = 1U << 2, TRIP_VOLT = 1U << 3, TRIP_CRANKED = 1U << 4,
  TRIP_KUNCI = 1U << 5, TRIP_OWNER = 1U << 6, TRIP_HIJACK = 1U << 7, TRIP_BENGKEL = 1U << 8,
  TRIP_PIN = 1U << 9, TRIP_DISMISS = 1U << 10, TRIP_ORIGKEY = 1U << 11, TRIP_CUT = 1U << 12, TRIP_GUEST = 1U << 13
};

static RTC_NOINIT_ATTR TripSnapshot tripRtc;
static inline void tripRtcRead(TripSnapshot& s)        { s = tripRtc; }
static inline void tripRtcWrite(const TripSnapshot& s) { tripRtc = s; }

static uint32_t tripCurrentFlags() {
  if (!kontakHidup || cfg.modeAman || remoteStartActive) return 0;
  uint32_t f = TRIP_KONTAK;
  if (acHidup || startState != START_IDLE) f |= TRIP_AC;
  if (mesinHidup)              f |= TRIP_MESIN;
  if (engineDetectedByVolt)    f |= TRIP_VOLT;
  if (engineCrankedThisCycle)  f |= TRIP_CRANKED;
  if (pintuTerkunci)           f |= TRIP_KUNCI;
  if (ownerSeenThisTrip)       f |= TRIP_OWNER;
  if (hijackStage != HIJACK_IDLE) f |= TRIP_HIJACK;
  if (hijackStage == HIJACK_CUT)  f |= TRIP_CUT;
  if (bengkelModeActive)       f |= TRIP_BENGKEL;
  if (emergencyPinTripActive)  f |= TRIP_PIN;
  if (guestTrip)               f |= TRIP_GUEST;
  if (hijackDismissedThisTrip) f |= TRIP_DISMISS;
  if (originalKeyActive)       f |= TRIP_ORIGKEY;
  return f;
}

static uint32_t tripFlagsAtBoot = 0;     // 0 = tidak ada yang dipulihkan
static uint32_t tripLastFlags   = 0;
static uint32_t tripRestores    = 0;

static inline uint32_t tripChecksum(const TripSnapshot& s) {
  uint32_t h = 2166136261UL;
  const uint32_t words[3] = { s.magic, s.flags, s.restores };
  for (uint8_t i = 0; i < 3; i++) {
    h ^= words[i];
    h *= 16777619UL;
    h ^= (h >> 15);
  }
  return h;
}

static void tripWrite(uint32_t flags) {
  TripSnapshot s;
  s.magic    = TRIP_SNAPSHOT_MAGIC;
  s.flags    = flags;
  s.restores = tripRestores;
  s.check    = tripChecksum(s);
  tripRtcWrite(s);
  tripLastFlags = flags;
}

// Dipanggil sekali di awal setup(). Mengembalikan flag perjalanan yang boleh dipulihkan (0 = boot biasa).
static uint32_t tripReadAtBoot() {
  TripSnapshot s;
  tripRtcRead(s);
  uint32_t flags = 0;
  if (esp_reset_reason() != ESP_RST_POWERON &&
      s.magic == TRIP_SNAPSHOT_MAGIC && s.check == tripChecksum(s) &&
      (s.flags & TRIP_KONTAK) != 0 && s.restores < TRIP_MAX_RESTORES) {
    flags = s.flags;
    tripRestores = s.restores + 1;
  }
  tripWrite(flags);
  tripFlagsAtBoot = flags;
  return flags;
}

// Dipanggil di baris pertama loop(): hanya menulis bila status berubah.
static void tripSaveLoop(unsigned long now) {
  uint32_t flags = tripCurrentFlags();
  bool stableNow = (tripRestores != 0 && now >= TRIP_STABLE_RESET_MS);
  if (stableNow) tripRestores = 0;
  if (stableNow || flags != tripLastFlags) tripWrite(flags);
}

// Bit relay 74HC595 yang harus langsung aktif (IC ini mempertahankan output selama ESP restart, jadi K1 tidak sempat lepas)
static uint8_t tripRelayBits(uint32_t flags) {
  if ((flags & TRIP_KONTAK) == 0 || (flags & TRIP_ORIGKEY) != 0) return 0x00; // Kunci asli menyuplai kontak sendiri
  uint8_t bits = (uint8_t)(1U << PIN_KONTAK);
  if (flags & TRIP_AC) bits |= (uint8_t)((1U << PIN_AC) | (1U << PIN_IG2));
  return bits;
}

// Dipanggil setelah loadConfig(): menyamakan variabel status dengan relay yang sudah dinyalakan.
static void tripApplyState(uint32_t flags) {
  if ((flags & TRIP_KONTAK) == 0) return;
  if (cfg.modeAman) { // Pembukaan Mode Aman belum sempat tersimpan sebelum restart
    cfg.modeAman = false;
    saveConfig();
  }
  originalKeyActive       = (flags & TRIP_ORIGKEY) != 0;
  ignSenseStable          = originalKeyActive;
  ignSenseLastRaw         = originalKeyActive;
  kontakHidup             = true;
  driveAuthorized         = true;
  acHidup                 = (flags & TRIP_AC) != 0;
  mesinHidup              = (flags & TRIP_MESIN) != 0;
  engineDetectedByVolt    = (flags & TRIP_VOLT) != 0;
  engineCrankedThisCycle  = (flags & TRIP_CRANKED) != 0;
  pintuTerkunci           = (flags & TRIP_KUNCI) != 0;
  kunciDariDalam          = pintuTerkunci; // Terkunci di tengah perjalanan
  bukaSaatMatiPerlu       = pintuTerkunci;
  ownerSeenThisTrip       = (flags & TRIP_OWNER) != 0;
  bengkelModeActive       = (flags & TRIP_BENGKEL) != 0;
  emergencyPinTripActive  = (flags & TRIP_PIN) != 0;
  guestTrip               = (flags & TRIP_GUEST) != 0;
  hijackDismissedThisTrip = (flags & TRIP_DISMISS) != 0;
  if (flags & TRIP_HIJACK) { // Me-restart modul tidak boleh membatalkan anti-begal
    hijackDoorOpenedDuringDrive = true;
    hijackStage     = (flags & TRIP_CUT) ? HIJACK_CUT : HIJACK_SIREN; // Peringatan kabin tidak diulang dari awal
    hijackPersisted = true;
    hijackStartedMs = millis() - HIJACK_WARN_MS;
    hijackCutMs     = millis();
    hijackLastWarnBeepMs = hijackStartedMs;
  }
  bengkelModeStartedMs = bengkelModeActive ? millis() : 0;
  kontakOnSinceMs      = millis();
  lastCrankEndMs       = 0;
  countPushNonRem      = 2;
  setStateSource("restore");
  syncHiddenImmoCutoff();
}
