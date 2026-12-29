#pragma once

// ============================================================================
// AKSES SEMENTARA: PIN TAMU & "REMOTE BOLEH TANPA HP" YANG HANGUS SENDIRI
// ============================================================================
// Modul tidak punya jam, jadi sisa waktu dihitung selama modul menyala dan disimpan tiap 5 menit. Setiap boot dipotong
// 5 menit agar restart tidak pernah memperpanjang izin; selama aki dilepas, hitungan berhenti.
// "Sedang dipinjamkan" (loanMin) dan perjalanan yang dibuka PIN tamu (guestTrip): anti-begal tidak memutus mesin walau HP
// pemilik menjauh. Kunci otomatis saat parkir tetap bekerja.
// Berkas ini identik untuk motor dan mobil. Sebelum #include, definisikan PASS_PREFS, PASS_READY, PASS_MASK(i).

static const uint16_t PASS_SAVE_EVERY_MIN = 5;
static const uint16_t PASS_DEFAULT_HOURS  = 24;
static const uint16_t PASS_SELALU         = 0xFFFF; // Izin remote tanpa HP yang tidak pernah hangus

struct AccessPass { uint8_t pin[4]; uint16_t guestMin; uint16_t rfMin; };
static AccessPass accessPass = {{0, 0, 0, 0}, 0, 0};
static uint16_t loanMin   = 0;
static bool     guestTrip = false;
static bool     robberyLock = false; // Terkunci karena anti-begal
static bool     rfBiasaTanpaHp = false; // Remote biasa ikut izin "Tanpa HP". Bawaan mati karena sinyalnya bisa direkam (lihat remote_biasa.h)

static void accessPassSave() {
  if (!PASS_READY) return;
  AccessPass s = accessPass;
  for (uint8_t i = 0; i < 4; i++) s.pin[i] ^= PASS_MASK(i);
  PASS_PREFS.putBytes("pass", &s, sizeof(s));
  PASS_PREFS.putUShort("loan", loanMin);
}

static void accessPassLoad() {
  if (!PASS_READY) return;
  if (PASS_PREFS.getBytesLength("pass") != sizeof(accessPass)) {
    if (rfAllowNoPhone) accessPass.rfMin = PASS_DEFAULT_HOURS * 60U; // Unit lama yang sudah "Boleh Tanpa HP"
  } else {
    PASS_PREFS.getBytes("pass", &accessPass, sizeof(accessPass));
    for (uint8_t i = 0; i < 4; i++) accessPass.pin[i] ^= PASS_MASK(i);
    accessPass.guestMin = (accessPass.guestMin > PASS_SAVE_EVERY_MIN) ? accessPass.guestMin - PASS_SAVE_EVERY_MIN : 0;
    if (accessPass.rfMin != PASS_SELALU) accessPass.rfMin = (accessPass.rfMin > PASS_SAVE_EVERY_MIN) ? accessPass.rfMin - PASS_SAVE_EVERY_MIN : 0;
  }
  loanMin = PASS_PREFS.getUShort("loan", 0);
  loanMin = (loanMin > PASS_SAVE_EVERY_MIN) ? loanMin - PASS_SAVE_EVERY_MIN : 0;
  robberyLock = (PASS_PREFS.getUChar("rbl", 0) == 1);
  accessPassSave();
}

static inline bool guestPinActive() { return accessPass.guestMin > 0; }
static inline bool pinEntryEnabled() { return emergencyPinEnabled || guestPinActive(); }

// Remote biasanya tergantung di kunci dan ikut dirampas. Setelah anti-begal mengunci kendaraan, remote tidak bisa membukanya:
// wajib HP pemilik atau PIN. Bila PIN belum pernah dibuat, remote tetap boleh supaya pemilik yang HP-nya mati tidak terdampar.
static void setRobberyLock(bool on) {
  if (robberyLock == on) return;
  robberyLock = on;
  if (PASS_READY) PASS_PREFS.putUChar("rbl", on ? 1 : 0);
}
static inline bool rfLockedOut() { return robberyLock && pinEntryEnabled(); }

static inline bool loanActive() { return loanMin > 0 || guestTrip; }

// Tanpa HP pemilik di dekatnya, Buka dan Start dari remote boleh bila: PIN Darurat belum dibuat (tidak ada jalan masuk lain), PIN baru
// dimasukkan untuk perjalanan ini, kendaraan sedang dipinjamkan, atau pemilik mengizinkan "Tanpa HP". Izin itu selalu berlaku untuk
// rolling code; remote biasa hanya ikut bila pemilik juga menyalakan izinnya sendiri (rfBiasaTanpaHp).
static inline bool rfTanpaHpBoleh(bool rolling) {
  if (rfLockedOut()) return false;
  if (emergencyPinTripActive || loanMin > 0 || !emergencyPinEnabled) return true;
  return rfAllowNoPhone && (rolling || rfBiasaTanpaHp);
}

static inline bool validPassHours(long h) { return h == 6 || h == 24 || h == 72; }

// "4123/24" -> PIN tamu 4 digit (1..5) selama 6, 24, atau 72 jam. Tidak boleh sama dengan PIN pemilik.
static bool setGuestPin(const char* arg) {
  if (arg == nullptr || strlen(arg) < 6 || arg[4] != '/') return false;
  const long hours = atol(arg + 5);
  if (!validPassHours(hours)) return false;
  uint8_t pin[4];
  uint8_t diff = 0;
  for (uint8_t i = 0; i < 4; i++) {
    if (arg[i] < '1' || arg[i] > '5') return false;
    pin[i] = (uint8_t)(arg[i] - '0');
    diff |= (uint8_t)(pin[i] ^ emergencyPin[i]);
  }
  if (emergencyPinEnabled && diff == 0) return false;
  memcpy(accessPass.pin, pin, 4);
  accessPass.guestMin = (uint16_t)(hours * 60);
  accessPassSave();
  return true;
}

static void clearGuestPin() {
  memset(accessPass.pin, 0, 4);
  accessPass.guestMin = 0;
  accessPassSave();
}

static void setRfNoPhoneHours(uint16_t hours) {
  accessPass.rfMin = (hours == PASS_SELALU) ? PASS_SELALU : (uint16_t)(hours * 60U);
  accessPassSave();
}

static inline bool rfSelaluTanpaHp() { return rfAllowNoPhone && accessPass.rfMin == PASS_SELALU; }

// PIN Darurat baru dibuat: remote yang selama ini bekerja tanpa HP tetap begitu, sampai pemilik memilih "Wajib dengan HP".
static bool pertahankanRemoteTanpaHp() {
  if (emergencyPinEnabled || rfAllowNoPhone) return false;
  setRfNoPhoneHours(PASS_SELALU);
  rfAllowNoPhone = true;
  return true;
}

// "0" = selesai, "6"/"24"/"72" = dipinjamkan selama sekian jam
static bool setLoanHours(const char* arg) {
  if (arg == nullptr || arg[0] < '0' || arg[0] > '9') return false;
  const long hours = atol(arg);
  if (hours != 0 && !validPassHours(hours)) return false;
  loanMin = (uint16_t)(hours * 60);
  if (hours == 0) guestTrip = false;
  accessPassSave();
  return true;
}

// 0 = salah, 1 = PIN pemilik, 2 = PIN tamu
static uint8_t matchEnteredPin(const uint8_t entered[4]) {
  uint8_t dOwner = 0, dGuest = 0;
  for (uint8_t i = 0; i < 4; i++) {
    dOwner |= (uint8_t)(entered[i] ^ emergencyPin[i]);
    dGuest |= (uint8_t)(entered[i] ^ accessPass.pin[i]);
  }
  if (emergencyPinEnabled && dOwner == 0) return 1;
  if (guestPinActive() && dGuest == 0) return 2;
  return 0;
}

// Bit 0 = PIN tamu baru hangus, bit 1 = izin remote tanpa HP baru habis, bit 2 = masa pinjam habis (ditunda selama kontak ON). Izin remote tidak dicabut selama kontak ON,
// supaya kendaraan yang dinyalakan lewat remote tetap bisa dimatikan lewat remote.
static uint8_t updateAccessPass(unsigned long now, bool ignitionOff) {
  static unsigned long lastMinuteMs = 0;
  uint8_t expired = 0;
  if ((unsigned long)(now - lastMinuteMs) >= 60000UL) {
    lastMinuteMs += 60000UL;
    bool save = false;
    if (accessPass.guestMin > 0) {
      if (--accessPass.guestMin == 0) {
        memset(accessPass.pin, 0, 4);
        expired |= 1U;
      }
      save = save || (accessPass.guestMin % PASS_SAVE_EVERY_MIN == 0);
    }
    if (accessPass.rfMin > 0 && accessPass.rfMin != PASS_SELALU) {
      accessPass.rfMin--;
      save = save || (accessPass.rfMin % PASS_SAVE_EVERY_MIN == 0);
    }
    if (loanMin > 1 || (loanMin == 1 && ignitionOff)) {
      if (--loanMin == 0) expired |= 4U;
      save = save || (loanMin % PASS_SAVE_EVERY_MIN == 0);
    }
    if (save) accessPassSave();
  }
  if (rfAllowNoPhone && accessPass.rfMin == 0 && ignitionOff) expired |= 2U;
  return expired;
}
