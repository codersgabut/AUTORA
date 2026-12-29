#pragma once

// ============================================================================
// WIFI CLIENT (STEALTH STA), mDNS, AUTO-LOCK 10 DTK & AUTO-START RSSI
// ============================================================================

String buildDeviceHostname() {
  return String(DEVICE_HOSTNAME);
}

inline void applyStableWifiRadioConfig() {
  WiFi.setPhyMode(WIFI_PHY_MODE_11N);
  WiFi.setOutputPower(17.5f);
}

void startSetupApService() {
  unsigned long now = millis();
  WiFi.forceSleepWake();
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
  psRadioAsleep = false;
  wifiRadioPhase = WIFI_RADIO_IDLE;
  wifiRadioPendingStartProbe = false;
  wifiRadioPendingForceReconnect = false;
  if (psScanInProgress) {
    WiFi.scanDelete();
    psScanInProgress = false;
  }
  psProbeCyclesSinceFull = 0;
  psCycleMs = now;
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
  WiFi.setSleepMode(WIFI_NONE_SLEEP);
  applyStableWifiRadioConfig();
  IPAddress apIp(192, 168, 4, 1);
  IPAddress subnet(255, 255, 255, 0);
  WiFi.softAPConfig(apIp, apIp, subnet);
  WiFi.softAP(setupApSsid.c_str(), apPass, 6, false, 4);
  delay(100);

  Serial.print(F("[SETUP AP] Aktif -> SSID: "));
  Serial.print(setupApSsid);
  Serial.print(F(" | Sandi: "));
  if (usesSerialPass) {
    char maskedPass[16];
    formatMaskedSerialHint(activeSerialPrefix(), maskedPass, sizeof(maskedPass));
    Serial.print(maskedPass);
    Serial.print(F(" (Serial Unit — lihat stiker)"));
  } else {
    Serial.print(apPass);
    Serial.print(F(" (Default)"));
  }
  Serial.println(F(" | IP: 192.168.4.1"));
}

void clearCachedWifiBssid() {
  hasCachedWifiBssid = false;
  cachedWifiChannel = 0;
  fastReconnectTried = false;
  memset(cachedWifiBssid, 0, sizeof(cachedWifiBssid));
}

void beginWifiFastOrFull() {
  if (hasCachedWifiBssid && cachedWifiChannel > 0 && !fastReconnectTried) {
    fastReconnectTried = true;
    WiFi.begin(activeWifiSsid(), activeWifiPass(), cachedWifiChannel, cachedWifiBssid, true);
  } else {
    WiFi.begin(activeWifiSsid(), activeWifiPass());
  }
  WiFi.setAutoReconnect(true);
}

void enterWifiSetupApMode(bool clearCredentials, bool withBeep) {
  if (cfg.modeAman || kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    return;
  }
  sleepModeActive = false;
  stopFinderSequenceCompletely();
  if (clearCredentials) {
    clearCachedWifiBssid();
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
  clearCachedWifiBssid();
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
  Serial.print(F("[PROVISION] Hotspot tersimpan -> SSID: "));
  Serial.println(activeWifiSsid());
}

void startWifiServices() {
  if (!cfg.wifiProvisioned || strlen(activeWifiSsid()) == 0) {
    startSetupApService();
    return;
  }
  inSetupApMode = false;
  setupApIdleClosed = false;
  psRadioAsleep = false;
  wifiRadioPhase = WIFI_RADIO_IDLE;
  wifiRadioPendingStartProbe = false;
  wifiRadioPendingForceReconnect = false;
  bool hadScanInProgress = psScanInProgress;
  if (psScanInProgress) {
    WiFi.scanDelete();
    psScanInProgress = false;
  }
  psProbeCyclesSinceFull = 0;
  unsigned long now = millis();
  psCycleMs = now;
  fastReconnectTried = false;
  wifiReconnectFailStreak = 0;
  WiFi.forceSleepWake();
  delay(30);
  WiFi.persistent(false);
  WiFi.softAPdisconnect(true);
  if (hadScanInProgress) {
    WiFi.mode(WIFI_OFF);
    delay(20);
  }
  WiFi.mode(WIFI_STA);
  delay(30);
  applyStableWifiRadioConfig();
  WiFi.setSleepMode(WIFI_NONE_SLEEP);
  WiFi.hostname(buildDeviceHostname());
  WiFi.setAutoReconnect(true);
  beginWifiFastOrFull();

  lastWifiAttemptMs       = now;
  lastConnectedActivityMs = now;
  wifiWasConnected        = false;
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
    Serial.print(F("[UDP] Auto-discovery aktif di port "));
    Serial.println(UDP_DISCOVERY_PORT);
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
      Serial.println(F("[SETUP AP] Idle 10 menit tanpa perangkat — menutup Setup AP demi keamanan."));
      inSetupApMode = false;
      WiFi.softAPdisconnect(true);
      delay(40);
      if (cfg.wifiProvisioned && strlen(activeWifiSsid()) > 0) {
        startWifiServices();
      } else {
        // Modul belum diprovisioning: radio dimatikan. Kunci kontak ON atau tombol starter membuka Setup AP lagi.
        setupApIdleClosed = true;
        WiFi.mode(WIFI_OFF);
        WiFi.forceSleepBegin();
        delay(1);
      }
    }
    return;
  }

  const bool engineBusy = kontakOn || starterOn || starterPreDelayActive || (dsPhase != DS_IDLE);
  if (engineBusy) {
    lastConnectedActivityMs = now;
  }

  // Jangan pernah membangunkan radio WiFi dengan SSID kosong bila Setup AP sudah ditutup atau modul belum diprovisioning
  if (setupApIdleClosed || !cfg.wifiProvisioned || strlen(activeWifiSsid()) == 0) {
    return;
  }

  bool connected = (WiFi.status() == WL_CONNECTED);

  if (connected) {
    psRadioAsleep                  = false;
    wifiRadioPhase                 = WIFI_RADIO_IDLE;
    wifiRadioPendingStartProbe     = false;
    wifiRadioPendingForceReconnect = false;
    if (psScanInProgress) {
      WiFi.scanDelete();
      psScanInProgress = false;
    }
    psProbeCyclesSinceFull     = 0;
    psCycleMs                  = now;
    lastConnectedActivityMs    = now;
    disconnectStartedMs        = 0;
    failSafeTriggered          = false;
    sleepAgainWhenIdle         = false;
    wifiDisconnectBeepDone     = false;
    if (hotspotCountdownWarnActive) {
      hotspotCountdownWarnActive = false;
      hotspotWarnPulse           = false;
      if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive()) {
        setRelay(PIN_RELAY_BEEP, false);
      }
    }

    if (!wifiWasConnected) {
      wifiWasConnected        = true;
      hotspotEverConnected    = true;
      fastReconnectTried      = false;
      wifiReconnectFailStreak = 0;
      const uint8_t* bssidPtr = WiFi.BSSID();
      int32_t ch = WiFi.channel();
      if (bssidPtr != nullptr && ch > 0) {
        memcpy(cachedWifiBssid, bssidPtr, sizeof(cachedWifiBssid));
        cachedWifiChannel = ch;
        hasCachedWifiBssid = true;
      }
      Serial.print(F("[WiFi] Terhubung! IP: "));
      Serial.println(WiFi.localIP());
      stopWebSocketService();
      startWebSocketService();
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
    }
    return;
  }

  if (wifiWasConnected) {
    wifiWasConnected     = false;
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
    // 1x beep panjang (450 ms) langsung saat hotspot/WiFi terputus (kontras dari Unlock 2x pendek)
    if (hotspotEverConnected && !wifiDisconnectBeepDone) {
      wifiDisconnectBeepDone = true;
      forceLongBeepCount(1);
    }
  }

  // Titik mulai bisa sedikit di depan setelah modul restart di jalan (TRIP_RECONNECT_GRACE_MS)
  const long lostSigned = (disconnectStartedMs > 0) ? (long)(now - disconnectStartedMs) : 0L;
  const unsigned long lostMs = (lostSigned > 0) ? (unsigned long)lostSigned : 0UL;
  // Selama kontak ON batasnya mengikuti setelan anti-begal pemilik (10/15/20 dtk), sama dengan jalur kunci fisik
  unsigned long lossTimeoutMs = HOTSPOT_LOSS_TIMEOUT_MS;
  if (kontakOn && (unsigned long)antiBegalKeySec * 1000UL > lossTimeoutMs) lossTimeoutMs = (unsigned long)antiBegalKeySec * 1000UL;
  const unsigned long lossWarnStartMs = lossTimeoutMs - (HOTSPOT_LOSS_TIMEOUT_MS - HOTSPOT_LOSS_WARN_START_MS);

  // Peringatan buzzer cepat pada 4 detik terakhir jika kontak masih ON dari kontrol WiFi App
  // (Tidak mematikan motor bila dihidupkan lewat Kunci Kontak Fisik D2, Remote Fisik RF, atau Mode Bengkel)
  bool wifiOwnedIgnition = kontakOn && !rfTripExempt() && !emergencyPinTripActive && !physicalKeyOwnsKontak && !bengkelModeActive &&
                           (antiBegalJalan() || !motorMungkinDikendarai());
  if (hotspotEverConnected &&
      !failSafeTriggered &&
      disconnectStartedMs > 0 &&
      wifiOwnedIgnition &&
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
  // (Diabaikan bila dihidupkan lewat Remote RF / Kunci Fisik / Mode Bengkel aktif)
  if (hotspotEverConnected &&
      !failSafeTriggered &&
      disconnectStartedMs > 0 &&
      lostMs >= lossTimeoutMs) {
    if (rfTripExempt() || (kontakOn && emergencyPinTripActive) || physicalKeyOwnsKontak || bengkelModeActive ||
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

  const unsigned long idleTanpaHpMs = elapsedSince(now, lastConnectedActivityMs);

  // Tadi sedang Mode Hemat lalu dibangunkan kunci/tombol starter, tetapi HP pemilik tidak datang -> hemat lagi tanpa bunyi
  if (sleepAgainWhenIdle && !engineBusy && !alarmTriggered && !bengkelModeActive && cfg.modeAman &&
      idleTanpaHpMs >= WAKE_RESLEEP_MS) {
    enterPowerSaveSleep(true);
    return;
  }

  // 12 jam tanpa HP: pastikan terkunci. Radio TIDAK dimatikan total: tetap mengintip hotspot tiap 1 menit (di bawah),
  // sehingga HP pemilik selalu bisa tersambung sendiri tanpa remote.
  const bool idleLama = idleTanpaHpMs >= IDLE_SLEEP_TIMEOUT_MS;
  if (idleLama && !engineBusy && !alarmTriggered && !bengkelModeActive && !cfg.modeAman) {
    applyModeAman(false);
    flushConfigNow();
  }

  // Ultra-Smart Power Save (Smart Short-Probe non-blocking):
  // Saat parkir >=15 mnt tanpa Hotspot, radio bangun singkat (~2 dtk async scan) untuk mengecek SSID Hotspot HP.
  // Transisi bangun/reset radio dijalankan non-blocking via state machine millis() agar loop RF 433MHz bebas jeda delay().
  bool forceReconnectNow = false;
  if (wifiRadioPhase != WIFI_RADIO_IDLE) {
    if ((long)(now - wifiRadioPhaseReadyAtMs) < 0) {
      return;
    }
    if (wifiRadioPhase == WIFI_RADIO_WAKE_WAIT_STA) {
      WiFi.persistent(false);
      WiFi.mode(WIFI_STA);
      wifiRadioPhase = WIFI_RADIO_STA_WAIT_READY;
      wifiRadioPhaseReadyAtMs = now + 30UL;
      return;
    } else if (wifiRadioPhase == WIFI_RADIO_RESET_WAIT_STA) {
      WiFi.persistent(false);
      WiFi.mode(WIFI_STA);
      wifiRadioPhase = WIFI_RADIO_STA_WAIT_READY;
      wifiRadioPhaseReadyAtMs = now + 30UL;
      return;
    } else if (wifiRadioPhase == WIFI_RADIO_STA_WAIT_READY) {
      applyStableWifiRadioConfig();
      WiFi.setSleepMode(WIFI_NONE_SLEEP);
      WiFi.setAutoReconnect(true);
      psRadioAsleep = false;
      wifiReconnectFailStreak = 0;
      wifiRadioPhase = WIFI_RADIO_IDLE;
      bool startProbe = wifiRadioPendingStartProbe;
      bool doForce = wifiRadioPendingForceReconnect;
      wifiRadioPendingStartProbe = false;
      wifiRadioPendingForceReconnect = false;
      psCycleMs = now;
      if (startProbe) {
        if (psProbeCyclesSinceFull >= (idleLama ? 29 : 5)) {
          // Fallback berkala (tiap siklus ke-6; tiap 30 menit setelah 12 jam) agar Hotspot dengan SSID tersembunyi tetap bisa tersambung
          psProbeCyclesSinceFull = 0;
          psScanInProgress = false;
          forceReconnectNow = true;
        } else {
          psProbeCyclesSinceFull++;
          WiFi.scanDelete();
          int8_t scanStart = WiFi.scanNetworks(true, false);
          if (scanStart == WIFI_SCAN_RUNNING) {
            psScanInProgress = true;
            return;
          }
          psScanInProgress = false;
          forceReconnectNow = true;
        }
      } else if (doForce) {
        forceReconnectNow = true;
      }
    }
  }
  {
    unsigned long idleMs = elapsedSince(now, lastConnectedActivityMs);
    bool busy = kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE || alarmTriggered || bengkelModeActive;
    if (busy || idleMs < WIFI_PS_START_AFTER_MS) {
      if (psScanInProgress) {
        WiFi.scanDelete();
        WiFi.mode(WIFI_OFF);
        psScanInProgress = false;
        wifiRadioPhase = WIFI_RADIO_RESET_WAIT_STA;
        wifiRadioPhaseReadyAtMs = now + 20UL;
        wifiRadioPendingStartProbe = false;
        wifiRadioPendingForceReconnect = true;
        psProbeCyclesSinceFull = 0;
        return;
      }
      if (psRadioAsleep) {
        WiFi.forceSleepWake();
        wifiRadioPhase = WIFI_RADIO_WAKE_WAIT_STA;
        wifiRadioPhaseReadyAtMs = now + 30UL;
        wifiRadioPendingStartProbe = false;
        wifiRadioPendingForceReconnect = true;
        psProbeCyclesSinceFull = 0;
        return;
      }
      psProbeCyclesSinceFull = 0;
      psCycleMs = now;
    } else if (!forceReconnectNow) {
      unsigned long sleepMs = idleLama ? WIFI_PS_DEEP_SLEEP_MS : (idleMs >= WIFI_PS_LONG_AFTER_MS)
        ? 18000UL
        : ((idleMs >= WIFI_PS_MED_AFTER_MS) ? 12000UL : 8000UL);
      if (psRadioAsleep) {
        if (elapsedSince(now, psCycleMs) >= sleepMs) {
          WiFi.forceSleepWake();
          wifiRadioPhase = WIFI_RADIO_WAKE_WAIT_STA;
          wifiRadioPhaseReadyAtMs = now + 30UL;
          wifiRadioPendingStartProbe = true;
          wifiRadioPendingForceReconnect = false;
          return;
        } else {
          return;
        }
      } else if (psScanInProgress) {
        int8_t scanRes = WiFi.scanComplete();
        if (scanRes == WIFI_SCAN_RUNNING) {
          if (elapsedSince(now, psCycleMs) < 4500UL) {
            return; // Masih memindai async (~1,5..2,2 dtk) tanpa memblokir RF/alarm/timer
          }
          // Timeout pengaman bila driver scan macet -> fallback koneksi langsung non-blocking
          WiFi.scanDelete();
          WiFi.mode(WIFI_OFF);
          psScanInProgress = false;
          wifiRadioPhase = WIFI_RADIO_RESET_WAIT_STA;
          wifiRadioPhaseReadyAtMs = now + 20UL;
          wifiRadioPendingStartProbe = false;
          wifiRadioPendingForceReconnect = true;
          return;
        } else {
          psScanInProgress = false;
          bool foundHotspot = false;
          const char* targetSsid = activeWifiSsid();
          if (scanRes > 0) {
            for (int i = 0; i < scanRes; i++) {
              if (WiFi.SSID(i) == targetSsid) {
                const uint8_t* bssidPtr = WiFi.BSSID(i);
                int32_t ch = WiFi.channel(i);
                if (bssidPtr != nullptr && ch > 0) {
                  memcpy(cachedWifiBssid, bssidPtr, sizeof(cachedWifiBssid));
                  cachedWifiChannel = ch;
                  hasCachedWifiBssid = true;
                  fastReconnectTried = false;
                }
                foundHotspot = true;
                break;
              }
            }
          }
          WiFi.scanDelete();
          if (foundHotspot) {
            // Hotspot HP terdeteksi di udara -> langsung sambung dengan BSSID & channel terbaru
            psProbeCyclesSinceFull = 0;
            psCycleMs = now;
            forceReconnectNow = true;
          } else {
            // Hotspot HP tidak terdeteksi -> segera tidur lagi agar hemat aki maksimal
            WiFi.mode(WIFI_OFF);
            WiFi.forceSleepBegin();
            psRadioAsleep = true;
            psCycleMs = now;
            return;
          }
        }
      } else if (psCycleMs == 0) {
        psCycleMs = now;
      } else if (elapsedSince(now, psCycleMs) >= WIFI_PS_WAKE_WINDOW_MS) {
        WiFi.mode(WIFI_OFF);
        WiFi.forceSleepBegin();
        psRadioAsleep = true;
        psCycleMs = now;
        return;
      }
    }
  }

  // Backoff progresif saat radio sedang bangun mencari Hotspot HP; jaga WIFI_NONE_SLEEP selama jendela bangun
  // agar handshake WPA2 + DHCP tuntas cepat sebelum kembali forceSleep
  unsigned long idleDisconnectedMs = elapsedSince(now, lastConnectedActivityMs);
  unsigned long reconnectIntervalMs = WIFI_RECONNECT_MS;
  if (!kontakOn) {
    if (idleDisconnectedMs >= WIFI_BACKOFF_SLOW_AFTER_MS) {
      reconnectIntervalMs = WIFI_RECONNECT_SLOW_MS;
    } else if (idleDisconnectedMs >= WIFI_BACKOFF_MED_AFTER_MS) {
      reconnectIntervalMs = WIFI_RECONNECT_MED_MS;
    }
  }

  bool fastFallbackDue = !forceReconnectNow && fastReconnectTried && elapsedSince(now, lastWifiAttemptMs) >= 4000UL;
  if (fastFallbackDue) {
    // Cache BSSID/channel tidak merespons dalam 4 dtk (Hotspot HP pindah channel / acak MAC):
    // hapus cache lama dan langsung fallback ke full-scan dalam jendela bangun yang sama tanpa mematikan autoReconnect.
    clearCachedWifiBssid();
    lastWifiAttemptMs = now;
    WiFi.hostname(buildDeviceHostname());
    WiFi.begin(activeWifiSsid(), activeWifiPass());
    WiFi.setAutoReconnect(true);
    return;
  }

  if (forceReconnectNow || elapsedSince(now, lastWifiAttemptMs) >= reconnectIntervalMs) {
    if (!forceReconnectNow && WiFi.status() == WL_IDLE_STATUS && elapsedSince(now, lastWifiAttemptMs) < (reconnectIntervalMs + 5000UL)) {
      return; // Jangan potong paksa handshake WPA2/DHCP yang sedang berlangsung
    }
    if (forceReconnectNow) {
      fastReconnectTried = false; // Baru bangun dari siklus sleep -> coba fast BSSID/channel dulu jika cache valid
    } else if (wifiReconnectFailStreak < 10) {
      wifiReconnectFailStreak++;
    }
    lastWifiAttemptMs = now;
    if (!forceReconnectNow && wifiReconnectFailStreak >= 3) {
      // Self-recovery bersih non-blocking bila stack STA ESP8266 macet setelah putus jaringan
      wifiReconnectFailStreak = 0;
      clearCachedWifiBssid();
      WiFi.mode(WIFI_OFF);
      wifiRadioPhase = WIFI_RADIO_RESET_WAIT_STA;
      wifiRadioPhaseReadyAtMs = now + 50UL;
      wifiRadioPendingStartProbe = false;
      wifiRadioPendingForceReconnect = true;
      return;
    }
    WiFi.hostname(buildDeviceHostname());
    beginWifiFastOrFull();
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
