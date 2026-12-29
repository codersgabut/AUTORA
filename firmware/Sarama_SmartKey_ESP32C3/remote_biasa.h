#pragma once

// ============================================================================
// REMOTE BIASA KODE TETAP (EV1527/PT2262, mis. SONOFF 4 TOMBOL): UTAMA & CADANGAN
// ============================================================================
// Nomor kode: 1..4 = remote Utama (Kunci, Buka, Cari, Mesin), 5..8 = remote Cadangan dengan urutan yang sama.
// Kode Utama tetap di dalam cfg supaya data unit lama terbaca; kode Cadangan disimpan terpisah.
// Berkas ini identik untuk motor dan mobil. Sebelum #include, definisikan RFB_PREFS, RFB_READY, dan RFB_UTAMA (4 alamat kode).

static const unsigned long RFB_LEPAS_MS = 600UL; // Sinyal yang sama hilang selama ini = tombol sudah dilepas

static const unsigned long RFB_JEDA_MS  = 200UL; // Jeda sinyal selama ini = tekan yang baru, bukan tombol yang masih ditahan

static uint32_t* const rfUtama[4] = RFB_UTAMA;
static uint32_t        rfCadangan[4] = {0, 0, 0, 0};
static uint32_t        rfAbaikanKode = 0; // Tombol yang baru direkam dan mungkin masih ditekan
static unsigned long   rfAbaikanMs   = 0;

static inline uint32_t& rfKodeBiasa(uint8_t nomor) { return nomor <= 4 ? *rfUtama[nomor - 1] : rfCadangan[nomor - 5]; }

// Bit 0..3 = tombol 1..4 remote Utama, bit 4..7 = tombol 1..4 remote Cadangan
static uint8_t rfSlotMask() {
  uint8_t mask = 0;
  for (uint8_t n = 1; n <= 8; n++) if (rfKodeBiasa(n) != 0) mask |= (uint8_t)(1U << (n - 1));
  return mask;
}

// Tombol 1..4 dari kode yang diterima, remote mana pun. 0 = bukan remote yang terdaftar.
static uint8_t rfTombolBiasa(uint32_t code) {
  if (code == 0) return 0;
  for (uint8_t n = 1; n <= 8; n++) if (rfKodeBiasa(n) == code) return (uint8_t)((n - 1) % 4 + 1);
  return 0;
}

static void rfCadanganSave() {
  if (RFB_READY) RFB_PREFS.putBytes("rf2", rfCadangan, sizeof(rfCadangan));
}

static void aturRemoteBiasaTanpaHp(bool boleh) {
  rfBiasaTanpaHp = boleh;
  if (RFB_READY) RFB_PREFS.putUChar("rfb", boleh ? 1 : 0);
}

// "Wajib dengan HP" dipilih atau izin sementara hangus: berlaku untuk kedua jenis remote. Izin remote biasa ikut dicabut, supaya
// mengizinkan rolling code lagi nanti tidak diam-diam mengizinkan remote biasa juga.
static void cabutIzinRemoteBiasa() {
  if (rfBiasaTanpaHp) aturRemoteBiasaTanpaHp(false);
}

// Unit yang sudah memakai remote biasa sebelum aturan ini ada tetap memakai aturan lamanya. Pilihannya langsung disimpan,
// supaya unit baru tidak dianggap unit lama setelah remote pertamanya didaftarkan.
static void rfBiasaLoad() {
  if (RFB_READY && RFB_PREFS.getBytesLength("rf2") == sizeof(rfCadangan)) RFB_PREFS.getBytes("rf2", rfCadangan, sizeof(rfCadangan));
  const uint8_t tersimpan = RFB_READY ? RFB_PREFS.getUChar("rfb", 255) : 255;
  if (tersimpan <= 1) rfBiasaTanpaHp = (tersimpan == 1);
  else aturRemoteBiasaTanpaHp(rfSlotMask() != 0);
}

// Tombol yang baru direkam sering masih ditekan. Tanpa ini, kendaraan bisa langsung terkunci atau kode yang sama
// terekam lagi untuk fungsi berikutnya.
static void rfAbaikanSampaiLepas(uint32_t code, unsigned long now) {
  rfAbaikanKode = code;
  rfAbaikanMs   = now;
}
static bool rfMasihDitahan(uint32_t code, unsigned long now) {
  if (rfAbaikanKode == 0 || code != rfAbaikanKode) return false;
  if ((unsigned long)(now - rfAbaikanMs) > RFB_LEPAS_MS) {
    rfAbaikanKode = 0;
    return false;
  }
  rfAbaikanMs = now;
  return true;
}

// Tombol baru disimpan setelah ditekan dua kali dengan kode yang sama, supaya sinyal remote orang lain yang lewat sekali, atau
// sinyal yang salah terbaca, tidak ikut terdaftar.
enum RfTekan : uint8_t { RF_MASIH_DITEKAN, RF_TEKAN_PERTAMA, RF_TEKAN_KEDUA };
static uint32_t      rfCalonKode = 0;
static unsigned long rfCalonMs   = 0;
static inline void rfMulaiRekam() { rfCalonKode = 0; }
static RfTekan rfTerimaRekaman(uint32_t code, unsigned long now) {
  const bool sama = (code == rfCalonKode);
  const bool tekanBaru = (unsigned long)(now - rfCalonMs) >= RFB_JEDA_MS;
  rfCalonKode = code;
  rfCalonMs   = now;
  if (!sama) return RF_TEKAN_PERTAMA;
  return tekanBaru ? RF_TEKAN_KEDUA : RF_MASIH_DITEKAN;
}

// Pemanggil menyimpan cfg bila berhasil. false = tombol itu sudah dipakai remote yang satunya. Di remote yang sama, kodenya pindah fungsi.
static bool rfRekamKode(uint8_t nomor, uint32_t code) {
  const uint8_t awal = nomor <= 4 ? 1 : 5, lain = nomor <= 4 ? 5 : 1;
  for (uint8_t i = 0; i < 4; i++) if (rfKodeBiasa(lain + i) == code) return false;
  for (uint8_t i = 0; i < 4; i++) if (rfKodeBiasa(awal + i) == code) rfKodeBiasa(awal + i) = 0;
  rfKodeBiasa(nomor) = code;
  if (nomor > 4) rfCadanganSave();
  return true;
}

// nullptr = kedua remote, "1" = Utama, "2" = Cadangan. Pemanggil menyimpan cfg bila berhasil.
static bool rfHapusRemote(const char* pilihan) {
  const bool semua = pilihan == nullptr;
  if (!semua && (pilihan[1] != '\0' || (pilihan[0] != '1' && pilihan[0] != '2'))) return false;
  if (semua || pilihan[0] == '1') for (uint8_t i = 0; i < 4; i++) *rfUtama[i] = 0;
  if (semua || pilihan[0] == '2') {
    memset(rfCadangan, 0, sizeof(rfCadangan));
    rfCadanganSave();
  }
  return true;
}
