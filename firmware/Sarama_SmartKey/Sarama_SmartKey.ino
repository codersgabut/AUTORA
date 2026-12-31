/*
 * ============================================================================
 *  Sarama_SmartKey Firmware FINAL PRODUKSI (Wemos D1 Mini / ESP8266)
 *  Hardware : PCB Sarama Controller | Kendaraan : Yamaha NMAX 155
 *  Kontrol  : WebSocket (Port 81) + HTTP REST (Port 80) + Remote RF 433MHz
 *
 *  Struktur Tab Modular (Semua file berada di folder Sarama_SmartKey/):
 *  1. Sarama_SmartKey.ino -> Entry point utama (setup & loop)
 *  2. config.h            -> Konfigurasi produksi (WiFi, Serial, RF, Pin, Timing)
 *  3. state_globals.h     -> Objek layanan, struktur EEPROM (CRC16) & state runtime
 *  4. crypto_auth.h       -> BearSSL HMAC-SHA256, nonce, CRC16-CCITT & sanitasi token
 *  5. relay_storage.h     -> Driver relay, simpan setelan, buzzer & sleep hemat aki
 *     vault.h             -> Penyimpanan tahan putus daya (8 sektor flash bergilir)
 *     rolling_remote.h    -> Remote rolling code HCS301 (identik dengan ESP32-C3)
 *     access_pass.h       -> Sedang Dipinjamkan, PIN tamu, izin Tanpa HP (identik dengan ESP32-C3)
 *     remote_biasa.h      -> Remote biasa Utama & Cadangan (identik dengan ESP32-C3)
 *  6. motor_actions.h     -> Aksi motor (Kontak, Starter, Langsung Hidup, Mode Aman)
 *  7. ws_protocol.h       -> Status 5-bit, Challenge-Response HMAC WebSocket & Handshake
 *  8. web_portal_html.h   -> Template HTML PROGMEM portal Pairing Remote RF & Setup WiFi
 *  9. web_ota_routes.h    -> Endpoint HTTP REST, WiFi OTA (MD5) & Web Pairing Remote RF
 * 10. wifi_manager.h      -> WiFi Stealth STA, Setup AP timeout, mDNS, Failsafe & Auto-Start RSSI
 * 11. inputs_rf_serial.h  -> Receiver RF 433MHz, input fisik D2/A0 & timer pengaman
 * 12. serial_cli.h        -> Serial Monitor CLI produksi (pairing RF, kalibrasi, WiFi & SN)
 *
 *  LIBRARY WAJIB (Arduino IDE -> Manage Libraries):
 *  1. "WebSockets" oleh Markus Sattler (Links2004)
 *  2. "rc-switch"  oleh sui77
 *
 *  EXPORT OTA (Arduino IDE -> Tools):
 *  Board: LOLIN(WEMOS) D1 R2 & mini | Disarankan MMU: 16KB cache + 48KB IRAM (ruang IRAM lega) | CPU Frequency: 160 MHz.
 *  Sketch -> Export Compiled Binary -> file Sarama_SmartKey.ino.bin otomatis
 *  menggabungkan seluruh tab .h dan siap dikirim via OTA dari aplikasi Android.
 * ============================================================================
 */

#include <ESP8266WiFi.h>
#include <ESP8266WebServer.h>
#include <ESP8266mDNS.h>
#include <WiFiUdp.h>
#include <EEPROM.h>
#include <WebSocketsServer.h>
#include <RCSwitch.h>
#include <Updater.h>
#include <Ticker.h>

// Urutan include modul internal (jangan diubah)
#include "config.h"
#include "shared_utils.h"
#include "state_globals.h"
#include "crypto_auth.h"
#include "auth_lockout.h"
#include "vault.h"
#include "relay_storage.h"
#define ROLL_PIN   PIN_RF_RECEIVER
#define ROLL_RC    rfSwitch
#define ROLL_PREFS vaultPrefs
#define ROLL_READY true
#include "rolling_remote.h"
#define PASS_PREFS vaultPrefs
#define PASS_READY true
#define PASS_MASK(i) unitMaskByte((uint8_t)((i) + 4))
#include "access_pass.h"
#define RFB_PREFS vaultPrefs
#define RFB_READY true
#define RFB_UTAMA {&cfg.rfAman, &cfg.rfNormal, &cfg.rfBeep, &cfg.rfStartStop}
#include "remote_biasa.h"
#define PHN_PREFS vaultPrefs
#define PHN_READY true
#include "phone_keys.h"
#include "theft_guard.h"
#include "motor_actions.h"
#include "keyless_motor.h"
#include "motor_commands.h"
#include "ws_protocol.h"
#include "http_auth.h"
#include "web_portal_html.h"
#include "web_ota_routes.h"
#include "wifi_manager.h"
#include "inputs_rf_serial.h"
#include "serial_cli.h"
#include "trip_restore.h"

static const char* mapEsp8266ResetReasonCode(const String& reason) {
  if (reason.indexOf(F("Power On")) >= 0) return "power_on";
  if (reason.indexOf(F("Watchdog")) >= 0 || reason.indexOf(F("WDT")) >= 0) return "wdt";
  if (reason.indexOf(F("Exception")) >= 0) return "panic";
  if (reason.indexOf(F("Software")) >= 0) return "sw";
  if (reason.indexOf(F("External")) >= 0) return "ext";
  return "other";
}

struct RtcBootCounterData {
  uint32_t magic;
  uint32_t count;
  uint32_t checksum;
};

static uint32_t loadAndIncrementRtcBootCount() {
  const uint32_t kMagic = 0x53524D42UL;
  const uint32_t kXor   = 0xA5A55A5AUL;
  RtcBootCounterData data = { 0, 0, 0 };
  if (!ESP.rtcUserMemoryRead(0, (uint32_t*)&data, sizeof(data)) ||
      data.magic != kMagic ||
      data.checksum != (kMagic ^ data.count ^ kXor)) {
    data.magic = kMagic;
    data.count = 1;
  } else {
    data.count++;
    if (data.count == 0) data.count = 1;
  }
  data.checksum = kMagic ^ data.count ^ kXor;
  ESP.rtcUserMemoryWrite(0, (uint32_t*)&data, sizeof(data));
  return data.count;
}

void setup() {
  lastResetReasonCode = mapEsp8266ResetReasonCode(ESP.getResetReason());
  deviceBootCount = loadAndIncrementRtcBootCount();
  // Amankan seluruh pin output sebelum delay agar tidak ada relay berkedip saat boot
  digitalWrite(PIN_RELAY_BEEP, HIGH); // Active-LOW: HIGH = Diam
  pinMode(PIN_RELAY_BEEP, OUTPUT);
  digitalWrite(PIN_RELAY_AUX_UNUSED, LOW);
  pinMode(PIN_RELAY_AUX_UNUSED, OUTPUT);
  digitalWrite(PIN_RELAY_KONTAK, LOW);
  pinMode(PIN_RELAY_KONTAK, OUTPUT);
  digitalWrite(PIN_RELAY_STARTER, LOW);
  pinMode(PIN_RELAY_STARTER, OUTPUT);
  digitalWrite(PIN_RELAY_STANDAR, LOW);
  pinMode(PIN_RELAY_STANDAR, OUTPUT);
  tripRestoreRelaysEarly(); // Restart tak terduga saat jalan -> kontak kembali ON sebelum inisialisasi lain

  pinMode(PIN_KONTAK_FISIK, INPUT);
  pinMode(PIN_VIBRATION_SENSOR, INPUT_PULLDOWN_16); // GPIO16 wajib pull-down internal agar D0 stabil LOW saat diam/belum terpasang

  WiFi.persistent(false);
  WiFi.mode(WIFI_OFF);

  Serial.begin(115200);
  delay(40);

  loadConfig();
  accessPassLoad();
  rfBiasaLoad();
  phoneKeysLoad();
  rollLoad();
  allRelaysOffSafe((tripFlagsAtBoot & TRIP_KONTAK) != 0, (tripFlagsAtBoot & (TRIP_KEY | TRIP_BYPASS)) == TRIP_BYPASS);
  const bool tripRestored = tripApplyState();
  guardApplyAtBoot(tripRestored);

  Serial.println();
  Serial.print(F("=== Autora / Sarama_SmartKey | SN: "));
  if (cfg.modeAman) {
    char maskedSn[16];
    formatMaskedSerialHint(activeSerialPrefix(), maskedSn, sizeof(maskedSn));
    Serial.print(maskedSn);
  } else {
    Serial.print(activeSerialPrefix());
  }
  Serial.println(cfg.wifiProvisioned ? F(" | Mode Produksi Aktif ===") : F(" | Mode Setup AP Pertama ==="));

  // Baca kondisi awal kunci kontak fisik D2 (jika diaktifkan) & starter fisik (A0 <350) saat boot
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
    }
  }

  calibrateStarterA0Baseline();
  bool starterAtBoot = (analogRead(PIN_STARTER_FISIK) < starterA0PressThreshold);
  physicalStarterLastRaw = starterAtBoot;
  physicalStarterStable = starterAtBoot;
  physicalStarterChangedMs = millis();
  lastStarterA0PollMs = millis();

  setupWebRoutes();
  startWifiServices();
  if (tripRestored && ownerSeenThisTrip && WiFi.status() != WL_CONNECTED) {
    // Restart di jalan: HP pemilik tadi ada. Bila tidak kembali setelah waktu ekstra, anti-begal tetap bekerja.
    hotspotEverConnected = true;
    disconnectStartedMs  = millis() + TRIP_RECONNECT_GRACE_MS;
    keyAntiBegalStartedMs = disconnectStartedMs;
  }

  // Aktifkan interrupt receiver RF 433MHz & pastikan ulang mux D0 (GPIO16) SETELAH WiFi & server siap
  pinMode(PIN_VIBRATION_SENSOR, INPUT_PULLDOWN_16);
  pinMode(PIN_RF_RECEIVER, INPUT);
  rfSwitch.setReceiveTolerance(RF_TOLERANCE_NORMAL);
  rfAttachReceiver();

  // Tanda 1x beep pendek bahwa modul berhasil mendapat suplai daya & siap bekerja
  if (tripRestored) {
    forceBeepCount(3); // 3x beep: modul restart di perjalanan & kontak dipulihkan
  } else if (!keyOnAtBoot && !alarmTriggered) {
    forceBeepCount(1);
  }
}

void loop() {
  unsigned long now = millis();
  loopBeatMs = now;
  tripSaveLoop(now);
  vault.loop(now);

  if (otaRebootPending) {
    updateBeepTimer(now);
    bool minDelayPassed = (long)(now - otaRebootAtMs) >= 0;
    bool deadlinePassed = (otaRebootDeadlineMs != 0) && ((long)(now - otaRebootDeadlineMs) >= 0);
    bool beepDone = (beepRemaining == 0 && !beepIsHigh);
    if (minDelayPassed && beepDone) {
      if (otaBeepFinishedAtMs == 0) {
        otaBeepFinishedAtMs = now;
      }
    }
    bool quietBufferPassed = (otaBeepFinishedAtMs != 0) && (elapsedSince(now, otaBeepFinishedAtMs) >= 150UL);
    if ((minDelayPassed && beepDone && quietBufferPassed) || deadlinePassed) {
      allRelaysOffSafe();
      vault.commitNow();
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

  if (!sleepModeActive) {
    updateWifiStation(millis());
    server.handleClient();
    if (mdnsRunning) {
      MDNS.update();
    }
    if (udpDiscoveryRunning) {
      handleUdpDiscovery();
    }
    if (wsServerRunning) {
      webSocket.loop();
      updatePeriodicWsTelemetry(millis());
    }
    processSerialCommand();
    if (!inSetupApMode) {
      if (psRadioAsleep) {
        delay(2);
      }
    } else {
      delay(1);
    }
  } else {
    delay(2);
  }

  now = millis();
  updateRf433Receiver(now);
  updateKeyless(now);
  updateTimersAndSafety(now);
  updatePhysicalInputsAndTamper(now);
  if (!sleepModeActive) updateStatusGuard(now);
  updateEepromDebounce(now);
}
