#pragma once

// ============================================================================
// DAFTAR PERINTAH MOTOR (berkas ini identik di firmware ESP8266 dan ESP32-C3)
// Satu-satunya tempat perintah aplikasi dijalankan. WebSocket, Bluetooth, dan HTTP
// hanya memeriksa hak akses, memanggil jalankanPerintahMotor(), lalu membalas hasilnya.
// ============================================================================

enum MotorCmdStatus : uint8_t {
  MOTOR_CMD_OK,            // Dijalankan (aturan keselamatan di action* tetap berlaku)
  MOTOR_CMD_STATUS,        // Tidak ada yang perlu dijalankan lagi: cukup balas status terkini
  MOTOR_CMD_UNKNOWN,       // Perintah tidak ada di firmware ini
  MOTOR_CMD_INVALID,       // Perintah ada, tetapi isian atau kondisinya tidak memenuhi syarat
  MOTOR_CMD_STARTER_BUSY,
  MOTOR_CMD_SLEEP_REJECTED
};

// Balasan penolakan yang sama untuk semua jalur
static const char* motorCmdErrorJson(MotorCmdStatus status) {
  switch (status) {
    case MOTOR_CMD_INVALID:        return "{\"type\":\"error\",\"ok\":false,\"code\":\"INVALID_VALUE\",\"message\":\"Isian tidak sesuai, atau motor belum dalam Mode Normal dengan kontak OFF.\"}";
    case MOTOR_CMD_STARTER_BUSY:   return "{\"type\":\"error\",\"ok\":false,\"code\":\"STARTER_BUSY\",\"message\":\"Tunggu proses starter selesai terlebih dahulu.\"}";
    case MOTOR_CMD_SLEEP_REJECTED: return "{\"type\":\"error\",\"ok\":false,\"code\":\"SLEEP_REJECTED\",\"message\":\"Matikan kontak dan mesin motor terlebih dahulu.\"}";
    default:                       return "{\"type\":\"error\",\"ok\":false,\"code\":\"UNKNOWN_CMD\",\"message\":\"Perintah tidak dikenali.\"}";
  }
}

static inline bool isStarterSequenceBusy() {
  return dsPhase != DS_IDLE || starterPreDelayActive;
}

static MotorCmdStatus hasilIsian(bool diterima) {
  return diterima ? MOTOR_CMD_OK : MOTOR_CMD_INVALID;
}

void disconnectPhoneSlotClients(uint8_t targetSlot, int8_t exceptWsNum, bool exceptBle);


// source: "ws", "ble", atau "http". starterOwner: nomor klien WebSocket yang menahan tombol starter, -1 bila bukan WebSocket.
MotorCmdStatus jalankanPerintahMotor(const String& cmd, const char* source, int8_t starterOwner) {
  const unsigned long now = millis();
  static unsigned long lastCmdMs = 0UL;
  static char lastCmd[48] = "";

  if (cmd.length() == 0 || cmd.equalsIgnoreCase("sistem/status")) return MOTOR_CMD_STATUS;

  // Perintah pengaman tidak pernah ditahan
  const bool pengaman = cmd.equalsIgnoreCase("kontak/off") ||
                        cmd.equalsIgnoreCase("mesin/stop") ||
                        cmd.equalsIgnoreCase("starter/tekan") ||
                        cmd.equalsIgnoreCase("starter/lepas") ||
                        cmd.equalsIgnoreCase("keamanan/aman") ||
                        cmd.equalsIgnoreCase("mesin/pemanasan/batal");
  if (!pengaman) {
    // Perintah identik dalam 100 ms (ketukan ganda, atau kiriman ulang dari jalur lain) cukup dijalankan sekali
    if (lastCmdMs != 0UL && lastCmd[0] != '\0' && cmd.equalsIgnoreCase(lastCmd) && (unsigned long)(now - lastCmdMs) < 100UL) {
      return MOTOR_CMD_STATUS;
    }
    // Transisi starter sedang berjalan (senyap)
    if (isStarterSequenceBusy() && !cmd.equalsIgnoreCase("pencarian/bunyi")) {
      if (startsWithIgnoreCase(cmd, "startercal")) return MOTOR_CMD_STARTER_BUSY;
      if (cmd.equalsIgnoreCase("daya/hemat")) return MOTOR_CMD_SLEEP_REJECTED;
      return MOTOR_CMD_STATUS;
    }
    copySafeCString(lastCmd, sizeof(lastCmd), cmd.c_str());
    lastCmdMs = now;
  }

  setStateSource(source);

  // --- Kontak, mesin, dan kunci ---
  if (cmd.equalsIgnoreCase("kontak/on"))              { actionKontakOn(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("kontak/off") ||
      cmd.equalsIgnoreCase("mesin/stop"))             { actionKontakOff(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("starter/tekan"))          { actionStarterPress(starterOwner); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("starter/lepas"))          { actionStarterRelease(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("mesin/start"))            { actionLangsungHidup(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("mesin/pemanasan"))        { actionPemanasanStart(WARMUP_DEFAULT_MS); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("mesin/pemanasan/batal"))  { actionPemanasanBatal(); return MOTOR_CMD_OK; }
  if (startsWithIgnoreCase(cmd, "mesin/pemanasan/")) {
    const long sec = cmd.substring(16).toInt();
    actionPemanasanStart(sec > 0 ? (unsigned long)sec * 1000UL : WARMUP_DEFAULT_MS);
    return MOTOR_CMD_OK;
  }
  if (cmd.equalsIgnoreCase("keamanan/aman"))          { actionModeAman(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("keamanan/normal"))        { actionModeNormal(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("pencarian/bunyi"))        { actionCariMotor(); return MOTOR_CMD_OK; }

  // --- Sakelar fitur ---
  if (cmd.equalsIgnoreCase("fitur/proximity/on"))     { actionAutoStartOn(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/proximity/off"))    { actionAutoStartOff(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/keyless/buka"))  { actionKeylessStart(false); actionAutoStartOn(); return MOTOR_CMD_OK; } // Hanya kunci dan buka
  if (cmd.equalsIgnoreCase("fitur/keyless/penuh")) { actionKeylessStart(true); actionAutoStartOn(); return MOTOR_CMD_OK; }  // Sekaligus menyalakan
  if (cmd.equalsIgnoreCase("fitur/standar/uji"))      return hasilIsian(actionUjiStandar());
  if (cmd.equalsIgnoreCase("fitur/standar/lulus"))    return hasilIsian(actionJawabUjiStandar(true));
  if (cmd.equalsIgnoreCase("fitur/standar/gagal"))    return hasilIsian(actionJawabUjiStandar(false));
  if (cmd.equalsIgnoreCase("fitur/proximity/kalibrasi")) return actionKalibrasiJarak() ? MOTOR_CMD_OK : MOTOR_CMD_INVALID;
  if (cmd.equalsIgnoreCase("fitur/proximity/jauh"))   { actionJarakPlus(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/proximity/dekat"))  { actionJarakMin(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/proximity/reset"))  { actionResetJarak(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/senyap/on"))        { actionModeSenyap(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/senyap/off"))       { actionModeBunyi(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/remote_rf/on"))     { actionRemotOn(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/remote_rf/off"))    { actionRemotOff(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/getar/on"))         { actionGetarOn(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/getar/off"))        { actionGetarOff(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/bengkel/on"))       { actionModeBengkelOn(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/bengkel/off"))      { actionModeBengkelOff(); return MOTOR_CMD_OK; }

  // --- Keamanan dengan nilai ---
  if (startsWithIgnoreCase(cmd, "fitur/getar/level/")) {
    const long lv = cmd.substring(18).toInt();
    if (lv < 1 || lv > 3) return MOTOR_CMD_INVALID;
    actionSetGetarLevel((uint8_t)lv);
    return MOTOR_CMD_OK;
  }
  if (startsWithIgnoreCase(cmd, "fitur/cutoff_begal/")) {
    const long sec = cmd.substring(19).toInt();
    if (cmd.length() <= 19 || !isDigit(cmd.charAt(19)) || !validCutoffSec(sec)) return MOTOR_CMD_INVALID;
    actionSetCutoffBegalSec((uint8_t)sec);
    return MOTOR_CMD_OK;
  }
  if (startsWithIgnoreCase(cmd, "fitur/anti_begal_kunci/")) {
    const long sec = cmd.substring(23).toInt();
    if (cmd.length() <= 23 || !isDigit(cmd.charAt(23)) || !(sec == 0 || sec == 10 || sec == 15 || sec == 20)) return MOTOR_CMD_INVALID;
    actionSetAntiBegalKeySec((uint8_t)sec);
    return MOTOR_CMD_OK;
  }
  if (startsWithIgnoreCase(cmd, "fitur/pin_darurat/set/")) {
    String pin = cmd.substring(22);
    pin.trim();
    return hasilIsian(pin.length() == 4 && actionSetEmergencyPin(pin.c_str()));
  }
  if (cmd.equalsIgnoreCase("fitur/pin_darurat/off"))  { actionDisableEmergencyPin(); return MOTOR_CMD_OK; }

  // --- Akses sementara dan remote ---
  if (cmd.equalsIgnoreCase("fitur/rf_tanpa_hp/on"))   { actionSetRfAllowNoPhone(true); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/rf_tanpa_hp/off"))  { actionSetRfAllowNoPhone(false); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("fitur/rf_tanpa_hp/selalu")) { actionSetRfAllowNoPhone(true, PASS_SELALU); return MOTOR_CMD_OK; }
  if (startsWithIgnoreCase(cmd, "fitur/rf_tanpa_hp/on/")) {
    const long hours = cmd.substring(21).toInt();
    if (!validPassHours(hours)) return MOTOR_CMD_INVALID;
    actionSetRfAllowNoPhone(true, (uint16_t)hours);
    return MOTOR_CMD_OK;
  }
  // Remote biasa: izin sendiri, karena sinyalnya bisa direkam. Menyala berarti ikut izin "Tanpa HP".
  if (cmd.equalsIgnoreCase("fitur/rf_biasa_tanpa_hp/on")) {
    aturRemoteBiasaTanpaHp(true);
    if (rfAllowNoPhone) { queueBeep(2); broadcastWsStatus(); }
    else actionSetRfAllowNoPhone(true, PASS_SELALU);
    return MOTOR_CMD_OK;
  }
  if (cmd.equalsIgnoreCase("fitur/rf_biasa_tanpa_hp/off")) { aturRemoteBiasaTanpaHp(false); queueBeep(1); broadcastWsStatus(); return MOTOR_CMD_OK; }
  if (startsWithIgnoreCase(cmd, "fitur/pinjam/")) {
    if (!setLoanHours(cmd.substring(13).c_str())) return MOTOR_CMD_INVALID;
    queueBeep(loanMin > 0 ? 2 : 1);
    broadcastWsStatus();
    return MOTOR_CMD_OK;
  }
  if (startsWithIgnoreCase(cmd, "fitur/pin_tamu/set/")) {
    if (!setGuestPin(cmd.substring(19).c_str())) return MOTOR_CMD_INVALID;
    queueBeep(2);
    broadcastWsStatus();
    return MOTOR_CMD_OK;
  }
  if (cmd.equalsIgnoreCase("fitur/pin_tamu/off")) {
    clearGuestPin();
    queueBeep(1);
    broadcastWsStatus();
    return MOTOR_CMD_OK;
  }
  if (startsWithIgnoreCase(cmd, "rolling/daftar/")) {
    if (cfg.modeAman || kontakOn || !rollStartLearn(cmd.substring(15).c_str(), now)) return MOTOR_CMD_INVALID;
    forceBeepCount(1);
    broadcastWsStatus();
    return MOTOR_CMD_OK;
  }
  // Mendaftarkan remote biasa: rflearn/1..4 = Kunci, Buka, Cari, Mesin untuk remote Utama; 5..8 = remote Cadangan
  if (startsWithIgnoreCase(cmd, "rflearn/")) {
    const long slot = cmd.substring(8).toInt();
    const bool boleh = slot >= 1 && slot <= 8 && !cfg.modeAman && !kontakOn && !starterOn;
    setRfLearnMode(boleh ? (RfLearnTarget)slot : RF_LEARN_NONE, now);
    broadcastWsStatus();
    return hasilIsian(boleh);
  }
  if (cmd.equalsIgnoreCase("rfcancel"))               { setRfLearnMode(RF_LEARN_NONE, now); broadcastWsStatus(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("rfclear") || startsWithIgnoreCase(cmd, "rfclear/")) { // /1 = Utama, /2 = Cadangan
    if (cfg.modeAman || kontakOn || starterOn || !rfHapusRemote(cmd.length() > 7 ? cmd.c_str() + 8 : nullptr)) return MOTOR_CMD_INVALID;
    setRfLearnMode(RF_LEARN_NONE, now);
    saveConfig();
    flushConfigNow();
    forceLongBeepCount(1);
    broadcastWsStatus();
    return MOTOR_CMD_OK;
  }
  if (cmd.equalsIgnoreCase("rolling/batal"))          { rollLearnStep = 0; broadcastWsStatus(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("rolling/hapus") || startsWithIgnoreCase(cmd, "rolling/hapus/")) { // /1 = Utama, /2 = Cadangan
    if (!rollErase(cmd.length() > 13 ? cmd.c_str() + 14 : nullptr)) return MOTOR_CMD_INVALID;
    queueBeep(1);
    broadcastWsStatus();
    return MOTOR_CMD_OK;
  }

  // --- Kunci Ponsel Anti-Kloning (Ganti HP / HP Cadangan) ---
  if (cmd.equalsIgnoreCase("hp/izinkan/ganti")) {
    if (!phoneCallerIsPrimary() || cfg.modeAman || kontakOn || starterOn) return MOTOR_CMD_INVALID;
    phoneOpenPairWindow(1, now);
    queueBeep(2);
    broadcastWsStatus();
    return MOTOR_CMD_OK;
  }
  if (cmd.equalsIgnoreCase("hp/izinkan/cadangan")) {
    if (!phoneCallerIsPrimary() || !phoneLockActive() || cfg.modeAman || kontakOn || starterOn) return MOTOR_CMD_INVALID;
    phoneOpenPairWindow(2, now);
    queueBeep(2);
    broadcastWsStatus();
    return MOTOR_CMD_OK;
  }
  if (cmd.equalsIgnoreCase("hp/batal")) {
    if (!phoneCallerIsPrimary()) return MOTOR_CMD_INVALID;
    phoneCancelPairWindow();
    queueBeep(1);
    broadcastWsStatus();
    return MOTOR_CMD_OK;
  }
  if (cmd.equalsIgnoreCase("hp/hapus/2")) {
    if (!phoneCallerIsPrimary()) return MOTOR_CMD_INVALID;
    phoneRevokeBackup();
    disconnectPhoneSlotClients(2, -1, false);
    forceLongBeepCount(1);
    broadcastWsStatus();
    return MOTOR_CMD_OK;
  }
  if (cmd.equalsIgnoreCase("hp/lepas")) {
    if (!phoneCallerIsPrimary() || cfg.modeAman || kontakOn || starterOn) return MOTOR_CMD_INVALID;
    phoneClearAll();
    forceLongBeepCount(1);
    broadcastWsStatus();
    return MOTOR_CMD_OK;
  }

  // --- Perawatan ---
  if (startsWithIgnoreCase(cmd, "startercal/") || startsWithIgnoreCase(cmd, "startercal ")) {
    String args = cmd.substring(11);
    args.trim();
    int sep = args.indexOf('/');
    if (sep < 0) sep = args.indexOf(' ');
    if (sep < 0) sep = args.indexOf(',');
    if (sep <= 0 || !isDigit(args.charAt(0)) || !isDigit(args.charAt(sep + 1))) return MOTOR_CMD_INVALID;
    const long crank = args.substring(0, sep).toInt();
    const long pump  = args.substring(sep + 1).toInt();
    return actionSetStarterCalibration(
      (uint16_t)constrain(crank, (long)STARTER_CRANK_MIN_MS, (long)STARTER_CRANK_MAX_MS),
      (uint16_t)constrain(pump, (long)FUEL_PUMP_MIN_MS, (long)FUEL_PUMP_MAX_MS)
    ) ? MOTOR_CMD_OK : MOTOR_CMD_STARTER_BUSY;
  }
  if (cmd.equalsIgnoreCase("daya/hemat")) {
    if (kontakOn || starterOn || isStarterSequenceBusy()) return MOTOR_CMD_SLEEP_REJECTED;
    // Tidak perlu remote terdaftar: ESP32-C3 bangun lewat Bluetooth, ESP8266 lewat kunci kontak atau tombol starter
    if (!cfg.modeAman) {
      cfg.modeAman = true;
      asalKunci = KUNCI_MANUAL;
      keylessLupakan();
      saveConfig();
    }
    flushConfigNow();
    allRelaysOffSafe();
    sleepPending = true;                 // Jeda 80 ms agar balasan status sempat terkirim
    sleepPendingAtMs = millis() + 80UL;
    return MOTOR_CMD_STATUS;
  }

  // --- Khusus papan tertentu ---
#if defined(ESP32)
  if (cmd.equalsIgnoreCase("lampu/sein/on"))          { actionSeinOn(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("lampu/sein/off"))         { actionSeinOff(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("lampu/hazard"))           { actionHazardToggle(); return MOTOR_CMD_OK; }
  if (cmd.equalsIgnoreCase("wifi/on"))                { wifiParkPending = false; wakeWifiRadioOnDemand(millis()); return MOTOR_CMD_STATUS; }
  if (cmd.equalsIgnoreCase("wifi/off"))               { wifiParkPending = true; wifiParkPendingAtMs = millis() + 80UL; return MOTOR_CMD_STATUS; }
  if (startsWithIgnoreCase(cmd, "fitur/kalibrasi_aki/")) {
    const long mv = cmd.substring(20).toInt();
    if (cmd.length() <= 20 || mv < BATTERY_OFFSET_MV_MIN || mv > BATTERY_OFFSET_MV_MAX) return MOTOR_CMD_INVALID;
    actionSetBatOffsetMv((int16_t)mv);
    return MOTOR_CMD_OK;
  }
#endif

  return MOTOR_CMD_UNKNOWN;
}
