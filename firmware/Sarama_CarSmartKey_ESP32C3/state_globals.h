#pragma once
#include <Arduino.h>
#include <WiFi.h>
#include <WebServer.h>
#include <WiFiUdp.h>
#include <WebSocketsServer.h>
#include <RCSwitch.h>
#include <NimBLEDevice.h>
#include "config.h"
#include "shared_utils.h"

// ============================================================================
// STRUKTUR EEPROM + CRC16-CCITT
// ============================================================================
static const uint8_t EEPROM_MAGIC = 0xCB;

struct MobilConfig {
  uint8_t  magic;
  char     ssid[33];
  char     pass[65];
  char     deviceSerial[24];
  bool     wifiProvisioned;
  bool     modeAman;
  bool     modeSilent;
  bool     remoteRFAktif;
  bool     autoLockRem;
  bool     modeProximity;
  int8_t   rssiBuka;
  int8_t   rssiKunci;
  uint16_t durasiCrankMs;
  uint16_t durasiEcuMs;
  uint32_t rfKunci;
  uint32_t rfBuka;
  uint32_t rfMesin;
  uint32_t rfModeAman;
  uint8_t  cadangan[6];    // Bekas setelan AUX (dihapus). Dipertahankan agar setelan tersimpan tetap terbaca
  uint16_t crc16;
};

MobilConfig cfg;
bool eepromDirty = false;
unsigned long eepromDirtySinceMs = 0;
uint8_t vibSensitivityLevel = 2; // 1=Rendah (Parkir Ramai), 2=Normal, 3=Tinggi (Parkir Sepi)
unsigned long acOnlyStartedMs = 0; // Timer Auto-Cutoff ACC anti-aki tekor (20 menit / aki lemah)
unsigned long kontakOnSinceMs = 0; // Timer Auto-OFF Kontak IG1/ON idle 3 menit jika mesin tidak hidup

// Objek server & periferal
RCSwitch         mySwitch = RCSwitch();
WebServer        server(HTTP_PORT);
WebSocketsServer webSocket(WS_PORT);
WiFiUDP          udp;

// BLE 5.0 State
static NimBLEServer*         carBleServer     = nullptr;
static NimBLECharacteristic* carBleStatusChar = nullptr;
static portMUX_TYPE          bleMux           = portMUX_INITIALIZER_UNLOCKED;
static const uint8_t         CAR_BLE_CMD_QUEUE_SIZE = 8;
static char                  bleCmdQueue[CAR_BLE_CMD_QUEUE_SIZE][224] = {{0}};
static uint8_t               bleCmdHead = 0;
static uint8_t               bleCmdTail = 0;
static uint8_t               bleCmdCount = 0;
static bool                  blePendingChallenge = false;
static bool                  bleStatusNotifyPending = false;
bool                         otaUploadSeen = false;
bool                         otaUpdateAuth = false;
unsigned long                wifiConnectedSinceMs = 0;
uint8_t                      currentCpuMhz = 160;

bool     bleClientConnected    = false;
bool     bleClientAuthed       = false;
uint8_t  bleClientPhoneSlot    = 0;
uint16_t bleConnHandle         = 0xFFFF;
int8_t   bleLastRssi           = -127;
char     bleClientNonce[33]    = {0};
char     bleClientSessionKey[31] = {0};
uint32_t bleClientCmdSeq       = 0;

// WebSocket & Auth Rate Limit
bool     wsClientAuthed[WEBSOCKETS_SERVER_CLIENT_MAX]      = {false};
uint8_t  wsClientPhoneSlot[WEBSOCKETS_SERVER_CLIENT_MAX]   = {0};
char     wsClientNonce[WEBSOCKETS_SERVER_CLIENT_MAX][33]   = {{0}};
char     wsClientSessionKey[WEBSOCKETS_SERVER_CLIENT_MAX][31] = {{0}};
uint32_t wsClientCmdSeq[WEBSOCKETS_SERVER_CLIENT_MAX]      = {0};
unsigned long wsClientConnectedMs[WEBSOCKETS_SERVER_CLIENT_MAX] = {0};

// Status Kendaraan Mobil
bool     inSetupApMode           = false;
bool     setupApClosedByTimeout  = false;
unsigned long setupApIdleSinceMs = 0;
bool     pintuTerkunci           = false;
bool     pintuTungguTutup        = false;
unsigned long pintuTutupDebounceMs = 0;
bool     kontakHidup             = false;
bool     acHidup                 = false;
bool     mesinHidup              = false;
bool     hazardAktif             = false;
bool     engineDetectedByVolt    = false;
bool     engineCrankedThisCycle  = false; // Starter pernah berputar sejak kontak ON: mesin MUNGKIN hidup walau voltase tidak membuktikannya
unsigned long lastCrankEndMs     = 0;     // Saat starter terakhir berhenti berputar
float    preCrankRestVolts       = 0.0f;  // Voltase istirahat sebelum crank (dipakai deteksi pengisian pasca-crank)
bool     batteryLowActive        = false;
bool     batteryOverchargeActive = false;
float    cachedBatteryVolts      = 0.0f;
int16_t  batOffsetMv             = 0;     // Kalibrasi tegangan aki (-500..+500 mV)
float    lastCrankMinVolts       = 0.0f;
float    crankBaselineVolts      = 0.0f;
uint8_t  smartCrankRiseTicks     = 0;
unsigned long smartCrankRiseSinceMs = 0;
float    cachedTempC             = 0.0f;

bool     autoLockedByAway        = false; // Terkunci otomatis: hanya jenis ini yang boleh terbuka saat pemilik kembali
bool     terbukaOlehJarak        = false; // Dibuka karena HP mendekat dan pintunya belum dibuka
bool     tungguPergiLama         = false; // Tadi terbuka tetapi tidak dipakai: cegah buka-tutup berulang
bool     hpPergi                 = false; // HP pemilik sudah pergi sejak mobil terkunci
bool     alarmPintuAktif         = false;
unsigned long alarmPintuStartedMs   = 0;
uint8_t  alarmVibCycleCount         = 0;
unsigned long vibWarnAwayAtMs       = 0;
unsigned long vibLastFullAlarmMs    = 0;
unsigned long vibLastAudioOrRelayMs = 0;
bool     alarmRemAktif           = false; // Setelan "Alarm Rem Parkir", tersimpan di NVS
bool     alarmRemBunyi           = false;
unsigned long remDiinjakTerkunciMs = 0;   // Rem diinjak selagi mobil terkunci: alarm rem berbunyi setelah jeda singkat
bool     vibSensorOn             = true;  // Sakelar Sensor Getar dari aplikasi, tersimpan di NVS
bool     bengkelModeActive       = false;
unsigned long bengkelModeStartedMs = 0;
bool     antiBegalAktif          = true;   // Disimpan terpisah di EEPROM offset 256 agar tidak merusak struct lama saat OTA
bool     rfAllowNoPhone          = false;  // Disimpan terpisah di EEPROM offset 264; default false (wajib HP BLE dekat)
bool     emergencyPinEnabled     = false;  // Disimpan terpisah di EEPROM offset 268; default false
uint8_t  emergencyPin[4]         = {0, 0, 0, 0};
bool     emergencyPinTripActive  = false;
bool     emergPinRearmAfterExit  = false;
bool     emergPinRearmDoorSeen   = false;
unsigned long emergPinRearmSinceMs = 0;
bool     emergPinEntryActive     = false;
bool     emergPinWaitEnterRelease = false;
uint8_t  emergPinDigitIdx        = 0;
uint8_t  emergPinCurrentClicks   = 0;
uint8_t  emergPinEntered[4]      = {0, 0, 0, 0};
uint8_t  emergPinFailCount       = 0;
unsigned long emergPinLastActivityMs = 0;
unsigned long emergPinLastReleaseMs  = 0;
unsigned long emergPinLockedUntilMs  = 0;
bool     moduleTempHighActive    = false;
char     lastAlarmReason[20]     = "none";
enum HijackStage : uint8_t { HIJACK_IDLE = 0, HIJACK_WARN = 1, HIJACK_SIREN = 2, HIJACK_WAIT_BRAKE = 3, HIJACK_CUT = 4 };
HijackStage   hijackStage                = HIJACK_IDLE;
bool          hijackDoorOpenedDuringDrive = false;
bool          hijackDismissedThisTrip    = false;
bool          ownerSeenThisTrip          = false; // HP pemilik pernah terhubung sejak mesin hidup (syarat anti-begal: pemilik MENGHILANG)
unsigned long hijackStartedMs            = 0;
unsigned long hijackLastWarnBeepMs       = 0;
uint8_t       hijackOverrideClicks       = 0;
unsigned long hijackOverrideFirstMs      = 0;
unsigned long hijackStopHoldStartMs      = 0;
unsigned long hijackDoorClosedMs         = 0; // Pintu ditutup lagi selagi HP pemilik masih terjangkau
unsigned long hijackCutMs                = 0; // Saat bahan bakar/ECU diputus
uint8_t       cutoffBegalSec             = 0;  // Bawaan mati; 0/30/60/120/180 detik setelah sirine
bool     remoteStartActive       = false; // Mesin dihidupkan dari luar (aplikasi / tombol 4) dan belum ada yang mengemudikan
unsigned long remoteStartEndAtMs = 0;     // Batas waktu Panaskan; 0 = start biasa, mesin tidak mati sendiri
bool     amanSebelumStartLuar    = false; // Mobil sedang terkunci saat dihidupkan dari luar: bila dimatikan lagi tanpa dipakai, kembali terkunci
bool     terakhirTanpaHp         = false; // Mobil terakhir dibuka / dihidupkan dengan remote atau PIN, tanpa HP di dekatnya
bool     remSejakPintu           = false; // Rem diinjak sejak pintu terakhir dibuka (kontak ON): pengemudi masih di kursinya
bool     kunciDariDalam          = false; // Pintu terkunci selagi pengemudi di dalam: dibuka lagi saat kontak dimatikan
bool     bukaSaatMatiPerlu       = false; // Pernah terkunci dari dalam di perjalanan ini (tetap berlaku walau satu pintu sudah dibuka)
bool     tundaKunciOtomatis      = false; // Pintu sengaja dibuka saat mesin hidup: jangan dikunci lagi sebelum ada pintu dibuka
bool          bukaRemTanganAktif  = false; // Setelan: rem tangan ditarik = kunci dibuka
bool          accTahanAktif       = false; // Setelan: ACC bertahan sesudah mesin dimatikan
unsigned long accTahanSampaiMs    = 0;     // 0 = ACC tidak sedang ditahan
bool          peringatanPintuSudah = false; // Satu peringatan per pintu terbuka
bool          isiLemahAktif       = false;
uint16_t      servisIntervalJam   = 0;     // 0 = pengingat servis mati
bool          batasStartLuarAktif = true;  // Setelan: batas 30 menit untuk mesin yang dihidupkan dari luar
unsigned long batasStartLuarAtMs  = 0;     // 0 = tanpa batas
bool          batasStartLuarDiingatkan = false;
uint32_t      detikMesin          = 0;     // Total waktu mesin hidup sejak modul dipasang
uint32_t      detikMesinServis    = 0;     // Nilai detikMesin saat servis terakhir
unsigned long bukaTertundaPadaMs = 0;     // Buka kunci otomatis yang sedang menunggu jeda (0 = tidak ada)
bool     carAutoRelockArmed      = false; // OEM Re-Arm: kunci ulang otomatis jika pintu tidak dibuka & kontak OFF 45 dtk
unsigned long carAutoRelockStartedMs = 0;
static const unsigned long CAR_AUTO_RELOCK_IDLE_MS = 45000UL;
bool     wifiModemSleepActive    = false; // True saat WiFi diturunkan ke modem sleep saat parkir (hemat aki)
bool     wifiSessionVerified     = false;
uint8_t  wifiSessionBssid[6]     = {0};
bool     wifiSessionBssidValid   = false;
bool     wifiCutoffByLowBatt     = false; // True saat WiFi STA dimatikan sementara akibat aki kritis (<11.4V)
bool          wifiRadioParkedOff        = false;
unsigned long wifiWakeWindowUntilMs     = 0;
unsigned long lastWifiActiveOrEngagedMs = 0;
bool          wifiParkPending           = false;
unsigned long wifiParkPendingAtMs       = 0;
void parkCarWifiRadioForBlePowerSave();
void wakeCarWifiRadioOnDemand(unsigned long now);
unsigned long battLowSinceMs     = 0;
int8_t   wsActiveReplyClient     = -1;    // Klien WS yang sedang menunggu balasan ackId (hindari double-send)
const char* wsActiveReplyAckId   = nullptr;
bool     wsAckReplySent          = false;
bool     otaRebootPending        = false;
unsigned long otaRebootAtMs      = 0;

static inline bool hasAuthenticatedWsClient() {
  for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
    if (wsClientAuthed[i]) return true;
  }
  return false;
}

enum StartState { START_IDLE, START_WAIT_ECU, START_CRANKING, START_RETRY_WAIT, START_WAIT_AC };
StartState    startState = START_IDLE;
unsigned long startTimer = 0;
uint8_t       carAutoRetryCount = 0;
float         carRetryBaselineVolts = 0.0f;
float         carRetryMinVolts      = 0.0f;

uint8_t       pinPulsaAktif = 255;
unsigned long pulsaTimer    = 0;

// Buzzer (K6) & Sein/Hazard (K7) non-blocking
int           buzSisaBip             = 0;
int           buzOnMs                = 120;
int           buzOffMs               = 180;
bool          buzSedangNyala         = false;
unsigned long buzTimer               = 0;
Ticker        buzCutoffTicker;
volatile bool buzHardwareCutoffFired = false;
Ticker        carStarterGuardTicker;
volatile unsigned long carLoopBeatMs        = 0;
volatile unsigned long carStarterDeadlineMs = 0;
volatile bool          carStarterCutByGuard = false;

int           seinSisaKedip   = 0;
bool          seinSedangNyala = false;
unsigned long seinTimer       = 0;
unsigned long seinOnMs        = 240;
unsigned long seinOffMs       = 220;

uint8_t       cariSisaSet     = 0;     // Set bunyi Cari Mobil yang belum selesai (termasuk yang sedang berbunyi). 0 = tidak mencari

// Debounce Input Fisik Mobil
bool          remLastRaw               = false;
bool          remStable                = false;
unsigned long remChangedMs             = 0;
bool          handbrakeLastRaw         = false;
bool          handbrakeStable          = false;
unsigned long handbrakeChangedMs       = 0;
bool          ignSenseLastRaw          = false;
bool          ignSenseStable           = false;
unsigned long ignSenseChangedMs        = 0;
bool          ignTamperActive          = false;
bool          immoCutActive            = false;
bool          tombolLastRaw            = false;
bool          tombolStable             = false;
unsigned long tombolChangedMs          = 0;
unsigned long tombolHoldStartMs        = 0;
bool          tombolEmergencyStopFired = false;
unsigned long resetBtnHoldStart        = 0;
int           countPushNonRem   = 0;
bool          wifiTerhubungPrev = false;
const char*   lastResetReasonCode = "power_on";
uint32_t      deviceBootCount     = 0;
uint32_t      stateSeq            = 1;
char          lastStateSource[16] = "boot";

static inline void setStateSource(const char* src) {
  if (src == nullptr || src[0] == '\0') return;
  strncpy(lastStateSource, src, sizeof(lastStateSource) - 1);
  lastStateSource[sizeof(lastStateSource) - 1] = '\0';
}

// "Remote ditolak" / "tanpa pemilik" adalah kejadian sekali: status berkala sesudahnya tidak boleh mengulang peringatannya di HP
static inline void sumberStatusBerkala() {
  static const char* const SEKALI[] = {"rf_blocked", "rf_brake", "rf_door", "rf_tolak", "no_owner"};
  for (const char* s : SEKALI) if (strcmp(lastStateSource, s) == 0) { setStateSource("auto"); return; }
}
static inline void bumpStateSeq(const char* src = nullptr) {
  if (src != nullptr) setStateSource(src);
  stateSeq++;
  if (stateSeq == 0) stateSeq = 1;
}

// RF Learning & Hold Timer
// Nomor sama dengan perintah rflearn/N dan "rfLearn" di status; +4 = remote Cadangan. Kode Cari Mobil disimpan di cfg.rfModeAman.
enum RfLearnSlot : uint8_t { RF_LEARN_NONE = 0, RF_LEARN_KUNCI = 1, RF_LEARN_BUKA = 2, RF_LEARN_CARI = 3, RF_LEARN_MESIN = 4 };
RfLearnSlot   rfLearnSlot       = RF_LEARN_NONE;
uint8_t       rfSaveSeq         = 0; // Naik setiap kode remote tersimpan, supaya aplikasi tahu perekaman berhasil
unsigned long rfLearnStartMs    = 0;
unsigned long rfMesinHoldStart  = 0;
unsigned long rfMesinLastPkt    = 0;
bool          rfMesinFired      = false;
uint8_t       rfMesinSeqCount   = 0;
unsigned long rfMesinLastSeqMs  = 0;
unsigned long lastRfCode        = 0;
unsigned long lastRfMs          = 0;

// 74HC595 8-Relay Shift Register (PCB V4.3 Box X3)
static volatile uint8_t relayShiftState = 0x00;
static portMUX_TYPE     srMux           = portMUX_INITIALIZER_UNLOCKED;

inline void flushRelayShiftRegister() {
  portENTER_CRITICAL(&srMux);
  uint8_t val = relayShiftState;
  digitalWrite(PIN_SR_LATCH, LOW);
  for (int8_t b = 7; b >= 0; b--) {
    digitalWrite(PIN_SR_CLK, LOW);
    digitalWrite(PIN_SR_DATA, (val & (1U << b)) ? HIGH : LOW);
    digitalWrite(PIN_SR_CLK, HIGH);
  }
  digitalWrite(PIN_SR_LATCH, HIGH);
  portEXIT_CRITICAL(&srMux);
}

// Kunci kontak asli sedang ON dan menyuplai IG1/ACC/IG2 sendiri. Selama itu relay K1/K2/K8 modul sengaja dibiarkan lepas:
// bila K1 ikut menarik, IGN_SENSE akan selalu terbaca ON dan modul tidak pernah tahu kapan kunci diputar OFF.
bool originalKeyActive = false;

inline void setRelayPin(uint8_t pinOrBit, bool on) {
  if (originalKeyActive && (pinOrBit == PIN_KONTAK || pinOrBit == PIN_AC || pinOrBit == PIN_IG2)) on = false;
  if (pinOrBit < 8) {
    portENTER_CRITICAL(&srMux);
    if (on) relayShiftState |= (uint8_t)(1U << pinOrBit);
    else    relayShiftState &= (uint8_t)~(1U << pinOrBit);
    portEXIT_CRITICAL(&srMux);
    flushRelayShiftRegister();
  } else {
    digitalWrite(pinOrBit, on ? HIGH : LOW);
  }
}

// Forward declarations
String buildStatusJson(const char* ackId = nullptr);
String buildCarHandshakeJson();
void broadcastStatusAll();
void saveConfig();
void flushConfigNow();
void persistJamMesin();
void setModeAman(bool aktif);
void aksiKunciPintu(bool olehMenjauh = false);
void aksiBukaPintu(unsigned long jedaPulsaMs = 0);
void aksiStartMesin(bool dariLuar = false, unsigned long batasMs = 0, bool disarmModeAman = false);
void aksiMatikanMesin(bool autoUnlockPintu = false, bool skipBeep = false);
void aksiKontakOn();
void aksiAcOn();
void aksiAcOff();
void aksiCrankSaja();
enum CarCmdStatus : uint8_t { CAR_CMD_OK = 0, CAR_CMD_UNKNOWN = 1, CAR_CMD_STARTER_BUSY = 2, CAR_CMD_REJECTED = 3, CAR_CMD_INVALID = 4 };
static const char* carStartRejectReason = nullptr; // Alasan penolakan starter terakhir (nullptr = diterima)
bool startCarRfLearnSlot(RfLearnSlot slot);
void enterCarSetupApMode(bool fromRuntime = true);
CarCmdStatus eksekusiPerintah(String cmd, const char* source);

// --- Penjaga Anti-Begal & Anti-Maling ---
bool          ownerPaired      = false; // HP pemilik pernah terverifikasi; unit pabrik belum mewajibkan HP untuk start
bool          remoteStartAllowed = true; // Izin start jarak jauh (aplikasi / RF). Matikan untuk mobil manual tanpa switch Netral
bool          hijackPersisted  = false; // Anti-begal sedang berjalan (tersimpan: cabut aki -> tetap terkunci)
bool          driveAuthorized  = false; // Perjalanan ini dimulai dengan izin sah -> boleh starter ulang bila mesin mogok
unsigned long lastOwnerNearMs  = 0;
unsigned long startGrantUntilMs = 0;    // Izin start sementara (buka kunci dari aplikasi / RF tanpa HP / mesin baru dimatikan)
uint8_t       pinFailTotal     = 0;     // Tersimpan permanen agar cabut aki tidak mereset masa kunci PIN
float         bleRssiAvg       = -127.0f;
uint8_t       bleRssiSamples   = 0;
void          persistGuardState();
// Batas waktu mesin dimatikan otomatis setelah sirine anti-begal menyala. 0 = tunggu kendaraan berhenti/kontak OFF.
static inline bool validCutoffSec(long s) { return s == 0 || s == 30 || s == 60 || s == 120 || s == 180; }
bool          rfPacketRolling  = false; // Paket RF yang sedang diproses berasal dari remote rolling code yang sah
