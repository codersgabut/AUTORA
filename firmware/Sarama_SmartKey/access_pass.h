#pragma once

// ============================================================================
// AKSES REMOTE: "WAJIB PONSEL" ATAU "TANPA PONSEL" (TANPA OPSI WAKTU)
// ============================================================================
// Berkas ini identik untuk motor dan mobil. Sebelum #include, definisikan PASS_PREFS, PASS_READY, PASS_MASK(i).

static const uint16_t PASS_SELALU = 0xFFFF; // Remote boleh dipakai tanpa ponsel secara permanen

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
  robberyLock = (PASS_PREFS.getUChar("rbl", 0) == 1);
  // Selaraskan status akses remote ke biner (tanpa batas waktu). Unit lama yang sempat aktif otomatis menjadi Tanpa ponsel permanen.
  accessPass.rfMin = rfAllowNoPhone ? PASS_SELALU : 0;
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

static void setRfNoPhoneEnabled(bool allow) {
  accessPass.rfMin = allow ? PASS_SELALU : 0;
  accessPassSave();
}

// PIN Darurat baru dibuat: remote yang selama ini bekerja tanpa HP tetap begitu, sampai pemilik memilih "Wajib ponsel".
static bool pertahankanRemoteTanpaHp() {
  if (emergencyPinEnabled || rfAllowNoPhone) return false;
  setRfNoPhoneEnabled(true);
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
