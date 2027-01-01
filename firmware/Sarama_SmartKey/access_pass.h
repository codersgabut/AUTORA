#pragma once

// ============================================================================
// AKSES SEMENTARA: "REMOTE BOLEH TANPA HP" YANG HANGUS SENDIRI
// ============================================================================
// Modul tidak punya jam, jadi sisa waktu dihitung selama modul menyala dan disimpan tiap 5 menit. Setiap boot dipotong
// 5 menit agar restart tidak pernah memperpanjang izin; selama aki dilepas, hitungan berhenti.
// Berkas ini identik untuk motor dan mobil. Sebelum #include, definisikan PASS_PREFS, PASS_READY, PASS_MASK(i).

static const uint16_t PASS_SAVE_EVERY_MIN = 5;
static const uint16_t PASS_DEFAULT_HOURS  = 24;
static const uint16_t PASS_SELALU         = 0xFFFF; // Izin remote tanpa HP yang tidak pernah hangus

struct AccessPass { uint16_t rfMin; };
static AccessPass accessPass = { 0 };
static bool     robberyLock = false; // Terkunci karena anti-begal
static bool     rfBiasaTanpaHp = false; // Remote biasa ikut izin "Tanpa HP". Bawaan mati karena sinyalnya bisa direkam (lihat remote_biasa.h)

static void accessPassSave() {
  if (!PASS_READY) return;
  PASS_PREFS.putUShort("rfm", accessPass.rfMin);
}

static void accessPassLoad() {
  if (!PASS_READY) return;
  const uint16_t saved = PASS_PREFS.getUShort("rfm", 0xFFFEU);
  if (saved == 0xFFFEU) {
    if (rfAllowNoPhone) accessPass.rfMin = PASS_DEFAULT_HOURS * 60U; // Unit lama yang sudah "Boleh Tanpa HP"
    else accessPass.rfMin = 0;
  } else {
    accessPass.rfMin = saved;
    if (accessPass.rfMin != PASS_SELALU) {
      accessPass.rfMin = (accessPass.rfMin > PASS_SAVE_EVERY_MIN) ? accessPass.rfMin - PASS_SAVE_EVERY_MIN : 0;
    }
  }
  robberyLock = (PASS_PREFS.getUChar("rbl", 0) == 1);
  accessPassSave();
}

static inline bool pinEntryEnabled() { return emergencyPinEnabled; }

// Remote biasanya tergantung di kunci dan ikut dirampas. Setelah anti-begal mengunci kendaraan, remote tidak bisa membukanya:
// wajib HP pemilik atau PIN. Bila PIN belum pernah dibuat, remote tetap boleh supaya pemilik yang HP-nya mati tidak terdampar.
static void setRobberyLock(bool on) {
  if (robberyLock == on) return;
  robberyLock = on;
  if (PASS_READY) PASS_PREFS.putUChar("rbl", on ? 1 : 0);
}
static inline bool rfLockedOut() { return robberyLock && pinEntryEnabled(); }

// Tanpa HP pemilik di dekatnya, Buka dan Start dari remote boleh bila: PIN Darurat belum dibuat (tidak ada jalan masuk lain), PIN baru
// dimasukkan untuk perjalanan ini, atau pemilik mengizinkan "Tanpa HP". Izin itu selalu berlaku untuk
// rolling code; remote biasa hanya ikut bila pemilik juga menyalakan izinnya sendiri (rfBiasaTanpaHp).
static inline bool rfTanpaHpBoleh(bool rolling) {
  if (rfLockedOut()) return false;
  if (emergencyPinTripActive || !emergencyPinEnabled) return true;
  return rfAllowNoPhone && (rolling || rfBiasaTanpaHp);
}

static inline bool validPassHours(long h) { return h == 6 || h == 24 || h == 72; }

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

// 0 = salah, 1 = PIN pemilik
static uint8_t matchEnteredPin(const uint8_t entered[4]) {
  if (!emergencyPinEnabled) return 0;
  uint8_t dOwner = 0;
  for (uint8_t i = 0; i < 4; i++) {
    dOwner |= (uint8_t)(entered[i] ^ emergencyPin[i]);
  }
  return (dOwner == 0) ? 1 : 0;
}

// Bit 1 = izin remote tanpa HP baru habis. Izin remote tidak dicabut selama kontak ON,
// supaya kendaraan yang dinyalakan lewat remote tetap bisa dimatikan lewat remote.
static uint8_t updateAccessPass(unsigned long now, bool ignitionOff) {
  static unsigned long lastMinuteMs = 0;
  uint8_t expired = 0;
  if ((unsigned long)(now - lastMinuteMs) >= 60000UL) {
    lastMinuteMs += 60000UL;
    if (accessPass.rfMin > 0 && accessPass.rfMin != PASS_SELALU) {
      accessPass.rfMin--;
      if (accessPass.rfMin % PASS_SAVE_EVERY_MIN == 0) accessPassSave();
    }
  }
  if (rfAllowNoPhone && accessPass.rfMin == 0 && ignitionOff) expired |= 2U;
  return expired;
}
