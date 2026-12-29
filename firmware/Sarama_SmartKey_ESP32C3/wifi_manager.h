#pragma once

// ============================================================================
// WIFI CLIENT (STEALTH STA), mDNS, AUTO-LOCK 10 DTK & AUTO-START RSSI
// ============================================================================

String buildDeviceHostname() {
  return String(DEVICE_HOSTNAME);
}

void startSetupApService() {
  unsigned long now = millis();
  delay(10);
  stopWebSocketService();
  if (mdnsRunning) {
    MDNS.end();
    mdnsRunning = false;
  }
  stopUdpDiscoveryService();
  setupApSsid = buildSetupApSsid();
  inSetupApMode = true;
  setupApIdleClosed = false;
  wifiModemSleepActive = false;
  wifiRadioParkedOff = false;
  wifiParkedByLowBatt = false;
  wifiWasConnected = false;
  hotspotEverConnected = false;
  wifiConnectBeepDone = false;
  wifiDisconnectBeepDone = false;
  disconnectStartedMs = 0;
  failSafeTriggered = false;
  rfAuthorizedStart = false;
  autoStartReady = false;
  hotspotCountdownWarnActive = false;
  hotspotWarnPulse = false;
  lastConnectedActivityMs = now;

  char apPass[64];
  bool usesSerialPass = buildSetupApPassword(apPass, sizeof(apPass));

  WiFi.persistent(false);
  WiFi.softAPdisconnect(true);
  WiFi.disconnect(true);
  delay(50);
  WiFi.mode(WIFI_AP);
  delay(50);
  WiFi.setSleep(false);
  WiFi.setTxPower(WIFI_POWER_15dBm);
  WiFi.softAP(setupApSsid.c_str(), apPass, 6, false, 4);
  delay(100);
  IPAddress apIp(192, 168, 4, 1);
  IPAddress subnet(255, 255, 255, 0);
  WiFi.softAPConfig(apIp, apIp, subnet);

  SARAMA_LOG(F("[SETUP AP] Aktif -> SSID: "));
  SARAMA_LOG(setupApSsid);
  SARAMA_LOG(F(" | Sandi: "));
  if (usesSerialPass) {
    char maskedPass[16];
    formatMaskedSerialHint(activeSerialPrefix(), maskedPass, sizeof(maskedPass));
    SARAMA_LOG(maskedPass);
    SARAMA_LOG(F(" (Serial Unit — lihat stiker)"));
  } else {
    SARAMA_LOG(apPass);
    SARAMA_LOG(F(" (Default)"));
  }
  SARAMA_LOGLN(F(" | IP: 192.168.4.1"));
}

void enterWifiSetupApMode(bool clearCredentials, bool withBeep) {
  if (cfg.modeAman || kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    return;
  }
  sleepModeActive = false;
  stopFinderSequenceCompletely();
  if (clearCredentials) {
    cfg.wifiProvisioned = false;
    cfg.wifiSsid[0] = '\0';
    cfg.wifiPass[0] = '\0';
    saveConfig();
    flushConfigNow();
  }
  startSetupApService();
  if (withBeep) {
    forceBeepCount(4);
  }
}

void applyProvisionedWifiCredentials(const String& ssid, const String& pass) {
  copySafeCString(cfg.wifiSsid, sizeof(cfg.wifiSsid), ssid.c_str());
  copySafeCString(cfg.wifiPass, sizeof(cfg.wifiPass), pass.c_str());
  cfg.wifiProvisioned = true;
  saveConfig();
  flushConfigNow();

  inSetupApMode = false;
  setupApIdleClosed = false;
  WiFi.softAPdisconnect(true);
  delay(50);
  startWifiServices();
  SARAMA_LOG(F("[PROVISION] Hotspot tersimpan -> SSID: "));
  SARAMA_LOGLN(activeWifiSsid());
}

void parkWifiRadioForBlePowerSave() {
  if (inSetupApMode) return;
  stopWebSocketService();
  if (mdnsRunning) {
    MDNS.end();
    mdnsRunning = false;
  }
  stopUdpDiscoveryService();
  wifiWasConnected     = false;
  wifiModemSleepActive = false;
  wifiRadioParkedOff   = true;
  wifiWakeWindowUntilMs = 0;
  WiFi.disconnect(true);
  WiFi.mode(WIFI_OFF);
  delay(1);
  SARAMA_LOGLN(F("[WiFi POWER] Radio WiFi dimatikan (Hemat Aki) — BLE 5.0 tetap aktif."));
}

void wakeWifiRadioOnDemand(unsigned long now) {
  sleepModeActive = false;
  wifiParkedByLowBatt = false;
  if (!cfg.wifiProvisioned || strlen(activeWifiSsid()) == 0) {
    enterWifiSetupApMode(false, false);
    return;
  }
  wifiRadioParkedOff = false;
  wifiWakeWindowUntilMs = now + WIFI_ON_DEMAND_WINDOW_MS;
  if (WiFi.getMode() == WIFI_OFF || WiFi.status() != WL_CONNECTED) {
    startWifiServices();
    wifiWakeWindowUntilMs = millis() + WIFI_ON_DEMAND_WINDOW_MS;
    SARAMA_LOGLN(F("[WiFi POWER] Radio WiFi dibangunkan on-demand (Hotspot/OTA 3 menit)."));
  }
}

void startWifiServices() {
  wifiParkedByLowBatt = false;
  if (!cfg.wifiProvisioned || strlen(activeWifiSsid()) == 0) {
    startSetupApService();
    return;
  }
  inSetupApMode = false;
  setupApIdleClosed = false;
  wifiModemSleepActive = false;
  wifiRadioParkedOff = false;
  unsigned long now = millis();
  wifiWakeWindowUntilMs = now + WIFI_ON_DEMAND_WINDOW_MS;
  delay(10);
  WiFi.persistent(false);
  WiFi.softAPdisconnect(true);
  WiFi.mode(WIFI_STA);
  WiFi.disconnect(false);
  delay(50);
  WiFi.setTxPower(WIFI_POWER_17dBm);
  WiFi.setSleep(false);
  WiFi.setHostname(buildDeviceHostname().c_str());
  WiFi.setAutoReconnect(true);
  WiFi.begin(activeWifiSsid(), activeWifiPass());

  lastWifiAttemptMs         = now;
  lastConnectedActivityMs   = now;
  lastWifiActiveOrEngagedMs = now;
  wifiWasConnected          = false;
  disconnectStartedMs     = 0;
  failSafeTriggered       = false;

  startWebSocketService();
}

void startMdnsService() {
  if (inSetupApMode) return;
  if (mdnsRunning) {
    MDNS.end();
    mdnsRunning = false;
  }
  static String mdnsHost = buildDeviceHostname();
  if (MDNS.begin(mdnsHost.c_str())) {
    MDNS.addService("sarama", "tcp", HTTP_PORT);
    MDNS.addServiceTxt("sarama", "tcp", "device", DEVICE_NAME);
    MDNS.addServiceTxt("sarama", "tcp", "ws", String(WS_PORT).c_str());
    mdnsRunning = true;
  }
}

void stopUdpDiscoveryService() {
  if (udpDiscoveryRunning) {
    discoveryUdp.stop();
    udpDiscoveryRunning = false;
  }
}

void startUdpDiscoveryService() {
  if (inSetupApMode) return;
  stopUdpDiscoveryService();
  if (discoveryUdp.begin(UDP_DISCOVERY_PORT)) {
    udpDiscoveryRunning = true;
    SARAMA_LOG(F("[UDP] Auto-discovery aktif di port "));
    SARAMA_LOGLN(UDP_DISCOVERY_PORT);
  }
}

void handleUdpDiscovery() {
  if (!udpDiscoveryRunning || inSetupApMode || WiFi.status() != WL_CONNECTED) return;
  for (uint8_t processed = 0; processed < 3; processed++) {
    int packetSize = discoveryUdp.parsePacket();
    if (packetSize <= 0) break;

    char buf[64];
    int readLen = discoveryUdp.read(buf, sizeof(buf) - 1);
    if (readLen <= 0) continue;
    buf[readLen] = '\0';

    while (readLen > 0 && (buf[readLen - 1] == '\r' || buf[readLen - 1] == '\n' ||
                           buf[readLen - 1] == ' '  || buf[readLen - 1] == '\t')) {
      buf[--readLen] = '\0';
    }

    bool matched = (strcmp(buf, UDP_DISCOVERY_MAGIC) == 0) ||
                   (strcmp(buf, "SARAMA_DISCOVER") == 0);
    if (!matched) continue;

    IPAddress remoteIp = discoveryUdp.remoteIP();
    uint16_t remotePort = discoveryUdp.remotePort();
    if (remotePort == 0) continue;

    // Kirim metadata discovery aman saja (Serial Number penuh tidak pernah dikirim lewat UDP)
    char reply[160];
    int replyLen = snprintf(
      reply,
      sizeof(reply),
      "{\"ok\":true,\"device\":\"%s\",\"host\":\"%s\",\"port\":%u,\"wsPort\":%u,\"setupMode\":false}",
      DEVICE_NAME,
      DEVICE_HOSTNAME,
      (unsigned int)HTTP_PORT,
      (unsigned int)WS_PORT
    );
    if (replyLen > 0 && replyLen < (int)sizeof(reply)) {
      discoveryUdp.beginPacket(remoteIp, remotePort);
      discoveryUdp.write((const uint8_t*)reply, (size_t)replyLen);
      discoveryUdp.endPacket();
    }
  }
}

void updateWifiStation(unsigned long now) {
  if (inSetupApMode) {
    bool engineBusy = kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE;
    if (WiFi.softAPgetStationNum() > 0 || engineBusy) {
      lastConnectedActivityMs = now;
      return;
    }
    if (elapsedSince(now, lastConnectedActivityMs) >= SETUP_AP_IDLE_TIMEOUT_MS) {
      SARAMA_LOGLN(F("[SETUP AP] Idle 10 menit tanpa perangkat — menutup Setup AP demi keamanan."));
      inSetupApMode = false;
      WiFi.softAPdisconnect(true);
      delay(40);
      if (cfg.wifiProvisioned && strlen(activeWifiSsid()) > 0) {
        startWifiServices();
      } else if (cfg.rfNormal != 0 || rfCadangan[1] != 0) {
        enterPowerSaveSleep();
      } else {
        // Modul belum diprovisioning & belum ada remote RF: matikan radio WiFi (BLE tetap aktif hemat daya)
        setupApIdleClosed = true;
        wifiModemSleepActive = false;
        WiFi.mode(WIFI_OFF);
        delay(1);
      }
    }
    return;
  }

  const bool bleAuthedActive = bleClientConnected && bleClientAuthed;
  const bool engineBusy = kontakOn || starterOn || starterPreDelayActive || (dsPhase != DS_IDLE);
  const bool wifiConnectedNow = (WiFi.getMode() != WIFI_OFF) && (WiFi.status() == WL_CONNECTED);
  if (engineBusy || bleAuthedActive || wifiConnectedNow) {
    lastConnectedActivityMs = now;
  }
  if (engineBusy || wifiConnectedNow) {
    lastWifiActiveOrEngagedMs = now;
  }

  // 12 jam idle tanpa aktivitas (Kontak OFF, BLE & WiFi tidak terhubung, & bukan Mode Bengkel)
  // Dicek sebelum guard wifiRadioParkedOff/batteryLowActive agar tetap terpicu walau radio WiFi sudah diparkir di menit ke-3.
  if (!engineBusy &&
      !bleAuthedActive &&
      !alarmTriggered &&
      !bengkelModeActive &&
      !wifiConnectedNow &&
      (elapsedSince(now, lastConnectedActivityMs) >= IDLE_SLEEP_TIMEOUT_MS)) {
    const bool siapAutoStart = autoStartLockedAway; // Tidur sendiri bukan kunci manual
    const bool siapManual2A  = manualLockAwayArmed; // Kunci manual 2A tetap siap buka otomatis setelah tidur 12 jam
    enterPowerSaveSleep();
    if (sleepModeActive) {
      autoStartLockedAway = siapAutoStart;
      manualLockAwayArmed = siapManual2A;
    }
    return;
  }

  // Jangan pernah membangunkan radio WiFi dengan SSID kosong bila Setup AP sudah ditutup atau modul belum diprovisioning
  if (setupApIdleClosed || !cfg.wifiProvisioned || strlen(activeWifiSsid()) == 0) {
    return;
  }

  // Proteksi aki lemah atau mode hemat daya BLE-utama: jangan bangunkan radio WiFi yang sedang dimatikan (BLE 5.0 tetap aktif)
  if (wifiRadioParkedOff || (batteryLowActive && !kontakOn && WiFi.getMode() == WIFI_OFF)) {
    return;
  }

  bool connected = (WiFi.status() == WL_CONNECTED);

  if (connected) {
    lastConnectedActivityMs    = now;
    disconnectStartedMs        = 0;
    failSafeTriggered          = false;
    wifiDisconnectBeepDone     = false;
    if (hotspotCountdownWarnActive) {
      hotspotCountdownWarnActive = false;
      hotspotWarnPulse           = false;
      if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive()) {
        setRelay(PIN_RELAY_BEEP, false);
      }
    }

    if (!wifiWasConnected) {
      wifiWasConnected     = true;
      hotspotEverConnected = true;
      wifiConnectedSinceMs = now;
      if (wifiModemSleepActive) {
        WiFi.setSleep(false);
        wifiModemSleepActive = false;
      }
      SARAMA_LOG(F("[WiFi] Terhubung! IP: "));
      SARAMA_LOGLN(WiFi.localIP());
      startMdnsService();
      startUdpDiscoveryService();
      autoRssiInit = false;
      autoDeadbandTicks = 0;
      if (cfg.autoStartOn && !kontakOn && (!cfg.modeAman || autoStartLockedAway)) {
        autoStartReady = true;
        nearCount = 0;
        awayCount = 0;
      }
      if (!wifiConnectBeepDone) {
        wifiConnectBeepDone = true;
        forceBeepCount(2); // 2x beep pendek (abaikan silent mode) konfirmasi Hotspot HP terhubung
      }
      broadcastWsStatus();
    } else {
      // Jaga WiFi.setSleep(false) selama 30 detik pertama setelah tersambung agar UDP discovery (4210) & mDNS tidak di-drop DTIM Hotspot Android
      bool graceElapsed = (wifiConnectedSinceMs != 0) && (elapsedSince(now, wifiConnectedSinceMs) >= WIFI_MODEM_SLEEP_GRACE_MS);
      bool shouldModemSleep = graceElapsed &&
        !kontakOn &&
        !starterOn &&
        !starterPreDelayActive &&
        dsPhase == DS_IDLE &&
        !alarmTriggered &&
        !bengkelModeActive &&
        !otaUpdateAuthorized &&
        !otaUploadSeen &&
        (!wsServerRunning || webSocket.connectedClients() == 0);
      if (shouldModemSleep && !wifiModemSleepActive) {
        WiFi.setSleep(true);
        wifiModemSleepActive = true;
      } else if (!shouldModemSleep && wifiModemSleepActive) {
        WiFi.setSleep(false);
        wifiModemSleepActive = false;
      }
    }
    return;
  }

  if (wifiWasConnected) {
    wifiWasConnected     = false;
    wifiConnectedSinceMs = 0;
    disconnectStartedMs  = now;
    wifiConnectBeepDone = false;
    autoStartReady      = false;
    autoRssiInit        = false;
    nearCount           = 0;
    awayCount           = 0;
    autoDeadbandTicks   = 0;
    if (mdnsRunning) {
      MDNS.end();
      mdnsRunning = false;
    }
    stopUdpDiscoveryService();
    for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
      wsClientSessionAuthed[i] = false;
      wsClientNonce[i][0] = '\0';
      wsClientConnectedMs[i] = 0;
    }
    // 1x beep panjang (450 ms) langsung saat hotspot/WiFi terputus (kontras dari Unlock 2x pendek)
    if (hotspotEverConnected && !wifiDisconnectBeepDone) {
      wifiDisconnectBeepDone = true;
      forceLongBeepCount(1);
    }
  }

  unsigned long lostMs = (disconnectStartedMs > 0) ? elapsedSince(now, disconnectStartedMs) : 0UL;

  // Peringatan buzzer cepat pada 4 detik terakhir (detik 6..10) jika kontak masih ON dari kontrol WiFi App
  // (Tidak mematikan motor bila dihidupkan lewat Kunci Kontak Fisik D2, Remote RF, BLE terautentikasi, atau Mode Bengkel)
  bool wifiOwnedIgnition = kontakOn && !rfTripExempt() && !physicalKeyOwnsKontak && !bleAuthedActive && !bengkelModeActive &&
                           (antiBegalJalan() || !motorMungkinDikendarai());
  if (hotspotEverConnected &&
      !failSafeTriggered &&
      disconnectStartedMs > 0 &&
      wifiOwnedIgnition &&
      lostMs >= HOTSPOT_LOSS_WARN_START_MS &&
      lostMs < HOTSPOT_LOSS_TIMEOUT_MS) {
    if (!hotspotCountdownWarnActive) {
      hotspotCountdownWarnActive = true;
      hotspotWarnLastBlinkMs = now;
      hotspotWarnPulse = true;
      if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() && !keyAntiBegalWarnActive) {
        setRelay(PIN_RELAY_BEEP, true);
      }
    } else if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() && !keyAntiBegalWarnActive &&
               (elapsedSince(now, hotspotWarnLastBlinkMs) >= HOTSPOT_LOSS_WARN_BLINK_MS)) {
      hotspotWarnLastBlinkMs = now;
      hotspotWarnPulse = !hotspotWarnPulse;
      setRelay(PIN_RELAY_BEEP, hotspotWarnPulse);
    }
  } else if (hotspotCountdownWarnActive) {
    hotspotCountdownWarnActive = false;
    hotspotWarnPulse = false;
    if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() && !keyAntiBegalWarnActive) {
      setRelay(PIN_RELAY_BEEP, false);
    }
  }

  // Failsafe 10 detik putus hotspot -> matikan motor & aktifkan Mode Aman
  if (hotspotEverConnected &&
      !failSafeTriggered &&
      disconnectStartedMs > 0 &&
      lostMs >= HOTSPOT_LOSS_TIMEOUT_MS) {
    if (rfTripExempt() || physicalKeyOwnsKontak || bleAuthedActive || bengkelModeActive ||
        (motorMungkinDikendarai() && !antiBegalJalan())) {
      failSafeTriggered = true;
    } else if (motorMungkinDikendarai()) {
      failSafeTriggered = true;
      hotspotCountdownWarnActive = false;
      hotspotWarnPulse = false;
      onOwnerLost(now); // Sirine menyala, lalu mesin diputus setelah cutoffBegalSec
    } else {
      bool wasEngineOrKontakActive = kontakOn || dsPhase != DS_IDLE || starterOn || starterPreDelayActive;
      bool shouldAutoRearmOnReturn = cfg.autoStartOn && (!cfg.modeAman || autoStartRelocked || autoStartLockedAway) && !unlockedByManualProx;
      bool shouldArmManualProx = cfg.autoStartOn && ((cfg.modeAman && !autoStartLockedAway && !autoStartRelocked) || (!cfg.modeAman && unlockedByManualProx));
      failSafeTriggered = true;
      hotspotCountdownWarnActive = false;
      hotspotWarnPulse = false;
      if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() && !keyAntiBegalWarnActive && !autoOffWarnActive) {
        setRelay(PIN_RELAY_BEEP, false);
      }
      applyModeAman(wasEngineOrKontakActive || !cfg.autoStartOn || unlockedByManualProx);
      if (shouldAutoRearmOnReturn) markAutoStartAway(now);
      else if (shouldArmManualProx) manualLockAwayArmed = true;
    }
  }

  unsigned long wifiIdleDisconnectedMs = elapsedSince(now, lastWifiActiveOrEngagedMs);
  bool inWakeWindow = false;
  if (wifiWakeWindowUntilMs != 0) {
    if ((long)(wifiWakeWindowUntilMs - now) > 0) {
      inWakeWindow = true;
    } else {
      wifiWakeWindowUntilMs = 0;
    }
  }
  if (!inWakeWindow && !kontakOn && wifiIdleDisconnectedMs >= WIFI_AUTO_OFF_IDLE_MS) {
    // Hemat aki: setelah 10 mnt tanpa Hotspot HP (meski BLE aktif di garasi) -> matikan radio WiFi (bangunkan via 'wifi/on' BLE atau kontak/RF)
    parkWifiRadioForBlePowerSave();
    return;
  }

  unsigned long reconnectIntervalMs = WIFI_RECONNECT_MS;
  if (!kontakOn) {
    if (wifiIdleDisconnectedMs >= WIFI_BACKOFF_SLOW_AFTER_MS) {
      reconnectIntervalMs = WIFI_RECONNECT_SLOW_MS;
    } else if (wifiIdleDisconnectedMs >= WIFI_BACKOFF_MED_AFTER_MS) {
      reconnectIntervalMs = WIFI_RECONNECT_MED_MS;
    }
  }
  if (wifiModemSleepActive) {
    WiFi.setSleep(false);
    wifiModemSleepActive = false;
  }

  const wl_status_t st = WiFi.status();
  const unsigned long attemptElapsed = elapsedSince(now, lastWifiAttemptMs);
  const bool needsHardRestart = (st == WL_NO_SSID_AVAIL || st == WL_CONNECT_FAILED || st == WL_CONNECTION_LOST) &&
                                (attemptElapsed >= reconnectIntervalMs);
  const bool stalledDisconnected = (st == WL_DISCONNECTED) && (attemptElapsed >= (reconnectIntervalMs * 2UL));
  if (needsHardRestart || stalledDisconnected) {
    lastWifiAttemptMs = now;
    WiFi.disconnect(false);
    delay(40);
    WiFi.setHostname(buildDeviceHostname().c_str());
    WiFi.begin(activeWifiSsid(), activeWifiPass());
  }
}

void updateAutoStartRssi(unsigned long now) {
  if (!cfg.autoStartOn || sleepModeActive || bengkelModeActive) {
    cancelAutoOffWarning();
    return;
  }
  if (elapsedSince(now, lastAutoCheckMs) < AUTO_START_CHECK_MS) return;
  lastAutoCheckMs = now;

  if (WiFi.status() == WL_CONNECTED) {
    int rawRssi = WiFi.RSSI();
    if (rawRssi >= 0 || rawRssi < -100) return;

    // Filter EMA + batasi lonjakan sesaat (+/- 8 dBm) agar pembacaan jarak jauh/dekat stabil
    if (!autoRssiInit) {
      autoRssiFiltered = (float)rawRssi;
      autoRssiInit = true;
    } else {
      int prev = roundRssiFloat(autoRssiFiltered);
      int delta = rawRssi - prev;
      if (delta > 8) delta = 8;
      if (delta < -8) delta = -8;
      float clamped = (float)(prev + delta);
      autoRssiFiltered = (autoRssiFiltered * 0.60f) + (clamped * 0.40f);
    }

    int smoothRssi = roundRssiFloat(autoRssiFiltered);
    int offCutoff = (int)cfg.rssiThreshold - (int)AUTO_START_HYSTERESIS_DBM;

    if (smoothRssi >= cfg.rssiThreshold) {
      awayCount = 0;
      autoDeadbandTicks = 0;
      cancelAutoOffWarning();
      if (!kontakOn && !alarmTriggered && !robberyLock && !theftLockPending && dsPhase == DS_IDLE && hasAuthenticatedWsClient()) {
        if (autoStartReady && (!cfg.modeAman || (autoStartLockedAway && !autoStartTampered))) {
          // 1A: Kembali mendekat dari Mode Normal / terkunci otomatis -> langsung hidup
          nearCount++;
          if (nearCount >= 2) {
            nearCount = 0;
            autoStartReady = false;
            if (keylessStart) {
              lastAutoEvent = "auto_on";
              autoEventSeq++;
              actionLangsungHidup();
            } else if (cfg.modeAman) {
              actionModeNormal(); // Tingkat "kunci dan buka": mendekat hanya membuka
            }
          }
        } else if (cfg.modeAman && !autoStartLockedAway && manualLockAwayArmed &&
                   !physicalKeyStable && !readPhysicalKontakOn()) {
          // 2A: Mode Aman manual & HP sempat menjauh -> mendekat membuka kunci saja (tanpa start)
          nearCount++;
          if (nearCount >= 2) {
            nearCount = 0;
            manualLockAwayArmed = false;
            actionModeNormal();
            unlockedByManualProx = true;
          }
        } else {
          nearCount = 0;
        }
      } else {
        nearCount = 0;
      }
    } else if (smoothRssi < offCutoff) {
      nearCount = 0;
      autoDeadbandTicks = 0;
      if (kontakOn) {
        // 1A: Mesin hidup -> menjauh konsisten memulai peringatan buzzer 5 dtk sebelum mati & terkunci
        if (canAutoOffByDistance()) {
          if (!autoOffWarnActive && ++awayCount >= AUTO_OFF_AWAY_TICKS_WIFI) {
            awayCount = 0;
            startAutoOffWarning(now);
          }
        } else {
          awayCount = 0;
          cancelAutoOffWarning();
        }
      } else {
        cancelAutoOffWarning();
        awayCount++;
        if (awayCount >= 3) {
          awayCount = 0;
          if (cfg.modeAman && !autoStartLockedAway && !autoStartRelocked) {
            // 2A: HP menjauh setelah kunci manual -> siap buka saat kembali
            manualLockAwayArmed = true;
          } else if (!cfg.modeAman && unlockedByManualProx) {
            // 2A: dibuka proximity tapi tidak jadi dipakai -> kunci lagi tetap di 2A
            unlockedByManualProx = false;
            applyModeAman(true);
            manualLockAwayArmed = true;
          } else {
            autoStartReady = true;
            if (autoStartRelocked) markAutoStartAway(now);
          }
        }
      }
    } else {
      autoDeadbandTicks++;
      if (autoDeadbandTicks >= 2) {
        awayCount = 0;
        nearCount = 0;
      }
    }
  }
}
