#pragma once

// ============================================================================
// OBJEK LAYANAN, STRUKTUR EEPROM, STATE RUNTIME & DEKLARASI LINTAS MODUL
// ============================================================================

WebServer server(HTTP_PORT);
WebSocketsServer webSocket(WS_PORT);
WiFiUDP          discoveryUdp;
RCSwitch rfSwitch = RCSwitch();

struct LegacyPersistStateV4 {
  uint8_t  magic;
  bool     modeAman;
  bool     silentMode;
  bool     remoteFisikOn;
  bool     autoStartOn;
  int8_t   rssiThreshold;
  uint32_t rfNormal;
  uint32_t rfAman;
  uint32_t rfBeep;
  uint32_t rfStartStop;
  bool     wifiProvisioned;
  char     wifiSsid[33];
  char     wifiPass[65];
  char     deviceSerial[24];
  uint16_t starterCrankMs;
  uint16_t fuelPumpDelayMs;
  uint16_t crc16;
};

struct PersistState {
  uint8_t  magic;
  bool     modeAman;
  bool     silentMode;
  bool     remoteFisikOn;
  bool     autoStartOn;
  int8_t   rssiThreshold; // Default -72 dBm (-47 s/d -86)
  uint32_t rfNormal;
  uint32_t rfAman;
  uint32_t rfBeep;
  uint32_t rfStartStop;
  bool     wifiProvisioned;
  char     wifiSsid[33];
  char     wifiPass[65];
  char     deviceSerial[24];
  uint16_t starterCrankMs;  // Durasi crank otomatis (400..2500 ms, default 1000 ms)
  uint16_t fuelPumpDelayMs; // Jeda pompa injeksi (0..4000 ms, 0 = karburator, default 2500 ms)
  bool     vibrationSensorOn; // ON/OFF Sensor Getar D0 dari Aplikasi/Serial (default mengikuti ENABLE_VIBRATION_SENSOR_D0)
  uint16_t crc16;           // Checksum CRC16-CCITT untuk validasi integritas EEPROM
};

PersistState cfg;
PersistState lastCommittedCfg;
bool         hasLastCommittedCfg = false;
static const int     EEPROM_EXT_KEYLESS_ADDR  = 440;
static const uint8_t EEPROM_EXT_KEYLESS_MAGIC = 0xB3;
bool         keylessStart = false; // Tingkat "Buka & Nyalakan". Bawaan hanya membuka: mesin dinyalakan pemilik dengan tombol starter
void         persistKeylessStart();
static const int     EEPROM_EXT_VIB_ADDR  = 400;
static const uint8_t EEPROM_EXT_VIB_MAGIC = 0xA5;
uint8_t      vibSensitivityLevel = 2; // 1=Rendah (Parkir Ramai), 2=Normal, 3=Tinggi (Parkir Sepi)
bool         vibSensitivityDirty = false;
void         actionSetGetarLevel(uint8_t level);

static const int     EEPROM_EXT_ANTIBEGAL_ADDR  = 404;
static const uint8_t EEPROM_EXT_ANTIBEGAL_MAGIC = 0xA6;
uint8_t      antiBegalKeySec     = 0; // 0=Mati, 10=Cepat (10 dtk), 15=Ideal (15 dtk), 20=Toleran (20 dtk)
bool         antiBegalKeyDirty   = false;
uint8_t      sanitizeAntiBegalKeySec(int sec);
void         actionSetAntiBegalKeySec(uint8_t sec);

static const int     EEPROM_EXT_EMERG_PIN_ADDR  = 408;
static const uint8_t EEPROM_EXT_EMERG_PIN_MAGIC     = 0xA7; // legacy plaintext
static const uint8_t EEPROM_EXT_EMERG_PIN_MAGIC_OBF = 0xA8; // per-device XOR obfuscated
bool         emergencyPinEnabled = false;
uint8_t      emergencyPin[4]     = {0, 0, 0, 0}; // 4 digit masing-masing 1..5
bool         emergencyPinDirty   = false;
bool         actionSetEmergencyPin(const char* digits4);
void         actionDisableEmergencyPin();

static const int     EEPROM_EXT_RF_NOPHONE_ADDR  = 416;
static const uint8_t EEPROM_EXT_RF_NOPHONE_MAGIC = 0xA8;
bool         rfAllowNoPhone      = false; // Default false: wajib HP (BLE terautentikasi dekat) untuk RF Unlock/Start
bool         rfAllowNoPhoneDirty = false;
void         actionSetRfAllowNoPhone(bool allow, uint16_t hours = 24);

static const int     EEPROM_EXT_BAT_CAL_ADDR  = 420;
static const uint8_t EEPROM_EXT_BAT_CAL_MAGIC_LEGACY = 0xA9; // Disimpan saat kompensasi D2 masih 0,48 V
static const uint8_t EEPROM_EXT_BAT_CAL_MAGIC = 0xAA;
int16_t      batOffsetMv         = 0;     // Offset kalibrasi tegangan aki (-500..+500 mV, default 0)
bool         batOffsetMvDirty    = false;
void         actionSetBatOffsetMv(int16_t offsetMv);
uint8_t      getStarterCooldownRemainingSec(unsigned long now);

// --- Status Motor, Koneksi & OTA ---
bool kontakOn                   = false;
bool engineStartedInCycle       = false;
bool crankAttemptedInCycle      = false; // Starter pernah berputar sejak kontak ON: mesin MUNGKIN hidup walau voltase tidak membuktikannya
bool starterOn                  = false;
bool starterPreDelayActive      = false;
bool hazardActive               = false;
bool seinPulseIsHigh            = false;
uint8_t seinPulseRemaining      = 0;
bool sleepModeActive            = false;
bool alarmTriggered             = false; // Aktif 10 dtk saat D2 dipaksa ON di Mode Aman
bool wifiWasConnected           = false;
bool wifiSessionVerified        = false;
uint8_t wifiSessionBssid[6]     = {0};
bool wifiSessionBssidValid      = false;
bool hotspotEverConnected       = false;
bool wifiConnectBeepDone        = false;
bool wifiDisconnectBeepDone     = false;
bool inSetupApMode              = false;
bool setupApIdleClosed          = false; // True bila Setup AP ditutup otomatis karena idle 10 mnt (unit belum diprovisioning)
bool wifiModemSleepActive       = false; // True saat WiFi parked-standby diturunkan ke WIFI_MODEM_SLEEP demi hemat aki
unsigned long wifiConnectedSinceMs = 0;
uint8_t currentCpuMhz           = 160;
bool hotspotCountdownWarnActive = false;
bool hotspotWarnPulse           = false;
bool bleAntiBegalWarnActive     = false;
bool keyAntiBegalWarnActive     = false;
bool keyAntiBegalWarnPulse      = false;
bool keyOffAutoLockArmed        = false;
bool keyOffAutoLockForce        = false;
bool rfUnlockedThisTrip         = false;
bool ownerSeenThisTrip          = false; // HP pemilik pernah tersambung selama kontak ON ini
bool emergencyPinTripActive     = false;
bool emergPinEntryActive        = false;
bool emergPinWaitEnterRelease   = false;
uint8_t emergPinDigitIdx        = 0;
uint8_t emergPinCurrentClicks   = 0;
uint8_t emergPinEntered[4]      = {0, 0, 0, 0};
uint8_t emergPinFailCount       = 0;
bool failSafeTriggered          = false;
bool wsServerRunning            = false;
bool mdnsRunning                = false;
bool udpDiscoveryRunning        = false;
bool eepromDirty                = false;
bool otaUpdateAuthorized        = false;
bool otaUpdateSucceeded         = false;
bool otaUploadSeen              = false;
bool otaMagicMarkerMatched      = false;
size_t otaMarkerMatchPos        = 0;
bool otaRebootPending           = false;
bool wifiSwitchPending          = false;
bool wifiResetPending           = false;
bool sleepPending               = false;
bool wifiParkPending            = false;
bool wifiParkedByLowBatt        = false;
uint8_t engineStallLowVoltTicks = 0;
bool bleClientConnected         = false;
bool bleClientAuthed            = false;
char bleClientNonce[33]         = {0};
char bleClientSessionKey[31]    = {0};
uint32_t bleClientCmdSeq        = 0;
uint8_t bleClientPhoneSlot      = 0;
uint8_t wsClientPhoneSlot[WEBSOCKETS_SERVER_CLIENT_MAX] = { 0 };
uint16_t bleConnHandle          = 0xFFFF;
int8_t bleLastRssi              = -127;
float cachedBatteryVolts        = 0.0f;
float lastCrankMinVolts         = 0.0f;
float crankBaselineVolts        = 0.0f;
uint8_t smartCrankRiseTicks     = 0;
unsigned long smartCrankRiseSinceMs = 0;
float cachedTempC               = 0.0f;
bool moduleTempHighActive       = false;
char lastAlarmReason[20]        = "none";
static inline void setMotorLastAlarmReason(const char* reason) {
  if (reason == nullptr || reason[0] == '\0') return;
  strncpy(lastAlarmReason, reason, sizeof(lastAlarmReason) - 1);
  lastAlarmReason[sizeof(lastAlarmReason) - 1] = '\0';
}
bool batteryLowActive           = false;
unsigned long batteryLowSinceMs = 0;
bool batteryOverchargeActive    = false;
unsigned long batteryOverchargeSinceMs = 0;
bool warmupWarnActive           = false;
unsigned long warmupWarnStartedMs   = 0;
unsigned long warmupWarnLastBlinkMs = 0;
bool warmupWarnPulse            = false;
void cancelWarmupWarn();
void warmupHabis(unsigned long now);
float enginePeakRunningV        = 0.0f;
bool engineRunningDetectedByVolt = false;
uint8_t starterCrankBurstCount  = 0;
unsigned long starterBurstWindowStartMs = 0;
unsigned long starterCooldownUntilMs    = 0;

unsigned long lastWifiAttemptMs         = 0;
unsigned long disconnectStartedMs       = 0;
unsigned long lastConnectedActivityMs   = 0;
unsigned long lastWifiActiveOrEngagedMs = 0; // Khusus timer auto-off radio WiFi (tidak di-reset oleh BLE idle)
bool          wifiRadioParkedOff        = false;
unsigned long wifiWakeWindowUntilMs   = 0;
unsigned long starterStartMs          = 0;
unsigned long starterPreDelayMs       = 0;
unsigned long seinTimerMs             = 0;
unsigned long seinActiveOnMs          = SEIN_FLASH_MS;
unsigned long seinActiveGapMs         = SEIN_GAP_MS;
unsigned long alarmTriggeredMs        = 0;
unsigned long alarmLastBlinkMs        = 0;
bool          alarmHornPulse          = false;
unsigned long eepromDirtySinceMs      = 0;
unsigned long lastTelemetryPushMs     = 0;
unsigned long hotspotWarnLastBlinkMs  = 0;
unsigned long keyAntiBegalStartedMs   = 0;
unsigned long keyAntiBegalWarnLastMs  = 0;
unsigned long keyOffAutoLockAtMs      = 0;
unsigned long emergPinLastActivityMs  = 0;
unsigned long emergPinLastReleaseMs   = 0;
unsigned long emergPinLockedUntilMs   = 0;
unsigned long otaRebootAtMs           = 0;
unsigned long wifiActionPendingAtMs   = 0;
unsigned long sleepPendingAtMs        = 0;
unsigned long wifiParkPendingAtMs     = 0;
int8_t        starterOwnerWsClient    = -1;
int           lastPushedRssi          = 0;
String        otaErrorMessage         = "";
String        pendingWifiSsid         = "";
String        pendingWifiPass         = "";
String        setupApSsid             = "";
const char*   lastResetReasonCode     = "power_on";
uint32_t      deviceBootCount         = 0;
uint32_t      stateSeq                = 1;
char          lastStateSource[16]     = "boot";
float         kontakPreCrankBaseV     = 0.0f;

static inline void setStateSource(const char* src) {
  if (src == nullptr || src[0] == '\0') return;
  strncpy(lastStateSource, src, sizeof(lastStateSource) - 1);
  lastStateSource[sizeof(lastStateSource) - 1] = '\0';
}

// "Remote ditolak" / "tanpa pemilik" adalah kejadian sekali: status berkala sesudahnya tidak boleh mengulang peringatannya di HP
static inline void sumberStatusBerkala() {
  if (strcmp(lastStateSource, "rf_blocked") == 0 || strcmp(lastStateSource, "no_owner") == 0) setStateSource("auto");
}
static inline void bumpStateSeq(const char* src = nullptr) {
  if (src != nullptr) setStateSource(src);
  stateSeq++;
  if (stateSeq == 0) stateSeq = 1;
}

// --- Autentikasi WebSocket (Challenge-Response HMAC-SHA256) & Rate Limit ---
bool          wsClientSessionAuthed[WEBSOCKETS_SERVER_CLIENT_MAX] = { false };
char          wsClientNonce[WEBSOCKETS_SERVER_CLIENT_MAX][33]     = { { 0 } };
char          wsClientSessionKey[WEBSOCKETS_SERVER_CLIENT_MAX][31] = { { 0 } };
uint32_t      wsClientCmdSeq[WEBSOCKETS_SERVER_CLIENT_MAX]         = { 0 };
unsigned long wsClientConnectedMs[WEBSOCKETS_SERVER_CLIENT_MAX]   = { 0 };
const char*   bleActiveReplyAckId                                 = nullptr;
bool          bleAckReplySent                                     = false;

static inline bool hasAuthenticatedWsClient() {
  for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
    if (wsClientSessionAuthed[i]) return true;
  }
  return false;
}

// --- Direct Start, Pemanasan Native, Mode Bengkel & OEM Auto-Relock ---
enum DirectStartPhase { DS_IDLE, DS_WAIT_PUMP, DS_CRANKING, DS_RETRY_WAIT };
DirectStartPhase dsPhase          = DS_IDLE;
unsigned long    dsTimerMs        = 0;
uint8_t          dsAutoRetryCount = 0;
float            dsRetryBaselineVolts = 0.0f;
float            dsRetryMinVolts      = 0.0f;

bool             bengkelModeActive    = false;
unsigned long    bengkelModeStartedMs = 0;
bool             warmupActive        = false;
unsigned long    warmupEndAtMs       = 0;
bool             autoRelockArmed     = false;
unsigned long    autoRelockStartedMs = 0;

static inline uint16_t getWarmupRemainingSec(unsigned long now) {
  if (!warmupActive) return 0;
  long diff = (long)(warmupEndAtMs - now);
  if (diff <= 0) return 0;
  unsigned long sec = ((unsigned long)diff + 999UL) / 1000UL;
  if (sec > 600UL) sec = 600UL;
  return (uint16_t)sec;
}

uint8_t       beepRemaining           = 0;
bool          beepIsHigh              = false;
unsigned long beepTimerMs             = 0;
unsigned long activeBeepOnMs          = BEEP_ON_MS;
unsigned long activeBeepGapMs         = BEEP_GAP_MS;
Ticker        beepCutoffTicker;
volatile bool beepHardwareCutoffFired = false;
bool          finderSequenceActive = false; // Aktif penuh selama seluruh siklus 3x3 Finder Motor
uint8_t       finderBurstsLeft    = 0;      // Sisa siklus 3-beep pendek Finder Motor
bool          finderWaitingGap    = false;  // Sedang jeda 3 detik antar siklus Finder Motor
unsigned long finderGapStartMs    = 0;      // Timestamp mulai jeda 3 detik Finder Motor

// --- Input Fisik D2 & A0 ---
bool          physicalKeyLastRaw       = false;
bool          physicalKeyStable        = false;
bool          physicalKeyOwnsKontak    = false;
unsigned long physicalKeyChangedMs     = 0;
unsigned long lastStarterA0PollMs      = 0;
bool          physicalStarterLastRaw   = false;
bool          physicalStarterStable    = false;
bool          physicalStarterOwnsCrank = false;
unsigned long physicalStarterChangedMs = 0;
int           starterA0Baseline        = 1000;
int           starterA0PressThreshold  = STARTER_A0_PRESS_MAX;
int           starterA0ReleaseThreshold = STARTER_A0_RELEASE_MIN;

// --- Smart Starter Fisik Multi-Klik (3x Cepat: ON/OFF, 1x: Starter) ---
uint8_t       starterClickCount        = 0;
unsigned long starterLastPressMs       = 0;
unsigned long starterLastReleaseMs     = 0;
unsigned long kontakTurnedOnAtMs       = 0;
bool          smartKeyStarterActive    = false;
// Kontak dinyalakan modul (aplikasi, remote, atau 3x klik), bukan kunci asli: tombol starter stang memakai aturan yang sama.
// Ketukan tidak memutar dinamo saat mesin hidup, tahan = starter, 3x klik = matikan & kunci.
static inline bool sesiStarterModul();

// --- Diagnostik Live Sensor Getar D0 (GPIO16) ---
bool          vibDiagCanMonitor        = false;
bool          vibDiagArmed             = false;
bool          vibDiagInGrace           = false;
bool          vibDiagInQuiet           = false;
bool          vibDiagInCool            = false;
bool          vibDiagAudioBusy         = false;
bool          vibDiagRawActive         = false;
uint8_t       vibDiagPulseCount        = 0;
unsigned long vibDiagHighDurMs         = 0;

// --- Remote RF 433MHz (Pin D1 / GPIO5) ---
unsigned long lastRfCode              = 0;
unsigned long lastSeenRfCode          = 0;
unsigned long lastRfMs                = 0;
bool          rfAuthorizedStart       = false;
bool          rfStartButuhHp          = false; // Dinyalakan remote yang hanya boleh karena HP pemilik dekat
unsigned long rfLockHoldStartMs       = 0;
unsigned long rfLockLastPacketMs      = 0;
bool          rfLockHoldSleepFired    = false;
bool          rfLockHoldStartedKontak = false;
unsigned long rfLockPanicArmedMs      = 0;
unsigned long rfUnlockHoldStartMs     = 0;
unsigned long rfUnlockLastPacketMs    = 0;
bool          rfUnlockHoldWakeFired   = false;
unsigned long rfStartStopHoldStartMs  = 0;
unsigned long rfStartStopLastPacketMs = 0;
bool          rfStartStopHoldFired    = false;
uint8_t       rfBtn4SeqCount          = 0;
// Nomor sama dengan perintah rflearn/N dan "rfLearn" di status; +4 = remote Cadangan
enum RfLearnTarget : uint8_t { RF_LEARN_NONE = 0, RF_LEARN_AMAN = 1, RF_LEARN_NORMAL = 2, RF_LEARN_BEEP = 3, RF_LEARN_STARTSTOP = 4 };
RfLearnTarget rfLearnTarget           = RF_LEARN_NONE;
uint8_t       rfSaveSeq               = 0;      // Naik setiap kode remote tersimpan, supaya aplikasi tahu perekaman berhasil
unsigned long rfLearnStartedMs        = 0;

// --- Auto-start RSSI ---
unsigned long lastAutoCheckMs     = 0;
enum AsalKunci : uint8_t { KUNCI_OTOMATIS, KUNCI_MANUAL };
AsalKunci     asalKunci              = KUNCI_MANUAL; // Siapa yang mengunci terakhir. Hanya kunci otomatis yang boleh berlanjut menyalakan mesin
bool          terbukaOlehJarak       = false; // Dibuka karena HP mendekat dan belum dipakai: bila terkunci lagi, asal kuncinya tetap
bool          tungguPergiLama        = false; // Tadi terbuka tetapi tidak dipakai: cegah buka-tutup berulang
bool          hpPergi                = false; // HP pemilik sudah pergi sejak motor terkunci
unsigned long hpPergiMs              = 0;
bool          autoStartTampered      = false; // Kunci kontak dicoba orang saat terkunci: mesin tidak menyala sendiri pada kedatangan berikutnya
bool          autoOffWarnActive      = false; // HP menjauh saat kontak ON: buzzer 5 dtk
bool          autoOffWarnPulse       = false;
unsigned long autoOffWarnStartedMs   = 0;
unsigned long autoOffWarnLastBlinkMs = 0;
// Relay bypass standar samping. Mati otomatis hanya aktif setelah uji pemasangan membuktikan standar samping mematikan mesin.
enum StandarUji : uint8_t { STANDAR_BELUM, STANDAR_LULUS, STANDAR_BERJALAN, STANDAR_TUNGGU_JAWABAN, STANDAR_GAGAL };
bool          bypassStandarOn        = false;
bool          standarTeruji          = false;
StandarUji    standarUji             = STANDAR_BELUM;
static inline void keylessLupakan() {
  terbukaOlehJarak = false;
  tungguPergiLama  = false;
  hpPergi          = false;
}
void          kunciOtomatis(bool withBeep);
void          updateKeyless(unsigned long now);
bool          keylessSedangMemutus();
bool          actionUjiStandar();
bool          actionJawabUjiStandar(bool mesinMati);
float         autoRssiFiltered    = 0.0f;
bool          autoRssiInit        = false;
uint32_t      autoEventSeq        = 0;
const char*   lastAutoEvent       = "none";

inline int roundRssiFloat(float v) {
  return (int)(v >= 0.0f ? (v + 0.5f) : (v - 0.5f));
}

// --- Serial Monitor Command Buffer ---
// Buffer Serial CLI dipindahkan ke serial_cli.h di dalam #if SARAMA_ENABLE_SERIAL_CLI (hemat 132B RAM produksi)

// --- Deklarasi Maju (Forward Declarations) Lintas Tab .h ---
const char* activeWifiSsid();
const char* activeWifiPass();
const char* activeSerialPrefix();
void        startWifiServices();
void        parkWifiRadioForBlePowerSave();
void        wakeWifiRadioOnDemand(unsigned long now);
void        startSetupApService();
void        enterWifiSetupApMode(bool clearCredentials, bool withBeep);
void        applyProvisionedWifiCredentials(const String& ssid, const String& pass);
void        formatStatusCode5Bit(char outBuf[6]);
String      buildStatusCode5Bit();
size_t      formatWsStatusJson(char* outBuf, size_t outSize, const char* ackId = nullptr);
String      buildHandshakeJson();
void        broadcastWsStatus();
void        sendWsStatusTo(uint8_t num, const String& ackId = "");
void        updateBeepTimer(unsigned long now);
void        queueSeinFlash(uint8_t count, unsigned long onMs = SEIN_FLASH_MS, unsigned long gapMs = SEIN_GAP_MS);
void        updateSeinTimer(unsigned long now);
void        setRfLearnMode(RfLearnTarget target, unsigned long now);
void        startUdpDiscoveryService();
void        stopUdpDiscoveryService();
void        handleUdpDiscovery();
void        actionKontakOnFromSmartStarter();
void        actionMatikanFromSmartStarter();
bool        actionSetStarterCalibration(uint16_t crankMs, uint16_t pumpDelayMs);
void        cancelAutoOffWarning();

// --- Penjaga Anti-Begal & Anti-Maling ---
bool          ownerPaired       = false; // HP pemilik pernah terverifikasi; unit pabrik tidak mengunci sendiri
bool          theftLockPending  = false; // HP pemilik hilang saat mesin hidup -> kunci begitu kontak OFF
unsigned long theftRemindMs     = 0;
unsigned long theftCutAtMs      = 0;     // Saat mesin diputus otomatis (0 = belum dijadwalkan)
bool          theftCutSiren     = false; // Sirine panjang setelah mesin diputus
uint8_t       cutoffBegalSec    = 0;     // Bawaan mati; 0/30/60/120/180 detik setelah sirine
uint8_t       pinFailTotal      = 0;     // Tersimpan permanen agar cabut aki tidak mereset masa kunci PIN
void          persistGuardState();
// Batas waktu mesin dimatikan otomatis setelah sirine anti-begal menyala. 0 = tunggu kendaraan berhenti/kontak OFF.
static inline bool validCutoffSec(long s) { return s == 0 || s == 30 || s == 60 || s == 120 || s == 180; }
float         bleRssiAvg        = -127.0f;
uint8_t       bleRssiSamples    = 0;
bool          rfPacketRolling  = false; // Paket RF yang sedang diproses berasal dari remote rolling code yang sah
