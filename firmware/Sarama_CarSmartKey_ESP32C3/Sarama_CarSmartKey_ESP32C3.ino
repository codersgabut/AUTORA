/*
 * ============================================================================
 *  Sarama_CarSmartKey_ESP32C3 Firmware V4.3 (BIKORA CAR PRO V4.3 X3)
 *  MCU : ESP32-C3 SuperMini (BLE 5.0 + Wi-Fi + WebSocket + HTTP + RF 433MHz)
 *  PCB : hardware/PCB_MOBIL_ESP32C3_X3_V4.3 (8x Relay via 74HC595+ULN2803 + IMMO_CUT/IGN_SENSE + VBAT)
 *        K1 ON/IG1, K2 ACC, K3 START, K4 UNLOCK, K5 LOCK, K6 SIRINE, K7 SEIN, K8 IG2/AC
 *        IMMO_CUT (GPIO20), IGN_SENSE (GPIO21), VBAT (GPIO0), BTN (GPIO1), REM (GPIO3),
 *        PINTU (GPIO4), HBK (GPIO5), SW-420 (GPIO6), SW1 RESET (GPIO9), RF (GPIO10)
 *  BOARD: esp32:esp32:esp32c3:CDCOnBoot=cdc,PartitionScheme=min_spiffs
 * ============================================================================
 */

#include <WiFi.h>
#include <ESPmDNS.h>
#include <Ticker.h>
#include <esp_task_wdt.h>
#include <esp_ota_ops.h>
#include <esp_system.h>
#include <Preferences.h>

#include "config.h"
#include "crypto_auth.h"
#include "state_globals.h"
#include "car_storage.h"
#include "car_actions.h"
#include "ble_protocol.h"
#include "keyless_mobil.h"
#include "ws_protocol.h"
#include "inputs_rf_serial.h"
#include "http_auth.h"
#include "web_ota_routes.h"
#include "trip_restore.h"

static bool carMdnsStarted = false;

// Core Arduino ESP32 memanggil fungsi weak ini di initArduino() SEBELUM setup(). Tanpa override (default false),
// firmware OTA baru langsung disahkan sehingga rollback otomatis tidak pernah terjadi. true = tunda sampai loop() stabil 20 dtk.
extern "C" bool verifyRollbackLater() { return true; }

static const char* mapCarResetReasonCode(esp_reset_reason_t reason) {
  switch (reason) {
    case ESP_RST_POWERON:  return "power_on";
    case ESP_RST_BROWNOUT: return "brownout";
    case ESP_RST_INT_WDT:
    case ESP_RST_TASK_WDT:
    case ESP_RST_WDT:      return "wdt";
    case ESP_RST_SW:       return "sw";
    case ESP_RST_PANIC:    return "panic";
    case ESP_RST_EXT:      return "ext";
    default:               return "other";
  }
}

void startCarMdnsService() {
  if (inSetupApMode) return;
  if (carMdnsStarted) {
    MDNS.end();
    carMdnsStarted = false;
  }
  if (MDNS.begin(DEVICE_HOSTNAME)) {
    MDNS.addService("sarama", "tcp", HTTP_PORT);
    MDNS.addServiceTxt("sarama", "tcp", "device", DEVICE_NAME);
    MDNS.addServiceTxt("sarama", "tcp", "ws", String(WS_PORT).c_str());
    MDNS.addServiceTxt("sarama", "tcp", "vehicleType", VEHICLE_TYPE);
    carMdnsStarted = true;
  }
}

static unsigned long carWifiCpuBoostUntilMs = 0;
static unsigned long lastCarWifiAttemptMs   = 0;

void startCarStaWifiServices(bool restartServers = false) {
  inSetupApMode          = false;
  setupApClosedByTimeout = false;
  setupApIdleSinceMs     = 0;
  wifiCutoffByLowBatt    = false;
  wifiRadioParkedOff     = false;
  wifiParkPending        = false;
  wifiModemSleepActive   = false;
  wifiTerhubungPrev      = false;
  wifiSessionVerified    = false;
  wifiSessionBssidValid  = false;
  wifiConnectedSinceMs   = 0;
  battLowSinceMs         = 0;
  lastWifiActiveOrEngagedMs = millis();
  lastCarWifiAttemptMs   = lastWifiActiveOrEngagedMs;
  wifiWakeWindowUntilMs  = lastWifiActiveOrEngagedMs + WIFI_ON_DEMAND_WINDOW_MS;
  carWifiCpuBoostUntilMs = lastWifiActiveOrEngagedMs + 25000UL;

  WiFi.mode(WIFI_STA);
  WiFi.setTxPower(WIFI_POWER_11dBm); // Optimal & stabil untuk antena keramik SuperMini + BLE coexist
  WiFi.setSleep(false);
  WiFi.setAutoReconnect(true);
  WiFi.begin(cfg.ssid, cfg.pass);
  startCarMdnsService();
  if (restartServers) {
    server.begin();
    webSocket.begin();
    webSocket.onEvent(webSocketEvent);
    webSocket.enableHeartbeat(25000, 6000, 3);
    udp.begin(UDP_DISCOVERY_PORT);
  }
}

void parkCarWifiRadioForBlePowerSave() {
  if (inSetupApMode) return;
  if (carMdnsStarted) {
    MDNS.end();
    carMdnsStarted = false;
  }
  wifiTerhubungPrev     = false;
  wifiSessionVerified   = false;
  wifiSessionBssidValid = false;
  wifiModemSleepActive  = false;
  wifiConnectedSinceMs  = 0;
  wifiRadioParkedOff    = true;
  wifiWakeWindowUntilMs = 0;
  carWifiCpuBoostUntilMs = 0;
  for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
    wsClientAuthed[i]        = false;
    wsClientNonce[i][0]      = '\0';
    wsClientSessionKey[i][0] = '\0';
    wsClientCmdSeq[i]        = 0;
    wsClientConnectedMs[i]   = 0;
  }
  webSocket.close();
  udp.stop();
  WiFi.disconnect(false);
  WiFi.mode(WIFI_OFF);
  SARAMA_LOGLN(F("[POWER] Radio WiFi mobil diparkir (Hemat Aki) — BLE 5.0 & RF tetap aktif."));
}

void wakeCarWifiRadioOnDemand(unsigned long now) {
  if (!cfg.wifiProvisioned || strlen(cfg.ssid) == 0) {
    enterCarSetupApMode(true);
    return;
  }
  wifiRadioParkedOff        = false;
  wifiCutoffByLowBatt       = false;
  wifiParkPending           = false;
  lastWifiActiveOrEngagedMs = now;
  wifiWakeWindowUntilMs     = now + WIFI_ON_DEMAND_WINDOW_MS;
  if (WiFi.getMode() == WIFI_OFF) {
    startCarStaWifiServices(true);
    SARAMA_LOGLN(F("[POWER] Radio WiFi mobil dibangunkan on-demand (3 menit)."));
  }
}

void enterCarSetupApMode(bool fromRuntime) {
  if (fromRuntime) {
    if (inSetupApMode && !setupApClosedByTimeout) return;
    if (carMdnsStarted) {
      MDNS.end();
      carMdnsStarted = false;
    }
    wifiSessionVerified = false;
    wifiSessionBssidValid = false;
    for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
      wsClientAuthed[i]        = false;
      wsClientNonce[i][0]      = '\0';
      wsClientSessionKey[i][0] = '\0';
      wsClientCmdSeq[i]        = 0;
      wsClientConnectedMs[i]   = 0;
    }
    webSocket.close();
    udp.stop();
    WiFi.disconnect(true);
    delay(50);
  }

  inSetupApMode          = true;
  setupApClosedByTimeout = false;
  setupApIdleSinceMs     = 0;
  wifiCutoffByLowBatt    = false;
  wifiModemSleepActive   = false;
  wifiTerhubungPrev      = false;
  wifiSessionVerified    = false;
  wifiSessionBssidValid  = false;
  wifiConnectedSinceMs   = 0;
  battLowSinceMs         = 0;

  char apSsid[32];
  snprintf(apSsid, sizeof(apSsid), "%s%04X", SETUP_AP_PREFIX, (unsigned int)(getDeviceChipId32() & 0xFFFFU));
  const char* apPass = (COMMERCIAL_LOCKED_SETUP_AP && strlen(cfg.deviceSerial) >= 8)
                       ? cfg.deviceSerial : SETUP_AP_PASS;
  WiFi.mode(WIFI_AP);
  delay(50);
  WiFi.setSleep(false);
  WiFi.setTxPower(WIFI_POWER_15dBm); // Stabil & lebih dingin di dalam Box X3
  WiFi.softAP(apSsid, apPass, 6, false, 4);
  delay(100);
  IPAddress apIp(192, 168, 4, 1);
  IPAddress subnet(255, 255, 255, 0);
  WiFi.softAPConfig(apIp, apIp, subnet);
  if (fromRuntime) {
    server.begin();
  }
  SARAMA_LOG(F("[WiFi] Mode Setup AP aktif (terkunci per unit): "));
  SARAMA_LOGLN(apSsid);
  if (fromRuntime) {
    bip(3, 100, 100, true);
    kedipSein(3);
  }
}

void setup() {
  lastResetReasonCode = mapCarResetReasonCode(esp_reset_reason());
  // Amankan seluruh relay & output sebelum apapun (anti-glitch saat boot PCB V4.3 X3)
  digitalWrite(PIN_SR_LATCH, LOW); pinMode(PIN_SR_LATCH, OUTPUT);
  digitalWrite(PIN_SR_CLK, LOW);   pinMode(PIN_SR_CLK, OUTPUT);
  digitalWrite(PIN_SR_DATA, LOW);  pinMode(PIN_SR_DATA, OUTPUT);
  // Boot biasa: K1..K8 OFF. Restart tak terduga saat jalan: kontak & IMMO_CUT langsung kembali ON (starter tidak pernah).
  uint32_t tripFlags = tripReadAtBoot();
  if ((tripFlags & TRIP_ORIGKEY) != 0) {
    pinMode(PIN_IGN_SENSE, INPUT);
    delayMicroseconds(300);
    if (digitalRead(PIN_IGN_SENSE) != LOW) { // Kunci asli sudah OFF -> jangan pulihkan
      tripWrite(0);
      tripFlagsAtBoot = 0;
      tripFlags = 0;
    }
  }
  relayShiftState = tripRelayBits(tripFlags);
  flushRelayShiftRegister();

  digitalWrite(PIN_IMMO_CUT, (tripFlags & TRIP_KONTAK) ? HIGH : LOW); pinMode(PIN_IMMO_CUT, OUTPUT);
  pinMode(PIN_IGN_SENSE, INPUT);   // Optocoupler U8 Active-LOW (pull-up eksternal 10k di PCB V4.3)

  // Pull-up eksternal 10k sudah terpasang di PCB V4.3 (R17/R26/R29/R38) -> pakai INPUT
  // agar tidak memperberat arus saturasi optocoupler U7 (HBK) saat suhu panas.
  pinMode(PIN_REM, INPUT);         // Optocoupler U4 Active-LOW
  pinMode(PIN_SENSOR, INPUT);      // Optocoupler U5 Active-LOW
  pinMode(PIN_HBK, INPUT);         // Optocoupler U7 Active-LOW
  pinMode(PIN_VIB, INPUT_PULLDOWN);// SW-420 HIGH saat getar
  pinMode(PIN_RESET_BTN, INPUT_PULLUP);
  pinMode(PIN_RF_RX, INPUT);
  analogReadResolution(12);
  analogSetAttenuation(ADC_11db);

#if ARDUINO_USB_CDC_ON_BOOT
  // Pada PCB V4.3, GPIO20/21 adalah IMMO_CUT & IGN_SENSE — hanya buka Serial jika USB-CDC aktif
  // agar UART0 tidak membajak pin tersebut saat compile manual tanpa CDCOnBoot=cdc.
  Serial.begin(115200);
#endif
  delay(50);

  loadConfig();
  accessPassLoad();
  rfBiasaLoad();
  phoneKeysLoad();
  rollLoad();
  tripApplyState(tripFlags);
  guardApplyAtBoot((tripFlags & TRIP_KONTAK) != 0);
  cachedBatteryVolts = readBatteryVoltageV();
  cachedTempC = readInternalTempC();

  SARAMA_LOGLN();
  size_t snLen = strlen(cfg.deviceSerial);
  SARAMA_LOG(F("=== Bikora CarSmartKey ESP32-C3 V4.3 X3 | SN: "));
  if (!cfg.wifiProvisioned && !cfg.modeAman) {
    // Unit pabrik yang belum dipasang: tampilkan utuh lewat USB untuk stiker (Kode ini juga sandi Setup AP).
    // Setelah Hotspot tersimpan, Kode selalu disamarkan.
    SARAMA_LOG(cfg.deviceSerial);
  } else if (snLen >= 6) {
    SARAMA_LOG(cfg.deviceSerial[0]);
    SARAMA_LOG(cfg.deviceSerial[1]);
    SARAMA_LOG(cfg.deviceSerial[2]);
    SARAMA_LOG(F("****"));
    SARAMA_LOG(cfg.deviceSerial + snLen - 2);
  } else {
    SARAMA_LOG(F("****"));
  }
  SARAMA_LOG(F(" | Aki: "));
  SARAMA_LOG(cachedBatteryVolts, 2);
  SARAMA_LOGLN(F("V ==="));

  startBleService();
  delay(30);

  WiFi.persistent(false);
  WiFi.setHostname(DEVICE_HOSTNAME);

  if (!cfg.wifiProvisioned || strlen(cfg.ssid) == 0) {
    enterCarSetupApMode(false);
  } else {
    startCarStaWifiServices(false);
  }

  daftarkanRoutes();
  server.begin();
  webSocket.begin();
  webSocket.onEvent(webSocketEvent);
  webSocket.enableHeartbeat(25000, 6000, 3);
  udp.begin(UDP_DISCOVERY_PORT);

  rfAttachReceiver();
  attachInterrupt(digitalPinToInterrupt(PIN_VIB), vibEdgeIsr, CHANGE);

  if (tripFlags & TRIP_KONTAK) {
    bip(3, 90, 90, true); // Modul restart di perjalanan & kontak dipulihkan
  } else {
    bip(1, 120, 0);
    kedipSein(1);
  }

  esp_task_wdt_config_t twdtCfg = {};
  twdtCfg.timeout_ms = 8000;
  twdtCfg.idle_core_mask = 0;
  twdtCfg.trigger_panic = true;
  if (esp_task_wdt_reconfigure(&twdtCfg) != ESP_OK) {
    esp_task_wdt_init(&twdtCfg);
  }
  if (esp_task_wdt_status(NULL) != ESP_OK) {
    esp_task_wdt_add(NULL);
  }

  // Tandai partisi OTA pending verify -> baru konfirmasi sehat setelah loop() stabil 20 dtk (cegah boot-loop)
  const esp_partition_t* runningPart = esp_ota_get_running_partition();
  esp_ota_img_states_t otaState;
  if (runningPart != nullptr &&
      esp_ota_get_state_partition(runningPart, &otaState) == ESP_OK &&
      otaState == ESP_OTA_IMG_PENDING_VERIFY) {
    SARAMA_LOGLN(F("[OTA] Boot baru terdeteksi -> verifikasi stabilitas 20 dtk sebelum membatalkan rollback."));
  }
}

static unsigned long isiLemahSejakMs = 0;

static bool mesinDianggapJalan() {
  return kontakHidup && (mesinHidup || engineDetectedByVolt || (engineCrankedThisCycle && !handbrakeStable));
}

void loop() {
  esp_task_wdt_reset();
  unsigned long now = millis();
  carLoopBeatMs = now;
  tripSaveLoop(now);

  static bool otaRollbackChecked = false;
  if (!otaRollbackChecked && now >= 20000UL) {
    otaRollbackChecked = true;
    const esp_partition_t* runningPart = esp_ota_get_running_partition();
    esp_ota_img_states_t otaState;
    if (runningPart != nullptr &&
        esp_ota_get_state_partition(runningPart, &otaState) == ESP_OK &&
        otaState == ESP_OTA_IMG_PENDING_VERIFY) {
      esp_ota_mark_app_valid_cancel_rollback();
      SARAMA_LOGLN(F("[OTA] Loop stabil >= 20 dtk -> rollback dibatalkan."));
    }
  }

  if (otaRebootPending && (long)(now - otaRebootAtMs) >= 0) {
    disarmCarBuzCutoff();
    releaseCarStarterGuard();
    portENTER_CRITICAL(&srMux);
    relayShiftState = 0x00;
    portEXIT_CRITICAL(&srMux);
    flushRelayShiftRegister();
    digitalWrite(PIN_IMMO_CUT, LOW);
    delay(30);
    ESP.restart();
  }

  // Auto-matikan Setup AP jika idle > 10 menit (mengurangi exposure Wi-Fi terbuka)
  if (inSetupApMode && !setupApClosedByTimeout) {
    if (WiFi.softAPgetStationNum() > 0 || kontakHidup || mesinHidup || startState != START_IDLE) {
      setupApIdleSinceMs = now;
    } else {
      if (setupApIdleSinceMs == 0) setupApIdleSinceMs = now;
      if (elapsedSince(now, setupApIdleSinceMs) >= SETUP_AP_IDLE_TIMEOUT_MS) {
        inSetupApMode = false;
        setupApIdleSinceMs = 0;
        WiFi.softAPdisconnect(true);
        delay(40);
        if (cfg.wifiProvisioned && strlen(cfg.ssid) > 0) {
          startCarStaWifiServices(true);
          SARAMA_LOGLN(F("[WiFi] Setup AP idle 10 menit -> otomatis kembali ke WiFi STA tersimpan."));
        } else {
          setupApClosedByTimeout = true;
          WiFi.mode(WIFI_OFF);
          SARAMA_LOGLN(F("[WiFi] Setup AP otomatis dimatikan setelah 10 menit idle (BLE tetap aktif)."));
        }
      }
    }
  }

  // Optimasi OEM: turunkan CPU ke 80 MHz saat parkir diam (tetap mendukung penuh WiFi, BLE 5.0 & RF433) dan naik ke 160 MHz saat aktif
  {
    bool needFullCpu = kontakHidup || mesinHidup || (startState != START_IDLE) ||
                       alarmPintuAktif || alarmRemBunyi ||
                       inSetupApMode || otaUpdateAuth || otaUploadSeen ||
                       (rfLearnSlot != RF_LEARN_NONE) || (webSocket.connectedClients() > 0) ||
                       (carWifiCpuBoostUntilMs != 0 && (long)(carWifiCpuBoostUntilMs - now) > 0 && !wifiRadioParkedOff && !wifiCutoffByLowBatt && WiFi.status() != WL_CONNECTED);
    uint8_t targetMhz = needFullCpu ? 160 : 80;
    if (currentCpuMhz != targetMhz) {
      setCpuFrequencyMhz(targetMhz);
      currentCpuMhz = targetMhz;
    }
  }

  if (wifiParkPending && (long)(now - wifiParkPendingAtMs) >= 0) {
    wifiParkPending = false;
    parkCarWifiRadioForBlePowerSave();
  }

  bool wifiTerhubung = (!wifiCutoffByLowBatt && !wifiRadioParkedOff && WiFi.status() == WL_CONNECTED);
  static uint8_t carAnnounceBurstLeft = 0;
  static unsigned long carAnnounceLastMs = 0;
  const bool carEngagedForWifi = kontakHidup || mesinHidup || (startState != START_IDLE) ||
                                 wifiTerhubung || inSetupApMode || otaUpdateAuth || otaUploadSeen;
  if (lastWifiActiveOrEngagedMs == 0 || carEngagedForWifi) {
    lastWifiActiveOrEngagedMs = now;
  }
  bool inWifiWakeWindow = false;
  if (wifiWakeWindowUntilMs != 0) {
    if ((long)(wifiWakeWindowUntilMs - now) > 0) {
      inWifiWakeWindow = true;
    } else {
      wifiWakeWindowUntilMs = 0;
    }
  }
  if (!inSetupApMode && !setupApClosedByTimeout && !wifiCutoffByLowBatt && !wifiRadioParkedOff &&
      !kontakHidup && !mesinHidup && startState == START_IDLE && !inWifiWakeWindow &&
      cfg.wifiProvisioned && strlen(cfg.ssid) > 0 &&
      elapsedSince(now, lastWifiActiveOrEngagedMs) >= WIFI_AUTO_OFF_IDLE_MS) {
    parkCarWifiRadioForBlePowerSave();
    wifiTerhubung = false;
  }
  if (!inSetupApMode) {
    if (wifiTerhubung) {
      const uint8_t* curBssid = WiFi.BSSID();
      if (curBssid != nullptr) {
        if (wifiSessionBssidValid && memcmp(wifiSessionBssid, curBssid, 6) != 0) {
          wifiSessionVerified = false;
          for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
            wsClientAuthed[i] = false;
            wsClientNonce[i][0] = '\0';
            wsClientSessionKey[i][0] = '\0';
            wsClientCmdSeq[i] = 0;
          }
          SARAMA_LOGLN(F("[WiFi] BSSID hotspot berubah -> sesi verifikasi Wi-Fi direset."));
        }
        memcpy(wifiSessionBssid, curBssid, 6);
        wifiSessionBssidValid = true;
      }
    }
    if (!wifiTerhubung && wifiTerhubungPrev) {
      wifiConnectedSinceMs = 0;
      wifiSessionVerified = false;
      wifiSessionBssidValid = false;
      carAnnounceBurstLeft = 0;
      for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
        wsClientAuthed[i] = false;
        wsClientConnectedMs[i] = 0;
        wsClientNonce[i][0] = '\0';
        wsClientSessionKey[i][0] = '\0';
        wsClientCmdSeq[i] = 0;
      }
      SARAMA_LOGLN(F("[WiFi] Koneksi Wi-Fi terputus (BLE & RF tetap aktif)."));
    } else if (wifiTerhubung && !wifiTerhubungPrev) {
      wifiConnectedSinceMs = now;
      carWifiCpuBoostUntilMs = 0;
      startCarMdnsService();
      kirimUdpAnnounce();
      carAnnounceBurstLeft = 10;
      carAnnounceLastMs = now;
      SARAMA_LOGLN(F("[WiFi] Koneksi Wi-Fi tersambung kembali."));
    } else if (!wifiTerhubung || hasAuthenticatedWsClient()) {
      carAnnounceBurstLeft = 0;
    } else if (carAnnounceBurstLeft > 0) {
      unsigned long intervalMs = (carAnnounceBurstLeft == 10) ? 500UL : 1500UL;
      if (elapsedSince(now, carAnnounceLastMs) >= intervalMs) {
        kirimUdpAnnounce();
        carAnnounceLastMs = now;
        carAnnounceBurstLeft--;
      }
    }
    wifiTerhubungPrev = wifiTerhubung;
  } else {
    carAnnounceBurstLeft = 0;
  }

  if (!inSetupApMode && !setupApClosedByTimeout && !wifiCutoffByLowBatt && !wifiRadioParkedOff &&
      !wifiTerhubung && cfg.wifiProvisioned && strlen(cfg.ssid) > 0) {
    const wl_status_t st = WiFi.status();
    const unsigned long elapsed = elapsedSince(now, lastCarWifiAttemptMs);
    const unsigned long wifiIdleMs = elapsedSince(now, lastWifiActiveOrEngagedMs);
    const unsigned long retryMs = (wifiIdleMs >= 300000UL) ? 15000UL : 6000UL;
    const bool hardFail = (st == WL_NO_SSID_AVAIL || st == WL_CONNECT_FAILED || st == WL_CONNECTION_LOST) && (elapsed >= retryMs);
    const bool stalled = (st == WL_DISCONNECTED) && (elapsed >= (retryMs + 3000UL));
    if (hardFail || stalled) {
      lastCarWifiAttemptMs = now;
      WiFi.disconnect(false);
      delay(30);
      WiFi.begin(cfg.ssid, cfg.pass);
    }
  }

  // Manajemen daya WiFi STA adaptif (jaga WiFi.setSleep(false) saat handshake & 30 dtk pertama setelah tersambung agar UDP discovery/mDNS lancar)
  if (!inSetupApMode && !wifiCutoffByLowBatt && !wifiRadioParkedOff) {
    bool graceElapsed = wifiTerhubung && (wifiConnectedSinceMs != 0) && (elapsedSince(now, wifiConnectedSinceMs) >= WIFI_MODEM_SLEEP_GRACE_MS);
    bool shouldModemSleep = graceElapsed &&
      !kontakHidup &&
      !mesinHidup &&
      startState == START_IDLE &&
      !alarmPintuAktif &&
      !alarmRemBunyi &&
      !bengkelModeActive &&
      !otaUpdateAuth &&
      !otaUploadSeen &&
      (webSocket.connectedClients() == 0);
    if (shouldModemSleep && !wifiModemSleepActive) {
      WiFi.setSleep(true);
      wifiModemSleepActive = true;
    } else if (!shouldModemSleep && wifiModemSleepActive) {
      WiFi.setSleep(false);
      wifiModemSleepActive = false;
    }
  }

  // Bangunkan kembali WiFi STA otomatis jika kontak ON atau tegangan aki pulih >= 12.0V
  if ((wifiCutoffByLowBatt || wifiRadioParkedOff) && !inSetupApMode && !setupApClosedByTimeout &&
      cfg.wifiProvisioned && strlen(cfg.ssid) > 0 &&
      (kontakHidup || (wifiCutoffByLowBatt && cachedBatteryVolts >= BATTERY_RECOVERY_V))) {
    startCarStaWifiServices(true);
    SARAMA_LOGLN(F("[POWER] Aki pulih / kontak ON -> WiFi STA, WS & UDP diaktifkan kembali."));
  }

  static unsigned long lastBattMs = 0;
  static unsigned long lastTelemetryPushMs = 0;
  static float lastPushedBattV = 0.0f;
  static int lastPushedRssi = -127;
  static uint8_t engineStallLowVoltTicks = 0;
  if (elapsedSince(now, lastBattMs) >= BATTERY_POLL_INTERVAL_MS) {
    lastBattMs = now;
    cachedBatteryVolts = readBatteryVoltageV();
    cachedTempC = readInternalTempC();
    bool pushedThisTick = false;

    // Peringatan suhu modul tinggi (warning saja — tidak memutus mesin atau menghalangi starter)
    if (cachedTempC >= MODULE_TEMP_WARN_C && !moduleTempHighActive) {
      moduleTempHighActive = true;
      SARAMA_LOG(F("[TEMP] Peringatan suhu modul tinggi: "));
      SARAMA_LOG(cachedTempC, 1);
      SARAMA_LOGLN(F(" C"));
      broadcastStatusAll();
      pushedThisTick = true;
    } else if (cachedTempC > 0.0f && cachedTempC <= (MODULE_TEMP_WARN_C - 5.0f) && moduleTempHighActive) {
      moduleTempHighActive = false;
      broadcastStatusAll();
      pushedThisTick = true;
    }

    if (!kontakHidup) {
      engineDetectedByVolt = false;
      // Baseline deteksi pengisian = voltase aki tanpa beban. Aki yang tidak dicas tidak akan melampauinya setelah kontak ON,
      // jadi starter gagal tidak salah terbaca sebagai mesin hidup.
      if (!acHidup && cachedBatteryVolts > 9.0f) preCrankRestVolts = cachedBatteryVolts;
      engineStallLowVoltTicks = 0;
      batteryOverchargeActive = false;
      isiLemahAktif = false;
      isiLemahSejakMs = 0;
      if (cachedBatteryVolts > 5.0f && cachedBatteryVolts < BATTERY_LOW_WARN_V) {
        if (!batteryLowActive) {
          batteryLowActive = true;
          broadcastStatusAll();
          pushedThisTick = true;
        }
      } else if (cachedBatteryVolts >= (BATTERY_LOW_WARN_V + 0.30f) && batteryLowActive) {
        batteryLowActive = false;
        broadcastStatusAll();
        pushedThisTick = true;
      }

      // Proteksi aki kritis (< 11.40V terus-menerus selama 30 detik saat parkir):
      // Matikan WiFi STA sementara (BLE 5.0 + RF 433MHz + tombol fisik tetap aktif penuh)
      if (!inSetupApMode && !setupApClosedByTimeout && !wifiCutoffByLowBatt &&
          cfg.wifiProvisioned && strlen(cfg.ssid) > 0 &&
          cachedBatteryVolts > 5.0f && cachedBatteryVolts < BATTERY_CUTOFF_V) {
        if (battLowSinceMs == 0) {
          battLowSinceMs = now;
        } else if (elapsedSince(now, battLowSinceMs) >= BATTERY_CUTOFF_HOLD_MS) {
          wifiCutoffByLowBatt = true;
          wifiModemSleepActive = false;
          for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
            wsClientAuthed[i] = false;
            wsClientNonce[i][0] = '\0';
            wsClientSessionKey[i][0] = '\0';
            wsClientCmdSeq[i] = 0;
            wsClientConnectedMs[i] = 0;
          }
          webSocket.close();
          udp.stop();
          WiFi.disconnect(false);
          WiFi.mode(WIFI_OFF);
          setCarLastAlarmReason("low_batt_cutoff");
          SARAMA_LOGLN(F("[POWER] Aki kritis <11.4V (30 dtk) -> WiFi STA dimatikan sementara (BLE & RF tetap aktif)."));
        }
      } else {
        battLowSinceMs = 0;
      }

      // OEM Auto-Cutoff ACC anti-aki tekor: jika mode ACC-only dibiarkan >= 20 menit atau aki lemah (< 11.6V)
      if (acHidup && !mesinHidup && startState == START_IDLE) {
        if (acOnlyStartedMs == 0) {
          acOnlyStartedMs = now;
        } else if (batteryLowActive || elapsedSince(now, acOnlyStartedMs) >= 1200000UL) {
          acOnlyStartedMs = 0;
          SARAMA_LOGLN(F("[POWER] Auto-Cutoff ACC: batas 20 menit / aki lemah -> mematikan ACC agar aki tidak tekor."));
          aksiAcOff();
          pushedThisTick = true;
        }
      } else {
        acOnlyStartedMs = 0;
      }
    } else {
      acOnlyStartedMs = 0;
      battLowSinceMs = 0;
      // Auto-OFF Kontak IG1/ON idle 3 menit jika mesin belum/tidak hidup (dikecualikan saat Mode Bengkel untuk scan OBD2; ACC-only tetap 20 menit).
      // Keselamatan: bila starter pernah berputar, voltase saja TIDAK membuktikan mesin mati (alternator lemah/smart charging),
      // jadi kontak hanya boleh diputus bila rem tangan/Netral aktif terus-menerus selama 3 menit (mobil pasti berhenti).
      // Voltase yang tetap di atas voltase istirahat padahal kontak ON berarti aki sedang diisi, jadi mesin kemungkinan hidup.
      const bool mungkinMengisi = engineCrankedThisCycle && preCrankRestVolts > 9.0f && cachedBatteryVolts >= preCrankRestVolts;
      if (!mesinHidup && !engineDetectedByVolt && !mungkinMengisi && !bengkelModeActive && !originalKeyActive && startState == START_IDLE &&
          (!engineCrankedThisCycle || handbrakeStable)) {
        if (kontakOnSinceMs == 0) {
          kontakOnSinceMs = now;
        } else if (elapsedSince(now, kontakOnSinceMs) >= KONTAK_IDLE_AUTO_OFF_MS) {
          kontakOnSinceMs = 0;
          SARAMA_LOGLN(F("[POWER] Auto-OFF Kontak IG1/ON idle 3 menit -> mematikan kontak agar aki tidak tekor."));
          aksiMatikanMesin(false);
          pushedThisTick = true;
        }
      } else {
        kontakOnSinceMs = 0;
      }
      if (startState == START_IDLE) {
        const bool chargingAfterCrank = engineCrankedThisCycle && preCrankRestVolts > 9.0f &&
                                        cachedBatteryVolts >= BATTERY_SMART_RISE_MIN_V &&
                                        cachedBatteryVolts >= (preCrankRestVolts + BATTERY_SMART_DELTA_V);
        if (cachedBatteryVolts >= BATTERY_ENGINE_RUNNING_V || chargingAfterCrank) {
          engineStallLowVoltTicks = 0;
          if (!engineDetectedByVolt || !mesinHidup) {
            tandaiMesinHidup();
            broadcastStatusAll();
            pushedThisTick = true;
          }
        } else if (engineDetectedByVolt && handbrakeStable && cachedBatteryVolts > 5.0f && cachedBatteryVolts < BATTERY_ENGINE_STALL_V) {
          // Voltase rendah saat rem tangan turun bisa berarti alternator lemah di jalan -> status mesin hidup dipertahankan
          if (++engineStallLowVoltTicks >= 3) {
            engineStallLowVoltTicks = 0;
            engineDetectedByVolt = false;
            mesinHidup = false;
            SARAMA_LOGLN(F("[ENGINE] Tegangan turun <12.4V selama 6 dtk -> mesin terdeteksi mati/stall, izinkan starter ulang."));
            broadcastStatusAll();
            pushedThisTick = true;
          }
        } else {
          engineStallLowVoltTicks = 0;
        }
      } else {
        engineStallLowVoltTicks = 0;
      }
      // Pengisian lemah: rem tangan turun sesudah starter juga dihitung mesin hidup (alternator mati sejak awal tidak terdeteksi volt)
      if (startState == START_IDLE && mesinDianggapJalan() && cachedBatteryVolts > 5.0f && cachedBatteryVolts < BATTERY_ISI_LEMAH_V) {
        if (isiLemahSejakMs == 0) {
          isiLemahSejakMs = (now == 0) ? 1 : now;
        } else if (!isiLemahAktif && elapsedSince(now, isiLemahSejakMs) >= ISI_LEMAH_HOLD_MS) {
          isiLemahAktif = true;
          bip(2, 300, 200);
          broadcastStatusAll();
          pushedThisTick = true;
        }
      } else {
        isiLemahSejakMs = 0;
        if (isiLemahAktif && cachedBatteryVolts >= BATTERY_ISI_PULIH_V) {
          isiLemahAktif = false;
          broadcastStatusAll();
          pushedThisTick = true;
        }
      }

      if (cachedBatteryVolts >= BATTERY_OVERCHARGE_V && !batteryOverchargeActive) {
        batteryOverchargeActive = true;
        broadcastStatusAll();
        pushedThisTick = true;
      } else if (cachedBatteryVolts <= (BATTERY_OVERCHARGE_V - 0.40f) && batteryOverchargeActive) {
        batteryOverchargeActive = false;
        broadcastStatusAll();
        pushedThisTick = true;
      }
    }

    // Push telemetri real-time berkala (aki, suhu, RSSI) ke klien WS / BLE aktif agar angka kokpit Mobil selalu hidup
    bool hasLiveClient = (webSocket.connectedClients() > 0) || (bleClientConnected && bleClientAuthed);
    if (!pushedThisTick && hasLiveClient) {
      int curRssi = wifiTerhubung ? WiFi.RSSI() : (int)bleLastRssi;
      bool timerDue = elapsedSince(now, lastTelemetryPushMs) >= TELEMETRY_PUSH_INTERVAL_MS;
      bool voltChanged = fabsf(cachedBatteryVolts - lastPushedBattV) >= 0.15f;
      bool rssiChanged = abs(curRssi - lastPushedRssi) >= 3;
      if (timerDue || voltChanged || rssiChanged) {
        lastTelemetryPushMs = now;
        lastPushedBattV = cachedBatteryVolts;
        lastPushedRssi = curRssi;
        sumberStatusBerkala();
        broadcastStatusAll();
      }
    } else if (pushedThisTick) {
      lastTelemetryPushMs = now;
      lastPushedBattV = cachedBatteryVolts;
      lastPushedRssi = wifiTerhubung ? WiFi.RSSI() : (int)bleLastRssi;
    }
  }

  if (!wifiCutoffByLowBatt && !wifiRadioParkedOff && !setupApClosedByTimeout) {
    webSocket.loop();
    enforceWsUnauthTimeout(now);
    server.handleClient();
    prosesUdpDiscovery();
  }
  updateBleService(now);

  updateBuzzer();
  updateSein();
  updatePulsaPintu();
  updateStartMesin();

  updateKeylessMobil(millis());
  if (phoneKeysLoop(now)) broadcastStatusAll();
  prosesRemoteRF(now);
  prosesInputFisikMobil(now);

  static unsigned long lastGuardMs = 0;
  if (elapsedSince(now, lastGuardMs) >= 150UL) {
    lastGuardMs = now;
    if (stateMark() != lastSentStateMark) {
      sumberStatusBerkala();
      broadcastStatusAll();
    }
  }

  // Auto-nonaktif Mode Bengkel/Valet jika lupa dimatikan setelah 4 jam idle (kontak & mesin OFF)
  if (bengkelModeActive) {
    if (kontakHidup || mesinHidup || acHidup || startState != START_IDLE) {
      bengkelModeStartedMs = now;
    } else if (bengkelModeStartedMs != 0 && elapsedSince(now, bengkelModeStartedMs) >= BENGKEL_AUTO_OFF_MS) {
      SARAMA_LOGLN(F("[BENGKEL] Batas 4 jam idle tercapai -> Mode Bengkel otomatis dinonaktifkan."));
      aksiModeBengkel(false);
    }
  }

  if (eepromDirty && elapsedSince(now, eepromDirtySinceMs) >= EEPROM_DEBOUNCE_MS) {
    flushConfigNow();
  }

  if (!kontakHidup && !mesinHidup && startState == START_IDLE && !alarmPintuAktif && !alarmRemBunyi &&
      !bleClientConnected && (wifiRadioParkedOff || wifiCutoffByLowBatt)) {
    delay(10);
  }
}
