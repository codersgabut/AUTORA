/*
 * ============================================================================
 *  Sarama_SmartKey_ESP32C3 Firmware V4.0 (ESP32-C3 SuperMini — BLE 5.0 + Wi-Fi)
 *  Hardware : PCB Bikora V4.0-ESP32C3-X1 (Box Hitam X1, 0805)
 *  Kontrol  : BLE 5.0 GATT (HMAC-SHA256) + WebSocket (81) + HTTP (80) + RF 433MHz
 *
 *  LIBRARY WAJIB (Arduino IDE / arduino-cli):
 *  1. "NimBLE-Arduino" oleh h2zero (v2.x)
 *  2. "WebSockets"     oleh Markus Sattler (Links2004)
 *  3. "rc-switch"      oleh sui77
 *
 *  BOARD: esp32:esp32:esp32c3 (ESP32C3 Dev Module, USB CDC On Boot: Enabled)
 * ============================================================================
 */

#include <WiFi.h>
#include <WebServer.h>
#include <ESPmDNS.h>
#include <WiFiUdp.h>
#include <EEPROM.h>
#include <WebSocketsServer.h>
#include <RCSwitch.h>
#include <Update.h>
#include <Ticker.h>
#include <esp_task_wdt.h>
#include <esp_ota_ops.h>
#include <esp_system.h>
#include <Preferences.h>

// Urutan include modul internal (jangan diubah)
#include "config.h"
#include "shared_utils.h"
#include "state_globals.h"
#include "crypto_auth.h"
#include "auth_lockout.h"
#include "relay_storage.h"
#define ROLL_PIN   PIN_RF_RECEIVER
#define ROLL_RC    rfSwitch
#define ROLL_PREFS autoraPrefs
#define ROLL_READY nvsStorageReady
#include "rolling_remote.h"
#define PASS_PREFS autoraPrefs
#define PASS_READY nvsStorageReady
#define PASS_MASK(i) motorEmergPinMaskByte((uint8_t)((i) + 4))
#include "access_pass.h"
#define RFB_PREFS autoraPrefs
#define RFB_READY nvsStorageReady
#define RFB_UTAMA {&cfg.rfAman, &cfg.rfNormal, &cfg.rfBeep, &cfg.rfStartStop}
#include "remote_biasa.h"
#define PHN_PREFS autoraPrefs
#define PHN_READY nvsStorageReady
#include "phone_keys.h"
#include "theft_guard.h"
#include "motor_actions.h"
#include "keyless_motor.h"
#include "motor_commands.h"
#include "ws_protocol.h"
#include "ble_protocol.h"
#include "http_auth.h"
#include "web_portal_html.h"
#include "web_ota_routes.h"
#include "wifi_manager.h"
#include "inputs_rf_serial.h"
#include "serial_cli.h"
#include "trip_restore.h"

static const char* mapEspResetReasonCode(esp_reset_reason_t reason) {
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

// Core Arduino ESP32 memanggil fungsi weak ini di initArduino() SEBELUM setup(). Tanpa override (default false),
// firmware OTA baru langsung disahkan sehingga rollback otomatis tidak pernah terjadi. true = tunda sampai loop() stabil 20 dtk.
extern "C" bool verifyRollbackLater() { return true; }

void setup() {
  lastResetReasonCode = mapEspResetReasonCode(esp_reset_reason());
  // Amankan seluruh pin output sebelum delay (semua 5 relay ESP32-C3 Active-HIGH & bebas strapping pin)
  digitalWrite(PIN_RELAY_BEEP, PIN_BEEP_ACTIVE_LOW ? HIGH : LOW);
  pinMode(PIN_RELAY_BEEP, OUTPUT);
  digitalWrite(PIN_RELAY_SEIN, LOW);
  pinMode(PIN_RELAY_SEIN, OUTPUT);
  digitalWrite(PIN_RELAY_KONTAK, LOW);
  pinMode(PIN_RELAY_KONTAK, OUTPUT);
  digitalWrite(PIN_RELAY_STARTER, LOW);
  pinMode(PIN_RELAY_STARTER, OUTPUT);
  digitalWrite(PIN_RELAY_STANDAR, LOW);
  pinMode(PIN_RELAY_STANDAR, OUTPUT);
  tripRestoreRelaysEarly(); // Restart tak terduga saat jalan -> kontak kembali ON sebelum inisialisasi lain

  pinMode(PIN_KONTAK_FISIK, INPUT);
  pinMode(PIN_VIBRATION_SENSOR, INPUT_PULLDOWN);
  analogReadResolution(12);
  analogSetAttenuation(ADC_11db);

  WiFi.persistent(false);
  WiFi.mode(WIFI_OFF);

#if ARDUINO_USB_CDC_ON_BOOT
  Serial.begin(115200);
#endif
  delay(40);

  loadConfig();
  accessPassLoad();
  rfBiasaLoad();
  phoneKeysLoad();
  rollLoad();
  allRelaysOffSafe((tripFlagsAtBoot & TRIP_KONTAK) != 0, (tripFlagsAtBoot & (TRIP_KEY | TRIP_BYPASS)) == TRIP_BYPASS);
  const bool tripRestored = tripApplyState();
  guardApplyAtBoot(tripRestored);

  SARAMA_LOGLN();
  SARAMA_LOG(F("=== Autora V4.0 ESP32-C3 (BLE 5.0 + WiFi) | SN: "));
  if (cfg.modeAman) {
    char maskedSn[16];
    formatMaskedSerialHint(activeSerialPrefix(), maskedSn, sizeof(maskedSn));
    SARAMA_LOG(maskedSn);
  } else {
    SARAMA_LOG(activeSerialPrefix());
  }
  SARAMA_LOGLN(cfg.wifiProvisioned ? F(" | Mode Produksi Aktif ===") : F(" | Mode Setup AP / BLE ==="));

  delay(5);
  bool keyOnAtBoot = tripRestored ? tripKeyOnAtBoot : readPhysicalKontakOn();
  physicalKeyLastRaw = keyOnAtBoot;
  physicalKeyStable = keyOnAtBoot;
  physicalKeyChangedMs = millis();
  if (keyOnAtBoot && !tripRestored) {
    if (!cfg.modeAman) {
      physicalKeyOwnsKontak = true;
      actionKontakOnPhysicalFactory();
    } else {
      alarmTriggered = true;
      alarmTriggeredMs = millis();
      alarmLastBlinkMs = millis();
      alarmHornPulse = true;
      setRelay(PIN_RELAY_BEEP, true);
      setRelay(PIN_RELAY_SEIN, true);
    }
  }

  calibrateStarterA0Baseline();
  cachedBatteryVolts = readBatteryVoltageV();
  cachedTempC = readInternalTempC();
  bool starterAtBoot = (analogRead(PIN_STARTER_FISIK) < starterA0PressThreshold);
  physicalStarterLastRaw = starterAtBoot;
  physicalStarterStable = starterAtBoot;
  physicalStarterChangedMs = millis();
  lastStarterA0PollMs = millis();

  setupWebRoutes();
  startBleService();
  delay(30);
  startWifiServices();

  pinMode(PIN_VIBRATION_SENSOR, INPUT_PULLDOWN);
  pinMode(PIN_RF_RECEIVER, INPUT);
  rfSwitch.setReceiveTolerance(RF_TOLERANCE_NORMAL);
  rfAttachReceiver();

  // Tanda 1x beep pendek bahwa modul berhasil mendapat suplai daya & siap bekerja
  if (tripRestored) {
    forceBeepCount(3); // 3x beep: modul restart di perjalanan & kontak dipulihkan
  } else if (!keyOnAtBoot && !alarmTriggered) {
    forceBeepCount(1);
  }

  // Aktifkan Hardware Task Watchdog (8 detik) agar modul otomatis pulih dari gangguan EMI/hang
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
  static bool otaPendingVerify = false;
  (void)otaPendingVerify;
  if (runningPart != nullptr &&
      esp_ota_get_state_partition(runningPart, &otaState) == ESP_OK &&
      otaState == ESP_OTA_IMG_PENDING_VERIFY) {
    SARAMA_LOGLN(F("[OTA] Boot baru terdeteksi -> verifikasi stabilitas 20 dtk sebelum membatalkan rollback."));
  }
}

void loop() {
  esp_task_wdt_reset();
  unsigned long now = millis();
  loopBeatMs = now;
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

  if (otaRebootPending) {
    updateBeepTimer(now);
    updateSeinTimer(now);
    if ((long)(now - otaRebootAtMs) >= 0) {
      allRelaysOffSafe();
      delay(40);
      ESP.restart();
    } else {
      delay(2);
    }
    return;
  }

  if (sleepPending && (long)(now - sleepPendingAtMs) >= 0) {
    sleepPending = false;
    enterPowerSaveSleep();
    return;
  }

  if (wifiParkPending && (long)(now - wifiParkPendingAtMs) >= 0) {
    wifiParkPending = false;
    parkWifiRadioForBlePowerSave();
    return;
  }

  if (wifiResetPending && (long)(now - wifiActionPendingAtMs) >= 0) {
    wifiResetPending = false;
    enterWifiSetupApMode(true, true);
    return;
  }

  if (wifiSwitchPending && (long)(now - wifiActionPendingAtMs) >= 0) {
    wifiSwitchPending = false;
    String targetSsid = pendingWifiSsid;
    String targetPass = pendingWifiPass;
    pendingWifiSsid = "";
    pendingWifiPass = "";
    applyProvisionedWifiCredentials(targetSsid, targetPass);
    return;
  }

  updateRf433Receiver(now);
  updateBleService(now);

  // Optimasi OEM: turunkan CPU ke 80 MHz saat parkir diam (tetap mendukung penuh WiFi, BLE 5.0 & RF433) dan naik ke 160 MHz saat aktif
  {
    bool needFullCpu = kontakOn || starterOn || starterPreDelayActive || (dsPhase != DS_IDLE) ||
                       alarmTriggered || inSetupApMode || otaUpdateAuthorized || otaUploadSeen ||
                       (rfLearnTarget != RF_LEARN_NONE) || (wsServerRunning && webSocket.connectedClients() > 0) ||
                       (wifiCpuBoostUntilMs != 0 && (long)(wifiCpuBoostUntilMs - now) > 0 && WiFi.status() != WL_CONNECTED && !wifiRadioParkedOff);
    uint8_t targetMhz = needFullCpu ? 160 : 80;
    if (currentCpuMhz != targetMhz) {
      setCpuFrequencyMhz(targetMhz);
      currentCpuMhz = targetMhz;
    }
  }

  // Perbarui pembacaan voltase aki setiap 2 detik + deteksi mesin hidup, kiprok overcharge (>14.8V) & aki lemah (<11.6V)
  static unsigned long lastBattReadMs = 0;
  if (elapsedSince(now, lastBattReadMs) >= 2000UL) {
    lastBattReadMs = now;
    cachedBatteryVolts = readBatteryVoltageV();
    cachedTempC = readInternalTempC();

    // Peringatan suhu modul tinggi (warning saja — tidak memutus mesin atau menghalangi starter)
    if (cachedTempC >= MODULE_TEMP_WARN_C && !moduleTempHighActive) {
      moduleTempHighActive = true;
      SARAMA_LOG(F("[TEMP] Peringatan suhu modul tinggi: "));
      SARAMA_LOG(cachedTempC, 1);
      SARAMA_LOGLN(F(" C"));
      broadcastWsStatus();
    } else if (cachedTempC > 0.0f && cachedTempC <= (MODULE_TEMP_WARN_C - 5.0f) && moduleTempHighActive) {
      moduleTempHighActive = false;
      broadcastWsStatus();
    }

    if (!kontakOn) {
      motorHadRunInCycle = false;
      engineRunningDetectedByVolt = false;
      engineStallLowVoltTicks = 0;
      kontakPreCrankBaseV = (cachedBatteryVolts > 5.0f) ? cachedBatteryVolts : 0.0f;
      batteryOverchargeSinceMs = 0;
      if (batteryOverchargeActive) {
        batteryOverchargeActive = false;
        broadcastWsStatus();
      }
      chargingWeakSinceMs = 0;
      if (chargingWeakActive) {
        chargingWeakActive = false;
        broadcastWsStatus();
      }
    } else {
      if (engineStartedInCycle || crankAttemptedInCycle || engineRunningDetectedByVolt) {
        motorHadRunInCycle = true;
      }
      if (kontakPreCrankBaseV <= 5.0f && !starterOn && dsPhase == DS_IDLE && cachedBatteryVolts > 5.0f) {
        kontakPreCrankBaseV = cachedBatteryVolts;
      }
      const bool deltaRunning =
        (kontakPreCrankBaseV > 9.0f) &&
        (cachedBatteryVolts >= BATTERY_ENGINE_DELTA_MIN_V) &&
        ((cachedBatteryVolts - kontakPreCrankBaseV) >= BATTERY_ENGINE_DELTA_V);
      if (!starterOn && dsPhase == DS_IDLE && (cachedBatteryVolts >= BATTERY_ENGINE_RUNNING_V || deltaRunning)) {
        engineStallLowVoltTicks = 0;
        if (cachedBatteryVolts > enginePeakRunningV) {
          enginePeakRunningV = cachedBatteryVolts;
        }
        if (!engineRunningDetectedByVolt) {
          engineRunningDetectedByVolt = true;
          engineStartedInCycle = true;
          broadcastWsStatus();
        }
      } else if (!starterOn && dsPhase == DS_IDLE && engineRunningDetectedByVolt && cachedBatteryVolts > 5.0f &&
                 (cachedBatteryVolts <= BATTERY_ENGINE_STALL_V ||
                  (enginePeakRunningV >= BATTERY_ENGINE_RUNNING_V &&
                   cachedBatteryVolts <= (enginePeakRunningV - 0.70f) &&
                   cachedBatteryVolts < 13.20f))) {
        if (++engineStallLowVoltTicks >= 3) {
          engineStallLowVoltTicks = 0;
          engineRunningDetectedByVolt = false;
          engineStartedInCycle = false;
          crankAttemptedInCycle = false;
          enginePeakRunningV = 0.0f;
          broadcastWsStatus();
        }
      } else {
        engineStallLowVoltTicks = 0;
      }
      if (cachedBatteryVolts >= BATTERY_OVERCHARGE_V) {
        if (batteryOverchargeSinceMs == 0) {
          batteryOverchargeSinceMs = now;
        } else if (!batteryOverchargeActive && elapsedSince(now, batteryOverchargeSinceMs) >= BATTERY_OVERCHARGE_HOLD_MS) {
          batteryOverchargeActive = true;
          SARAMA_LOG(F("[AKI] PERINGATAN KIPROK OVERCHARGE ("));
          SARAMA_LOG(cachedBatteryVolts, 2);
          SARAMA_LOGLN(F("V) -> tegangan pengisian terlalu tinggi!"));
          broadcastWsStatus();
        }
      } else if (cachedBatteryVolts <= (BATTERY_OVERCHARGE_V - 0.40f)) {
        batteryOverchargeSinceMs = 0;
        if (batteryOverchargeActive) {
          batteryOverchargeActive = false;
          broadcastWsStatus();
        }
      }
      if (!starterOn && dsPhase == DS_IDLE && motorHadRunInCycle &&
          cachedBatteryVolts > 5.0f && cachedBatteryVolts < BATTERY_ISI_LEMAH_V) {
        if (chargingWeakSinceMs == 0) {
          chargingWeakSinceMs = (now == 0) ? 1UL : now;
        } else if (!chargingWeakActive && elapsedSince(now, chargingWeakSinceMs) >= ISI_LEMAH_HOLD_MS) {
          chargingWeakActive = true;
          SARAMA_LOGLN(F("[AKI] Peringatan pengisian aki lemah saat mesin hidup (cek kiprok/spul)!"));
          forceBeepCount(2);
          broadcastWsStatus();
        }
      } else {
        chargingWeakSinceMs = 0;
        if (chargingWeakActive && cachedBatteryVolts >= BATTERY_ISI_PULIH_V) {
          chargingWeakActive = false;
          broadcastWsStatus();
        }
      }
    }

    if (!kontakOn && !starterOn && dsPhase == DS_IDLE && cachedBatteryVolts > 5.0f) {
      if (cachedBatteryVolts < BATTERY_LOW_WARN_V) {
        if (batteryLowSinceMs == 0) {
          batteryLowSinceMs = now;
        } else if ((!batteryLowActive || WiFi.getMode() != WIFI_OFF) && elapsedSince(now, batteryLowSinceMs) >= BATTERY_LOW_HOLD_MS) {
          bool newlyLow = !batteryLowActive;
          batteryLowActive = true;
          if (newlyLow) {
            SARAMA_LOG(F("[AKI] Tegangan aki rendah ("));
            SARAMA_LOG(cachedBatteryVolts, 2);
            SARAMA_LOGLN(F("V) -> aktifkan peringatan & hemat daya Wi-Fi (BLE tetap aktif)."));
            broadcastWsStatus();
          }
          bool inWifiWakeWindow = (wifiWakeWindowUntilMs != 0 && (long)(wifiWakeWindowUntilMs - now) > 0);
          if (!inWifiWakeWindow && WiFi.status() != WL_CONNECTED && !inSetupApMode && WiFi.getMode() != WIFI_OFF) {
            wifiParkedByLowBatt = true;
            setMotorLastAlarmReason("low_batt_cutoff");
            parkWifiRadioForBlePowerSave();
          }
        }
      } else if (cachedBatteryVolts >= (BATTERY_LOW_WARN_V + 0.30f)) {
        batteryLowSinceMs = 0;
        if (batteryLowActive) {
          batteryLowActive = false;
          if (wifiParkedByLowBatt && !sleepModeActive && !setupApIdleClosed && cfg.wifiProvisioned && WiFi.getMode() == WIFI_OFF) {
            wifiParkedByLowBatt = false;
            startWifiServices();
          }
          broadcastWsStatus();
        }
      }
    } else {
      batteryLowSinceMs = 0;
      if (kontakOn && wifiParkedByLowBatt && !sleepModeActive && !setupApIdleClosed && cfg.wifiProvisioned && WiFi.getMode() == WIFI_OFF) {
        wifiParkedByLowBatt = false;
        startWifiServices();
      }
    }
  }

  if (!sleepModeActive) {
    updateWifiStation(millis());
    if (WiFi.getMode() != WIFI_OFF) {
      server.handleClient();
      if (udpDiscoveryRunning) {
        handleUdpDiscovery();
      }
      if (wsServerRunning) {
        webSocket.loop();
        updatePeriodicWsTelemetry(millis());
      }
    }
    processSerialCommand();
  } else {
    delay((!kontakOn && !alarmTriggered && !bleClientConnected && !emergPinEntryActive) ? 12 : 2);
  }

  now = millis();
  updateKeyless(now);
  updateTimersAndSafety(now);
  updatePhysicalInputsAndTamper(now);
  updateStatusGuard(now);
  updateEepromDebounce(now);
}
