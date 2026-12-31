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
  TRIP_KONTAK = 1U << 0, TRIP_KEY = 1U << 1, TRIP_RF = 1U << 2, TRIP_ENGINE = 1U << 3,
  TRIP_CRANKED = 1U << 4, TRIP_SMART = 1U << 5, TRIP_PIN = 1U << 6, TRIP_RFTRIP = 1U << 7, TRIP_BENGKEL = 1U << 8,
  TRIP_OWNER = 1U << 9, TRIP_GUEST = 1U << 10, TRIP_RFHP = 1U << 11, TRIP_BYPASS = 1U << 12
};

static const uint32_t TRIP_RTC_OFFSET = 64; // Blok 4-byte; 0..31 dipakai eboot (OTA) & hitungan boot
static inline void tripRtcRead(TripSnapshot& s) {
  if (!ESP.rtcUserMemoryRead(TRIP_RTC_OFFSET, (uint32_t*)&s, sizeof(s))) s.magic = 0;
}
static inline void tripRtcWrite(const TripSnapshot& s) {
  TripSnapshot copy = s;
  ESP.rtcUserMemoryWrite(TRIP_RTC_OFFSET, (uint32_t*)&copy, sizeof(copy));
}

static uint32_t tripCurrentFlags() {
  if (!kontakOn || cfg.modeAman || warmupActive) return 0;
  uint32_t f = TRIP_KONTAK;
  if (physicalKeyOwnsKontak)  f |= TRIP_KEY;
  if (rfAuthorizedStart)      f |= TRIP_RF;
  if (engineStartedInCycle)   f |= TRIP_ENGINE;
  if (smartKeyStarterActive)  f |= TRIP_SMART;
  if (emergencyPinTripActive) f |= TRIP_PIN;
  if (rfUnlockedThisTrip)     f |= TRIP_RFTRIP;
  if (bengkelModeActive)      f |= TRIP_BENGKEL;
  if (ownerSeenThisTrip)      f |= TRIP_OWNER;
  if (guestTrip)              f |= TRIP_GUEST;
  if (rfStartButuhHp)         f |= TRIP_RFHP;
  if (bypassStandarOn)        f |= TRIP_BYPASS;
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
  if (strcmp(lastResetReasonCode, "power_on") != 0 &&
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

// Kunci fisik dibaca SEBELUM relay menyala, karena relay kontak bisa memberi umpan balik ke jalur kunci.
static bool tripKeyOnAtBoot = false;

// Awal setup(): nyalakan kontak secepat mungkin. Perjalanan milik kunci fisik hanya dipulihkan bila kuncinya masih ON.
static void tripRestoreRelaysEarly() {
  pinMode(PIN_KONTAK_FISIK, INPUT);
  delayMicroseconds(300);
  tripKeyOnAtBoot = readPhysicalKontakOn();
  uint32_t flags = tripReadAtBoot();
  if ((flags & TRIP_KEY) != 0 && !tripKeyOnAtBoot) {
    tripWrite(0);
    tripFlagsAtBoot = 0;
    return;
  }
  if (flags & TRIP_KONTAK) {
    if ((flags & (TRIP_KEY | TRIP_BYPASS)) == TRIP_BYPASS) setRelay(PIN_RELAY_STANDAR, true);
    setRelay(PIN_RELAY_KONTAK, true);
  }
}

// Setelah loadConfig() & allRelaysOffSafe(): menyamakan variabel status. Relay lepas-tarik di sini hanya mikrodetik.
static bool tripApplyState() {
  const uint32_t flags = tripFlagsAtBoot;
  if ((flags & TRIP_KONTAK) == 0) return false;
  if ((flags & (TRIP_KEY | TRIP_BYPASS)) == TRIP_BYPASS) setRelay(PIN_RELAY_STANDAR, true);
  setRelay(PIN_RELAY_KONTAK, true);
  if (cfg.modeAman) { // Pembukaan Mode Aman belum sempat tersimpan sebelum restart
    cfg.modeAman = false;
    saveConfig();
  }
  kontakOn               = true;
  kontakTurnedOnAtMs     = millis();
  physicalKeyOwnsKontak  = (flags & TRIP_KEY) != 0;
  rfAuthorizedStart      = (flags & TRIP_RF) != 0;
  rfStartButuhHp         = (flags & TRIP_RFHP) != 0;
  engineStartedInCycle   = (flags & TRIP_ENGINE) != 0;
  smartKeyStarterActive  = (flags & TRIP_SMART) != 0;
  emergencyPinTripActive = (flags & TRIP_PIN) != 0;
  rfUnlockedThisTrip     = (flags & TRIP_RFTRIP) != 0;
  bengkelModeActive      = (flags & TRIP_BENGKEL) != 0;
  ownerSeenThisTrip      = (flags & TRIP_OWNER) != 0;
  guestTrip              = (flags & TRIP_GUEST) != 0;
  bengkelModeStartedMs   = bengkelModeActive ? millis() : 0;
  setStateSource("restore");
  return true;
}
