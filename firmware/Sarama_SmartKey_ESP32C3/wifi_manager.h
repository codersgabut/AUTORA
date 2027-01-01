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
  wifiSessionVerified = false;
  wifiSessionBssidValid = false;
  hotspotEverConnected = false;
  wifiConnectBeepDone = false;
  wifiDisconnectBeepDone = false;
  disconnectStartedMs = 0;
  failSafeTriggered = false;
  rfAuthorizedStart = false;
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
    phoneClearAll();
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

static unsigned long wifiCpuBoostUntilMs = 0;

void parkWifiRadioForBlePowerSave() {
  if (inSetupApMode) return;
  stopWebSocketService();
  if (mdnsRunning) {
    MDNS.end();
    mdnsRunning = false;
  }
  stopUdpDiscoveryService();
  wifiWasConnected     = false;
  wifiSessionVerified  = false;
  wifiSessionBssidValid = false;
  wifiModemSleepActive = false;
  wifiRadioParkedOff   = true;
  wifiWakeWindowUntilMs = 0;
  wifiCpuBoostUntilMs   = 0;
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
  wifiCpuBoostUntilMs   = now + 25000UL;
  delay(10);
  WiFi.persistent(false);
  WiFi.softAPdisconnect(true);
  WiFi.mode(WIFI_STA);
  WiFi.disconnect(false);
  delay(50);
  WiFi.setTxPower(WIFI_POWER_11dBm);
  WiFi.setSleep(false);
  WiFi.setHostname(buildDeviceHostname().c_str());
  WiFi.setAutoReconnect(true);
  WiFi.begin(activeWifiSsid(), activeWifiPass());

  lastWifiAttemptMs         = now;
  lastConnectedActivityMs   = now;
  lastWifiActiveOrEngagedMs = now;
  wifiWasConnected          = false;
  wifiSessionVerified       = false;
  wifiSessionBssidValid     = false;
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

static uint8_t       udpAnnounceRemaining = 0;
static unsigned long udpAnnounceNextMs    = 0;

void sendUdpAnnounce() {
  if (!udpDiscoveryRunning || inSetupApMode || WiFi.status() != WL_CONNECTED) return;
  char msg[180];
  int len = snprintf(
    msg,
    sizeof(msg),
    "{\"ok\":true,\"announce\":true,\"device\":\"%s\",\"host\":\"%s\",\"port\":%u,\"wsPort\":%u,\"setupMode\":false}",
    DEVICE_NAME,
    DEVICE_HOSTNAME,
    (unsigned int)HTTP_PORT,
    (unsigned int)WS_PORT
  );
  if (len <= 0 || len >= (int)sizeof(msg)) return;
  IPAddress gw = WiFi.gatewayIP();
  if ((uint32_t)gw != 0) {
    discoveryUdp.beginPacket(gw, UDP_ANNOUNCE_PORT);
    discoveryUdp.write((const uint8_t*)msg, (size_t)len);
    discoveryUdp.endPacket();
  }
  discoveryUdp.beginPacket(IPAddress(255, 255, 255, 255), UDP_ANNOUNCE_PORT);
  discoveryUdp.write((const uint8_t*)msg, (size_t)len);
  discoveryUdp.endPacket();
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
  const bool wifiAuthedNow = wifiConnectedNow && (hasAuthenticatedWsClient() || wifiSessionVerified);
  if (engineBusy || bleAuthedActive || wifiAuthedNow) {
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
    enterPowerSaveSleep(); // Asal kunci tidak berubah: tidur sendiri bukan kunci manual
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
    const uint8_t* curBssid = WiFi.BSSID();
    if (curBssid != nullptr) {
      if (wifiSessionBssidValid && memcmp(wifiSessionBssid, curBssid, 6) != 0) {
        wifiSessionVerified = false;
        for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
          wsClientSessionAuthed[i] = false;
          wsClientNonce[i][0] = '\0';
          wsClientSessionKey[i][0] = '\0';
          wsClientCmdSeq[i] = 0;
        }
        SARAMA_LOGLN(F("[WiFi] BSSID hotspot berubah -> sesi verifikasi Wi-Fi direset."));
      }
      memcpy(wifiSessionBssid, curBssid, 6);
      wifiSessionBssidValid = true;
    }

    const bool wifiOwnerAuthed = hasAuthenticatedWsClient() || wifiSessionVerified;
    if (hasAuthenticatedWsClient()) {
      udpAnnounceRemaining = 0;
    }
    if (wifiOwnerAuthed) {
      lastConnectedActivityMs    = now;
      hotspotEverConnected       = true;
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
    } else if (hotspotEverConnected && !failSafeTriggered && disconnectStartedMs == 0) {
      disconnectStartedMs = (now == 0) ? 1UL : now;
    }

    if (!wifiWasConnected) {
      wifiWasConnected     = true;
      wifiConnectedSinceMs = now;
      wifiCpuBoostUntilMs  = 0;
      if (wifiModemSleepActive) {
        WiFi.setSleep(false);
        wifiModemSleepActive = false;
      }
      SARAMA_LOG(F("[WiFi] Terhubung! IP: "));
      SARAMA_LOGLN(WiFi.localIP());
      startMdnsService();
      startUdpDiscoveryService();
      sendUdpAnnounce();
      udpAnnounceRemaining = 10;
      udpAnnounceNextMs    = now + 500UL;
      autoRssiInit = false;
      if (!wifiConnectBeepDone) {
        wifiConnectBeepDone = true;
        forceBeepCount(2); // 2x beep pendek (abaikan silent mode) konfirmasi Hotspot HP terhubung
      }
      broadcastWsStatus();
    } else {
      if (!hasAuthenticatedWsClient() && udpAnnounceRemaining > 0 && (long)(now - udpAnnounceNextMs) >= 0) {
        sendUdpAnnounce();
        udpAnnounceRemaining--;
        udpAnnounceNextMs = now + 1500UL;
      }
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
    if (wifiOwnerAuthed) return;
  } else if (wifiWasConnected) {
    wifiWasConnected     = false;
    wifiSessionVerified  = false;
    wifiSessionBssidValid = false;
    wifiConnectedSinceMs = 0;
    udpAnnounceRemaining = 0;
    disconnectStartedMs  = now;
    wifiConnectBeepDone = false;
    autoRssiInit        = false;
    if (mdnsRunning) {
      MDNS.end();
      mdnsRunning = false;
    }
    stopUdpDiscoveryService();
    for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
      wsClientSessionAuthed[i] = false;
      wsClientNonce[i][0] = '\0';
      wsClientSessionKey[i][0] = '\0';
      wsClientCmdSeq[i] = 0;
      wsClientConnectedMs[i] = 0;
    }
    // 1x beep panjang (450 ms) langsung saat hotspot/WiFi terputus (kontras dari Unlock 2x pendek)
    if (hotspotEverConnected && !wifiDisconnectBeepDone) {
      wifiDisconnectBeepDone = true;
      forceLongBeepCount(1);
    }
  }

  const long lostSigned = (disconnectStartedMs > 0) ? (long)(now - disconnectStartedMs) : 0L;
  const unsigned long lostMs = (lostSigned > 0) ? (unsigned long)lostSigned : 0UL;
  // Selama kontak ON batasnya mengikuti setelan anti-begal pemilik (10/15/20 dtk), sama dengan jalur kunci fisik
  unsigned long lossTimeoutMs = HOTSPOT_LOSS_TIMEOUT_MS;
  if (kontakOn && (unsigned long)antiBegalKeySec * 1000UL > lossTimeoutMs) lossTimeoutMs = (unsigned long)antiBegalKeySec * 1000UL;
  const unsigned long lossWarnStartMs = lossTimeoutMs - (HOTSPOT_LOSS_TIMEOUT_MS - HOTSPOT_LOSS_WARN_START_MS);

  // Peringatan buzzer cepat pada 4 detik terakhir jika kontak masih ON dari kontrol WiFi App
  // (Tidak mematikan motor bila dihidupkan lewat Kunci Kontak Fisik D2, Remote RF, BLE terautentikasi, atau Mode Bengkel)
  bool wifiOwnedIgnition = kontakOn && !rfTripExempt() && !emergencyPinTripActive && !physicalKeyOwnsKontak && !bleAuthedActive && !bengkelModeActive &&
                           (antiBegalJalan() || !motorMungkinDikendarai());
  if (hotspotEverConnected &&
      !failSafeTriggered &&
      disconnectStartedMs > 0 &&
      wifiOwnedIgnition &&
      !keylessSedangMemutus() &&
      lostMs >= lossWarnStartMs &&
      lostMs < lossTimeoutMs) {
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

  // Failsafe putus hotspot -> matikan motor & aktifkan Mode Aman
  if (hotspotEverConnected &&
      !failSafeTriggered &&
      disconnectStartedMs > 0 &&
      !keylessSedangMemutus() &&
      lostMs >= lossTimeoutMs) {
    if (rfTripExempt() || (kontakOn && emergencyPinTripActive) || physicalKeyOwnsKontak || bleAuthedActive || bengkelModeActive ||
        (motorMungkinDikendarai() && !antiBegalJalan())) {
      failSafeTriggered = true;
    } else if (motorMungkinDikendarai()) {
      failSafeTriggered = true;
      hotspotCountdownWarnActive = false;
      hotspotWarnPulse = false;
      onOwnerLost(now); // Sirine menyala; mesin tidak diputus di jalan, terkunci saat kontak OFF
    } else {
      bool wasEngineOrKontakActive = kontakOn || dsPhase != DS_IDLE || starterOn || starterPreDelayActive;
      failSafeTriggered = true;
      hotspotCountdownWarnActive = false;
      hotspotWarnPulse = false;
      if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() && !keyAntiBegalWarnActive && !autoOffWarnActive) {
        setRelay(PIN_RELAY_BEEP, false);
      }
      kunciOtomatis(wasEngineOrKontakActive || !cfg.autoStartOn || terbukaOlehJarak);
    }
  }

  if (connected) return;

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
  const bool stalledDisconnected = (st == WL_DISCONNECTED) && (attemptElapsed >= (reconnectIntervalMs + 3000UL));
  if (needsHardRestart || stalledDisconnected) {
    lastWifiAttemptMs = now;
    WiFi.disconnect(false);
    delay(40);
    WiFi.setHostname(buildDeviceHostname().c_str());
    WiFi.begin(activeWifiSsid(), activeWifiPass());
  }
}
