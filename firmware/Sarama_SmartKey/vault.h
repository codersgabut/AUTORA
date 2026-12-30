#pragma once

#include <flash_hal.h>

// ============================================================================
// PENYIMPANAN TAHAN PUTUS DAYA (8 SEKTOR FLASH BERGILIR + SALINAN CADANGAN)
// ============================================================================
// Pustaka EEPROM ESP8266 menghapus satu-satunya salinan data sebelum menulis yang baru. Bila aki anjlok di sela itu, hotspot,
// remote, dan Kode Perangkat hilang. Di sini setiap penyimpanan menjadi CATATAN BARU; catatan lama baru dihapus setelah
// beberapa catatan berikutnya terbukti utuh. Kepala catatan ditulis paling akhir, jadi catatan yang terpotong tidak dianggap sah.
// Isi 0..511 sama persis dengan susunan EEPROM lama; 512..1023 dipakai VaultPrefs (akses sementara & remote rolling code).
// Sektor yang dipakai adalah ujung area berkas (LittleFS/SPIFFS) yang tidak digunakan firmware ini, jadi aman terhadap OTA.
static const size_t   VAULT_DATA_SIZE = 1024;
static const uint32_t VAULT_MAGIC     = 0x4155544FUL; // "AUTO"
static const uint8_t  VAULT_SECTORS   = 8;
static const uint8_t  VAULT_PER_SECTOR = 3;
static const uint32_t VAULT_SECTOR_BYTES = 4096;
static const unsigned long VAULT_CRANK_QUIET_MS = 1500UL; // Tegangan aki dibiarkan pulih dulu setelah starter

struct VaultHead { uint32_t magic; uint32_t seq; uint32_t crc; uint32_t inv; };

class Vault {
 public:
  bool legacyLoaded = false; // Data berasal dari EEPROM lama (unit lama, unit baru, atau semua catatan rusak)
  bool damaged      = false; // Ada catatan yang pernah ditulis tetapi tidak satu pun utuh

  void begin() {
    base_ = 0;
    if (FS_PHYS_SIZE >= VAULT_SECTORS * VAULT_SECTOR_BYTES) {
      base_ = FS_PHYS_ADDR + FS_PHYS_SIZE - VAULT_SECTORS * VAULT_SECTOR_BYTES;
    }
    memset(mem_, 0xFF, sizeof(mem_));
    slot_ = -1;
    seq_ = 0;
    bool sawRecord = false;
    if (base_ != 0) {
      for (int s = 0; s < VAULT_SECTORS * VAULT_PER_SECTOR; s++) {
        VaultHead h;
        if (!ESP.flashRead(addr(s), (uint32_t*)&h, sizeof(h)) || h.magic != VAULT_MAGIC || h.inv != ~h.seq) continue;
        sawRecord = true;
        if (slot_ >= 0 && (int32_t)(h.seq - seq_) <= 0) continue;
        if (flashCrc(s) != h.crc) continue;
        slot_ = s;
        seq_ = h.seq;
      }
    }
    if (slot_ >= 0) {
      ESP.flashRead(addr(slot_) + sizeof(VaultHead), mem32(), VAULT_DATA_SIZE);
      savedCrc_ = memCrc();
      return;
    }
    damaged = sawRecord;
    legacyLoaded = true;
    EEPROM.begin(512);
    for (size_t i = 0; i < 512; i++) mem_[i] = EEPROM.read(i);
    EEPROM.end();
    savedCrc_ = ~memCrc();
  }

  uint8_t read(int a) const { return mem_[a]; }
  void write(int a, uint8_t v) { mem_[a] = v; }
  template <class T> void get(int a, T& t) const { memcpy((void*)&t, mem_ + a, sizeof(T)); }
  template <class T> void put(int a, const T& t) { memcpy(mem_ + a, (const void*)&t, sizeof(T)); }

  // Selama starter berputar tegangan aki anjlok, jadi penulisan ditunda sampai aki pulih.
  bool commit() {
    if (crankBusy()) {
      pending_ = true;
      return true;
    }
    return commitNow();
  }

  bool commitNow() {
    pending_ = false;
    const uint32_t crc = memCrc();
    if (crc == savedCrc_) return true;
    if (base_ == 0) return commitLegacyOnly(crc);
    int s = slot_;
    for (uint8_t tries = 0; tries < (VAULT_SECTORS - 1) * VAULT_PER_SECTOR; tries++) {
      s = nextSlot(s);
      if (s < 0) break;
      VaultHead h;
      h.magic = VAULT_MAGIC;
      h.seq = seq_ + 1U;
      h.crc = crc;
      h.inv = ~h.seq;
      if (ESP.flashWrite(addr(s) + sizeof(VaultHead), mem32(), VAULT_DATA_SIZE) && flashCrc(s) == crc &&
          ESP.flashWrite(addr(s), (uint32_t*)&h, sizeof(h))) {
        slot_ = s;
        seq_ = h.seq;
        savedCrc_ = crc;
        return true;
      }
    }
    pending_ = true; // Flash menolak: dicoba lagi di putaran berikutnya
    retryAtMs_ = millis() + 5000UL;
    return false;
  }

  void loop(unsigned long now) {
    if (starterOn) lastCrankMs_ = (now == 0) ? 1 : now;
    if (pending_ && !crankBusy() && (long)(now - retryAtMs_) >= 0) commitNow();
  }

  // Identitas (Kode Perangkat, hotspot, remote) juga disalin ke sektor EEPROM lama sebagai cadangan terakhir.
  void mirrorToLegacy() {
    if (base_ == 0 || slot_ < 0) return;
    EEPROM.begin(512);
    for (size_t i = 0; i < 512; i++) EEPROM.write(i, mem_[i]);
    EEPROM.commit();
    EEPROM.end();
  }

 private:
  alignas(4) uint8_t mem_[VAULT_DATA_SIZE];
  uint32_t base_ = 0, seq_ = 0, savedCrc_ = 0;
  int slot_ = -1;
  bool pending_ = false;
  unsigned long lastCrankMs_ = 0, retryAtMs_ = 0;

  uint32_t* mem32() { return (uint32_t*)mem_; }
  uint32_t addr(int s) const {
    return base_ + (uint32_t)(s / VAULT_PER_SECTOR) * VAULT_SECTOR_BYTES +
           (uint32_t)(s % VAULT_PER_SECTOR) * (sizeof(VaultHead) + VAULT_DATA_SIZE);
  }
  bool crankBusy() const {
    return starterOn || (lastCrankMs_ != 0 && (unsigned long)(millis() - lastCrankMs_) < VAULT_CRANK_QUIET_MS);
  }
  static uint32_t crcStep(uint32_t crc, const uint8_t* d, size_t n) {
    while (n--) {
      crc ^= *d++;
      for (uint8_t k = 0; k < 8; k++) crc = (crc >> 1) ^ (0xEDB88320UL & (0UL - (crc & 1UL)));
    }
    return crc;
  }
  uint32_t memCrc() const { return ~crcStep(0xFFFFFFFFUL, mem_, VAULT_DATA_SIZE); }
  uint32_t flashCrc(int s) const {
    uint32_t buf[32];
    uint32_t crc = 0xFFFFFFFFUL;
    for (size_t o = 0; o < VAULT_DATA_SIZE; o += sizeof(buf)) {
      if (!ESP.flashRead(addr(s) + sizeof(VaultHead) + o, buf, sizeof(buf))) return 0;
      crc = crcStep(crc, (const uint8_t*)buf, sizeof(buf));
    }
    return ~crc;
  }
  bool blank(int s) const {
    uint32_t buf[32];
    const size_t total = sizeof(VaultHead) + VAULT_DATA_SIZE;
    for (size_t o = 0; o < total; o += sizeof(buf)) {
      const size_t n = (total - o < sizeof(buf)) ? total - o : sizeof(buf);
      if (!ESP.flashRead(addr(s) + o, buf, n)) return false;
      for (size_t i = 0; i < n / 4; i++) if (buf[i] != 0xFFFFFFFFUL) return false;
    }
    return true;
  }
  // Tempat kosong berikutnya. Sektor yang memuat catatan sah terakhir tidak pernah dihapus.
  int nextSlot(int s) {
    while (s >= 0 && s % VAULT_PER_SECTOR < VAULT_PER_SECTOR - 1) {
      s++;
      if (blank(s)) return s;
    }
    const int sector = (s < 0) ? 0 : (s / VAULT_PER_SECTOR + 1) % VAULT_SECTORS;
    if (slot_ >= 0 && sector == slot_ / VAULT_PER_SECTOR) return -1;
    const int first = sector * VAULT_PER_SECTOR;
    if (!blank(first) || !blank(first + 1) || !blank(first + 2)) {
      if (!ESP.flashEraseSector(base_ / VAULT_SECTOR_BYTES + sector)) return first + VAULT_PER_SECTOR - 1;
    }
    return first;
  }
  bool commitLegacyOnly(uint32_t crc) { // Papan tanpa area berkas: tetap memakai EEPROM biasa
    EEPROM.begin(512);
    for (size_t i = 0; i < 512; i++) EEPROM.write(i, mem_[i]);
    const bool ok = EEPROM.commit();
    EEPROM.end();
    if (ok) savedCrc_ = crc;
    return ok;
  }
};

static Vault vault;

// Pengganti kecil untuk Preferences (NVS) ESP32, supaya access_pass.h, remote_biasa.h, dan rolling_remote.h identik di semua modul.
class VaultPrefs {
 public:
  size_t putBytes(const char* key, const void* src, size_t n) {
    const int a = at(key);
    if (a < 0 || n > room(key)) return 0;
    vault.write(a, (uint8_t)n);
    vault.write(a + 1, (uint8_t)~n);
    for (size_t i = 0; i < n; i++) vault.write(a + 2 + i, ((const uint8_t*)src)[i]);
    vault.commit();
    return n;
  }
  size_t getBytesLength(const char* key) {
    const int a = at(key);
    if (a < 0) return 0;
    const uint8_t n = vault.read(a);
    return (n != 0 && vault.read(a + 1) == (uint8_t)~n && n <= room(key)) ? n : 0;
  }
  size_t getBytes(const char* key, void* dst, size_t n) {
    if (getBytesLength(key) != n) return 0;
    const int a = at(key);
    for (size_t i = 0; i < n; i++) ((uint8_t*)dst)[i] = vault.read(a + 2 + i);
    return n;
  }
  size_t putUShort(const char* key, uint16_t v) { return putBytes(key, &v, sizeof(v)); }
  uint16_t getUShort(const char* key, uint16_t def) { uint16_t v; return getBytes(key, &v, sizeof(v)) ? v : def; }
  size_t putUChar(const char* key, uint8_t v) { return putBytes(key, &v, sizeof(v)); }
  uint8_t getUChar(const char* key, uint8_t def) { uint8_t v; return getBytes(key, &v, sizeof(v)) ? v : def; }

 private:
  static int at(const char* key) {
    if (strcmp(key, "pass") == 0) return 512;
    if (strcmp(key, "loan") == 0) return 544;
    if (strcmp(key, "rbl") == 0)  return 560;
    if (strcmp(key, "rfb") == 0)  return 576;
    if (strcmp(key, "rf2") == 0)  return 592;
    if (strcmp(key, "roll") == 0) return 640;
    if (strcmp(key, "phn") == 0)  return 848;
    return -1;
  }
  static size_t room(const char* key) {
    if (strcmp(key, "roll") == 0) return 200U;
    if (strcmp(key, "phn") == 0)  return 64U;
    return (strcmp(key, "rf2") == 0) ? 16U : 14U;
  }
};

static VaultPrefs vaultPrefs;
