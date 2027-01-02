#pragma once

// ============================================================================
// RECEIVER RF 433MHz, INPUT FISIK (D2/A0), TIMER SAFETY & SERIAL MONITOR
// ============================================================================

void setRfLearnMode(RfLearnTarget target, unsigned long now) {
  bool enteringLearn = (target != RF_LEARN_NONE && rfLearnTarget != target);
  rfLearnTarget = target;
  rfMulaiRekam();
  rfLearnStartedMs = (target == RF_LEARN_NONE) ? 0 : now;
  rfSwitch.setReceiveTolerance((target == RF_LEARN_NONE) ? RF_TOLERANCE_NORMAL : RF_TOLERANCE_LEARN);
  if (enteringLearn) {
    forceBeepCount(1); // 1x Beep Pendek (115ms) tanda modul siap menerima sinyal tombol remote RF
  }
}

void updateRf433Receiver(unsigned long now) {
  if (lastRfCode != 0 && (elapsedSince(now, lastRfMs) >= RF_DEBOUNCE_MS)) {
    lastRfCode = 0;
  }

  // Reset status tahan Tombol 1 (LOCK) bila tombol sudah dilepas
  if (rfLockLastPacketMs != 0 && (elapsedSince(now, rfLockLastPacketMs) > RF_HOLD_PACKET_GAP_MS)) {
    rfLockHoldStartMs       = 0;
    rfLockLastPacketMs      = 0;
    rfLockHoldSleepFired    = false;
    rfLockHoldStartedKontak = false;
  }
  if (rfLockPanicArmedMs != 0 && (elapsedSince(now, rfLockPanicArmedMs) > RF_LOCK_PANIC_WINDOW_MS)) {
    rfLockPanicArmedMs = 0;
  }

  // Reset status tahan Tombol 2 (UNLOCK) bila tombol sudah dilepas
  if (rfUnlockLastPacketMs != 0 && (elapsedSince(now, rfUnlockLastPacketMs) > RF_HOLD_PACKET_GAP_MS)) {
    rfUnlockHoldStartMs   = 0;
    rfUnlockLastPacketMs  = 0;
    rfUnlockHoldWakeFired = false;
  }

  // Reset status tahan Tombol 3 (Finder/Panic) bila tombol sudah dilepas
  if (rfFinderLastPacketMs != 0 && (elapsedSince(now, rfFinderLastPacketMs) > RF_HOLD_PACKET_GAP_MS)) {
    rfFinderHoldStartMs  = 0;
    rfFinderLastPacketMs = 0;
    rfFinderPanicFired   = false;
  }

  // Reset urutan kombinasi Tombol 4 bila tombol sudah dilepas melebihi batas waktu urutan (2,2 detik)
  if (rfStartStopLastPacketMs != 0 && (elapsedSince(now, rfStartStopLastPacketMs) > RF_BTN4_SEQ_TIMEOUT_MS)) {
    rfStartStopHoldStartMs  = 0;
    rfStartStopLastPacketMs = 0;
    rfStartStopHoldFired    = false;
    rfBtn4SeqCount          = 0;
  }

  // Auto-batal mode rekam RF jika melewati batas 15 detik atau motor terkunci/kontak menyala
  if (rfLearnTarget != RF_LEARN_NONE) {
    if (cfg.modeAman || kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
      setRfLearnMode(RF_LEARN_NONE, now);
      SARAMA_LOGLN(F("[RF] Mode rekam dibatalkan demi keamanan (Mode Aman/Kontak aktif)."));
    } else if (rfLearnStartedMs != 0 && (elapsedSince(now, rfLearnStartedMs) >= RF_LEARN_TIMEOUT_MS)) {
      setRfLearnMode(RF_LEARN_NONE, now);
      SARAMA_LOGLN(F("[RF] Waktu rekam habis (15 detik), mode rekam otomatis dibatalkan."));
    }
  }

  rfPacketRolling = false;
  unsigned long code = 0;
  const RollResult roll = rollPoll(now);
  if (roll >= ROLL_BTN1 && roll <= ROLL_BTN4) {
    rfPacketRolling = true;
    code = rollCode((uint8_t)(roll - ROLL_BTN1 + 1));
  } else {
    if (roll == ROLL_LEARN_OK) {
      forceBeepCount(1);
      broadcastWsStatus();
    } else if (roll == ROLL_LEARN_DONE) {
      forceBeepCount(3);
      SARAMA_LOGLN(F("[ROLLING] Remote rolling code terdaftar."));
      broadcastWsStatus();
    } else if (roll == ROLL_LEARN_FAIL) {
      forceLongBeepCount(1);
      SARAMA_LOGLN(F("[ROLLING] Pendaftaran gagal: waktu habis atau kunci tidak cocok."));
      broadcastWsStatus();
    } else if (roll == ROLL_REPLAY) {
      SARAMA_LOGLN(F("[ROLLING] Kode lama ditolak (rekaman diputar ulang)."));
    }
    if (rollLearnStep != 0 && (cfg.modeAman || kontakOn)) rollLearnStep = 0;
    if (!rfSwitch.available()) return;
    code = rfSwitch.getReceivedValue();
    rfSwitch.resetAvailable();
    if (code == 0 || isRollCode((uint32_t)code)) return;
    lastSeenRfCode = code;
    if (rfMasihDitahan((uint32_t)code, now)) return;
  }

  // Mode Rekam / Pairing Kode Remote RF: tekan tombol yang sama dua kali
  if (rfLearnTarget != RF_LEARN_NONE && !rfPacketRolling) {
    uint32_t learnedCode = (uint32_t)code;
    const RfTekan tekan = rfTerimaRekaman(learnedCode, now);
    if (tekan == RF_TEKAN_PERTAMA) forceBeepCount(1); // Tekan sekali lagi untuk menyimpan
    if (tekan != RF_TEKAN_KEDUA) return;
    lastRfCode = code;
    lastRfMs   = now;
    rfAbaikanSampaiLepas(learnedCode, now);
    if (!rfRekamKode((uint8_t)rfLearnTarget, learnedCode)) {
      SARAMA_LOGLN(F("[RF] Ditolak: tombol ini sudah terdaftar di remote yang satunya."));
      setRfLearnMode(RF_LEARN_NONE, now);
      forceLongBeepCount(1);
      broadcastWsStatus();
      return;
    }
    SARAMA_LOG(F("[RF] Kode remote tersimpan, tombol ke-"));
    SARAMA_LOGLN((unsigned int)rfLearnTarget);
    setRfLearnMode(RF_LEARN_NONE, now);
    rfLockHoldStartMs       = 0;
    rfLockLastPacketMs      = 0;
    rfLockHoldSleepFired    = false;
    rfLockHoldStartedKontak = false;
    rfLockPanicArmedMs      = 0;
    rfUnlockHoldStartMs     = 0;
    rfUnlockLastPacketMs    = 0;
    rfUnlockHoldWakeFired   = false;
    rfStartStopHoldStartMs  = 0;
    rfStartStopLastPacketMs = 0;
    rfStartStopHoldFired    = false;
    rfBtn4SeqCount          = 0;
    saveConfig();
    flushConfigNow();
    rfSaveSeq++;
    forceBeepCount(2); // 2x Beep Pendek (115ms) tanda kode tombol remote RF berhasil tersimpan
    return;
  }

  if (!cfg.remoteFisikOn) return; // Remote yang dimatikan pemilik tetap mati, juga saat Mode Hemat
  const uint8_t tombol = rfPacketRolling ? (uint8_t)(roll - ROLL_BTN1 + 1) : rfTombolBiasa((uint32_t)code);

  // Tombol 4:
  // - 1x Tahan Panjang (~2,4 detik): Start / Stop Mesin (WiFi tetap sesuai status saat ini)
  // - Kombinasi 3x Pencet Cepat (tanpa bunyi) + Pencet ke-4 Tahan Panjang (~2,4 detik): Reset WiFi ke Mode Setup AP (Ganti HP)
  if (tombol == 4) {
    rfLockHoldStartMs       = 0;
    rfLockLastPacketMs      = 0;
    rfLockHoldSleepFired    = false;
    rfLockHoldStartedKontak = false;
    rfLockPanicArmedMs      = 0;
    rfUnlockHoldStartMs     = 0;
    rfUnlockLastPacketMs    = 0;
    rfUnlockHoldWakeFired   = false;
    lastConnectedActivityMs = now;
    bool isNewPress = (rfStartStopLastPacketMs == 0) || (elapsedSince(now, rfStartStopLastPacketMs) > RF_BTN4_PRESS_GAP_MS);
    if (isNewPress) {
      // Jika setelah aksi tahan selesai tombol baru ditekan lagi dalam jeda <900ms, abaikan pantulan
      if (rfStartStopHoldFired && elapsedSince(now, lastRfMs) < RF_DEBOUNCE_MS) return;
      // Sinyal bisa terputus sesaat walau tombol masih ditahan: jangan dianggap tekan baru yang membalik mesin lagi
      if (rfStartStopHoldFired && elapsedSince(now, rfStartStopLastPacketMs) < RF_HOLD_RELEASE_MS) {
        rfStartStopLastPacketMs = now;
        return;
      }
      if (rfStartStopLastPacketMs != 0 && (elapsedSince(now, rfStartStopLastPacketMs) > RF_BTN4_SEQ_TIMEOUT_MS)) {
        rfBtn4SeqCount = 0;
      }
      // Jika pencetan sebelumnya ditahan terlalu lama (>1,1 dtk), bukan pencetan cepat sehingga urutan diulang dari 1
      if (rfBtn4SeqCount > 0 && rfStartStopHoldStartMs != 0 &&
          (elapsedSince(rfStartStopLastPacketMs, rfStartStopHoldStartMs) > 1100UL)) {
        rfBtn4SeqCount = 0;
      }
      rfBtn4SeqCount++;
      rfStartStopHoldStartMs  = now;
      rfStartStopLastPacketMs = now;
      rfStartStopHoldFired    = false;
      if (rfBtn4SeqCount == 1) {
        SARAMA_LOGLN(F("[RF] Tombol 4 ditekan — tahan 2-3 dtk (Start/Stop) atau 3x cepat + 1x panjang (Reset WiFi)..."));
      } else {
        SARAMA_LOG(F("[RF] Kombinasi cepat Tombol 4 ke-"));
        SARAMA_LOGLN(rfBtn4SeqCount);
      }
    } else {
      rfStartStopLastPacketMs = now;
      if (!rfStartStopHoldFired && (elapsedSince(now, rfStartStopHoldStartMs) >= RF_STARTSTOP_HOLD_MS)) {
        rfStartStopHoldFired = true;
        uint8_t completedSeq = rfBtn4SeqCount;
        rfBtn4SeqCount       = 0;
        lastRfCode           = code;
        lastRfMs             = now;

        if (completedSeq >= 4) {
          if (!cfg.modeAman && !kontakOn && !starterOn && !starterPreDelayActive && dsPhase == DS_IDLE) {
            SARAMA_LOGLN(F("[RF] Tombol 4 (3x Cepat + 1x Panjang) -> Reset WiFi ke Mode Setup AP!"));
            setStateSource("rf");
            enterWifiSetupApMode(true, true);
          } else {
            SARAMA_LOGLN(F("[RF] Reset WiFi via Tombol 4 ditolak: pastikan Mode Normal (UNLOCK) & Kontak OFF."));
            forceFastBeepCount(2, 60UL, 60UL);
          }
        } else { // Ketukan sebelum menahan tidak membatalkan perintah
          SARAMA_LOGLN(F("[RF] Tombol 4 ditahan 2.4 detik -> Eksekusi Start/Stop!"));
          if (kontakOn || dsPhase != DS_IDLE || starterOn || starterPreDelayActive) {
            if (rfTombol4BolehMatikan()) {
              setStateSource("rf");
              actionKontakOff();
            } else {
              forceFastBeepCount(2, 60UL, 60UL);
              setStateSource("rf_blocked");
              broadcastWsStatus();
            }
          } else {
            const bool rfSensitiveAllowed = !rfLockedOut() && (RF_STATIC_ALLOW_UNLOCK_START || rfTanpaHpBoleh(rfPacketRolling) || ownerPhoneNear());
            if (rfSensitiveAllowed) {
              setStateSource("rf");
              actionLangsungHidupFromRf();
            } else {
              SARAMA_LOGLN(F("[RF] Anti-replay: START via remote ditolak: wajib HP pemilik di dekat motor atau PIN."));
              forceFastBeepCount(2, 60UL, 60UL);
              setStateSource("rf_blocked");
              broadcastWsStatus();
            }
          }
        }
      }
    }
    return;
  }

  // Tombol lain ditekan -> batalkan urutan kombinasi Tombol 4
  rfBtn4SeqCount          = 0;
  rfStartStopHoldStartMs  = 0;
  rfStartStopLastPacketMs = 0;
  rfStartStopHoldFired    = false;
  if (tombol != 3) {
    rfFinderHoldStartMs  = 0;
    rfFinderLastPacketMs = 0;
    rfFinderPanicFired   = false;
  }

  // Tombol 1: LOCK
  // - Tekan 1x singkat: Kunci Mode Aman (1x Beep Tegas 240 ms)
  // - Tekan 2x cepat (hanya dari posisi mesin sedang ON): Panic Anti-Begal -> Mati + Mode Aman + Sirine Alarm 10 detik
  // - Tahan ~2,4 detik (saat Kontak OFF): Kunci Mode Aman + Masuk Mode Hemat Daya (3x Beep Pendek, WiFi OFF)
  if (tombol == 1) {
    rfUnlockHoldStartMs   = 0;
    rfUnlockLastPacketMs  = 0;
    rfUnlockHoldWakeFired = false;

    bool panicWindowActive = (rfLockPanicArmedMs != 0) &&
                             (elapsedSince(now, rfLockPanicArmedMs) <= RF_LOCK_PANIC_WINDOW_MS);
    bool releasedSincePrevLock = (rfLockLastPacketMs == 0) ||
                                 (elapsedSince(now, rfLockLastPacketMs) >= RF_BTN4_PRESS_GAP_MS);
    if (panicWindowActive && releasedSincePrevLock) {
      rfLockPanicArmedMs      = 0;
      rfLockHoldStartMs       = now;
      rfLockLastPacketMs      = now;
      rfLockHoldSleepFired    = false;
      rfLockHoldStartedKontak = true; // Cegah tahan tombol ke-2 ikut memicu sleep
      lastRfCode              = code;
      lastRfMs                = now;
      lastConnectedActivityMs = now;
      SARAMA_LOGLN(F("[RF] Tombol 1 (LOCK) 2x cepat dari mesin ON -> PANIC ANTI-BEGAL (Sirine 10 dtk)!"));
      setStateSource("rf");
      if (!cfg.modeAman || kontakOn || dsPhase != DS_IDLE || starterOn || starterPreDelayActive) {
        if (rfBolehMatikanMesin()) applyModeAman(false);
      }
      cancelFinderSequence();
      disarmBeepHardwareCutoff();
      hotspotCountdownWarnActive = false;
      hotspotWarnPulse = false;
      beepRemaining = 0;
      beepIsHigh = false;
      setMotorLastAlarmReason("panic");
      alarmTriggered = true;
      alarmTriggeredMs = now;
      alarmLastBlinkMs = now;
      alarmHornPulse = true;
      setRelay(PIN_RELAY_BEEP, true);
      if (!sleepModeActive) {
        broadcastWsStatus();
      }
      return;
    }

    bool isNewLockPress = (rfLockLastPacketMs == 0) || (elapsedSince(now, rfLockLastPacketMs) > RF_HOLD_PACKET_GAP_MS);
    if (isNewLockPress) {
      if (code == lastRfCode && elapsedSince(now, lastRfMs) < RF_DEBOUNCE_MS) return;
      lastRfCode              = code;
      lastRfMs                = now;
      lastConnectedActivityMs = now;
      rfLockHoldStartMs       = now;
      rfLockLastPacketMs      = now;
      rfLockHoldSleepFired    = false;
      rfLockHoldStartedKontak = (kontakOn || dsPhase != DS_IDLE || starterOn || starterPreDelayActive);
      rfLockPanicArmedMs      = rfLockHoldStartedKontak ? now : 0UL;
      SARAMA_LOG(F("[RF] Tombol 1 (LOCK) diterima: "));
      SARAMA_LOGLN(code);
      if (rfBolehMatikanMesin()) {
        setStateSource("rf");
        actionModeAman();
      } else {
        SARAMA_LOGLN(F("[RF] LOCK ditolak: mesin mungkin sedang melaju. Tekan 2x cepat untuk sirine."));
        forceFastBeepCount(2, 60UL, 60UL);
        setStateSource("rf_blocked");
        broadcastWsStatus();
      }
    } else {
      rfLockLastPacketMs      = now;
      lastRfCode              = code;
      lastRfMs                = now;
      lastConnectedActivityMs = now;
      if (!rfLockHoldSleepFired &&
          !rfLockHoldStartedKontak &&
          !sleepModeActive &&
          !kontakOn &&
          !starterOn &&
          !starterPreDelayActive &&
          dsPhase == DS_IDLE &&
          (elapsedSince(now, rfLockHoldStartMs) >= RF_LOCK_SLEEP_HOLD_MS)) {
        rfLockHoldSleepFired = true;
        SARAMA_LOGLN(F("[RF] Tombol 1 (LOCK) ditahan 2.4 detik -> Kunci Mode Aman & Masuk Mode Hemat Daya!"));
        setStateSource("rf");
        enterPowerSaveSleep();
      }
    }
    return;
  }

  // Tombol selain Tombol 1 -> reset status tahan & panic window Tombol 1
  rfLockHoldStartMs       = 0;
  rfLockLastPacketMs      = 0;
  rfLockHoldSleepFired    = false;
  rfLockHoldStartedKontak = false;
  rfLockPanicArmedMs      = 0;

  // Tombol 2: UNLOCK
  // - Tekan 1x singkat: Buka Mode Normal (terproteksi anti-replay bila RF_STATIC_ALLOW_UNLOCK_START=false)
  // - Tahan ~2,4 detik: Bangunkan WiFi dari Mode Hemat Daya (tetap diizinkan agar modul bisa dibangunkan)
  if (tombol == 2) {
    bool isNewUnlockPress = (rfUnlockLastPacketMs == 0) || (elapsedSince(now, rfUnlockLastPacketMs) > RF_HOLD_PACKET_GAP_MS);
    if (isNewUnlockPress) {
      if (code == lastRfCode && elapsedSince(now, lastRfMs) < RF_DEBOUNCE_MS) return;
      lastRfCode              = code;
      lastRfMs                = now;
      lastConnectedActivityMs = now;
      rfUnlockHoldStartMs     = now;
      rfUnlockLastPacketMs    = now;
      rfUnlockHoldWakeFired   = false;
      SARAMA_LOG(F("[RF] Tombol 2 (UNLOCK) diterima: "));
      SARAMA_LOGLN(code);
      const bool rfSensitiveAllowed = !rfLockedOut() && (RF_STATIC_ALLOW_UNLOCK_START || rfTanpaHpBoleh(rfPacketRolling) || ownerPhoneNear());
      if (rfSensitiveAllowed) {
        setStateSource("rf");
        actionModeNormal();
        if (WiFi.status() != WL_CONNECTED) {
          // Cegah timer failsafe 10 detik putus hotspot mengunci ulang secara otomatis setelah pengguna membuka kunci via Tombol 2
          failSafeTriggered = true;
          if (rfTanpaHpBoleh(rfPacketRolling) || rfPacketRolling) {
            // Remote sah tanpa HP: tandai perjalanan sah via remote fisik agar Anti-Begal Kunci Fisik tidak mematikan mesin
            rfUnlockedThisTrip = true;
          }
        }
      } else {
        SARAMA_LOGLN(F("[RF] Anti-replay: UNLOCK via remote ditolak: wajib HP pemilik di dekat motor atau PIN."));
        forceFastBeepCount(2, 60UL, 60UL);
        setStateSource("rf_blocked");
        broadcastWsStatus();
      }
    } else {
      rfUnlockLastPacketMs    = now;
      lastRfCode              = code;
      lastRfMs                = now;
      lastConnectedActivityMs = now;
      if (!rfUnlockHoldWakeFired &&
          (elapsedSince(now, rfUnlockHoldStartMs) >= RF_UNLOCK_WAKE_HOLD_MS)) {
        rfUnlockHoldWakeFired = true;
        if (sleepModeActive) {
          SARAMA_LOGLN(F("[RF] Tombol 2 (UNLOCK) ditahan 2.4 detik -> Bangunkan WiFi dari Mode Hemat Daya!"));
          setStateSource("rf");
          wakeFromPowerSaveSleep();
        } else {
          SARAMA_LOGLN(F("[RF] Tombol 2 (UNLOCK) ditahan 2.4 detik -> Bangunkan / paksa sambung cepat WiFi sekarang!"));
          if (wifiRadioParkedOff || wifiParkedByLowBatt || WiFi.getMode() == WIFI_OFF) {
            wakeWifiRadioOnDemand(now);
            if (WiFi.status() != WL_CONNECTED) {
              failSafeTriggered = true;
            }
          } else {
            if (wifiModemSleepActive) {
              WiFi.setSleep(false);
              wifiModemSleepActive = false;
            }
            lastWifiAttemptMs = 0; // Paksa updateWifiStation segera reconnect tanpa menunggu interval backoff
          }
          forceBeepCount(1);     // 1x beep konfirmasi WiFi aktif & siap sambung
        }
      }
    }
    return;
  }

  // Tombol selain Tombol 2 -> reset status tahan Tombol 2
  rfUnlockHoldStartMs   = 0;
  rfUnlockLastPacketMs  = 0;
  rfUnlockHoldWakeFired = false;

  // Tombol 3: Finder Motor (1x pencet) / Panic Alarm 30 dtk (tahan ~2,8 detik) — tetap bekerja di Mode Hemat tanpa menyalakan WiFi
  if (tombol == 3) {
    bool isNewFinderPress = (rfFinderLastPacketMs == 0) || (elapsedSince(now, rfFinderLastPacketMs) > RF_HOLD_PACKET_GAP_MS);
    if (isNewFinderPress) {
      if (code == lastRfCode && elapsedSince(now, lastRfMs) < RF_DEBOUNCE_MS) return;
      lastRfCode              = code;
      lastRfMs                = now;
      lastConnectedActivityMs = now;
      rfFinderHoldStartMs     = now;
      rfFinderLastPacketMs    = now;
      rfFinderPanicFired      = false;
      SARAMA_LOGLN(F("[RF] Tombol 3 (Finder Motor) -> 3x3 Beep"));
      setStateSource("rf");
      actionCariMotor();
    } else {
      rfFinderLastPacketMs    = now;
      lastRfCode              = code;
      lastRfMs                = now;
      lastConnectedActivityMs = now;
      if (!rfFinderPanicFired && (elapsedSince(now, rfFinderHoldStartMs) >= RF_FINDER_PANIC_HOLD_MS)) {
        rfFinderPanicFired = true;
        SARAMA_LOGLN(F("[RF] Tombol 3 (Cari) ditahan 2.8 detik -> PANIC ALARM 30 dtk!"));
        setStateSource("rf");
        actionPanicAlarm();
      }
    }
    return;
  }
}

void updateTimersAndSafety(unsigned long now) {
  if (starterCutByGuard && (starterOn || dsPhase == DS_CRANKING)) {
    stopStarterOutputKeepKontak();
    if (dsPhase == DS_CRANKING) dsPhase = DS_IDLE;
    SARAMA_LOGLN(F("[STARTER] Guard timer mandiri memutus dinamo starter!"));
    broadcastWsStatus();
  }

  if (starterPreDelayActive && (elapsedSince(now, starterPreDelayMs) >= BYPASS_PRE_STARTER_MS)) {
    starterPreDelayActive = false;
    if (kontakOn && isAppWifiControlAllowed()) {
      recordStarterCrankAttempt(now);
      crankBaselineVolts = readBatteryVoltageV();
      lastCrankMinVolts = 0.0f;
      smartCrankRiseTicks = 0;
      smartCrankRiseSinceMs = 0;
      starterOn = true;
      starterStartMs = now;
      crankAttemptedInCycle = true;
      setRelay(PIN_RELAY_STARTER, true);
      engageStarterGuard(MAX_STARTER_MS + 400UL);
      broadcastWsStatus();
    } else {
      stopStarterOutputKeepKontak();
    }
  }

  if (starterOn && dsPhase == DS_IDLE && !physicalStarterOwnsCrank &&
      elapsedSince(now, starterStartMs) >= SMART_CRANK_MIN_MS) {
    float liveV = readBatteryVoltageV();
    if (liveV >= BATTERY_ENGINE_RUNNING_V) {
      stopStarterOutputKeepKontak();
      cachedBatteryVolts = liveV;
      engineRunningDetectedByVolt = true;
      engineStartedInCycle = true;
      SARAMA_LOGLN(F("[STARTER] Mesin terdeteksi hidup (>=13.4V) -> hentikan starter manual otomatis!"));
      broadcastWsStatus();
    }
  }

  if (starterOn && (elapsedSince(now, starterStartMs) >= MAX_STARTER_MS)) {
    stopStarterOutputKeepKontak();
    broadcastWsStatus();
  }

  if (dsPhase == DS_WAIT_PUMP) {
    unsigned long elapsed = elapsedSince(now, dsTimerMs);
    unsigned long pumpWaitMs = ((unsigned long)cfg.fuelPumpDelayMs < BYPASS_PRE_STARTER_MS)
      ? BYPASS_PRE_STARTER_MS
      : (unsigned long)cfg.fuelPumpDelayMs;
    if (elapsed >= (pumpWaitMs - BYPASS_PRE_STARTER_MS)) {
      setRelay(PIN_RELAY_STANDAR, true);
    }
    if (elapsed >= pumpWaitMs) {
      crankBaselineVolts = readBatteryVoltageV();
      lastCrankMinVolts = 0.0f;
      enginePeakRunningV = 0.0f;
      smartCrankRiseTicks = 0;
      smartCrankRiseSinceMs = 0;
      starterOn = true;
      starterStartMs = now;
      crankAttemptedInCycle = true;
      setRelay(PIN_RELAY_STARTER, true);
      engageStarterGuard(constrain((unsigned long)cfg.starterCrankMs, STARTER_CRANK_MIN_MS, STARTER_CRANK_MAX_MS) + 400UL);
      dsPhase = DS_CRANKING;
      dsTimerMs = now;
      broadcastWsStatus();
    }
  } else if (dsPhase == DS_CRANKING) {
    unsigned long crankElapsed = elapsedSince(now, dsTimerMs);
    unsigned long crankDurMs = effectiveMotorAutoCrankMs(dsAutoRetryCount > 0);
    bool engineFiredEarly = false;
    float liveV = readBatteryVoltageV();
    if (liveV > 4.0f && (lastCrankMinVolts < 0.5f || liveV < lastCrankMinVolts)) {
      lastCrankMinVolts = liveV;
    }
    if (crankElapsed >= SMART_CRANK_MIN_MS) {
      bool baselineValid = (crankBaselineVolts >= 9.0f && crankBaselineVolts < 14.5f);
      bool sagConfirmed = baselineValid &&
                          (lastCrankMinVolts > 4.0f) &&
                          (lastCrankMinVolts <= (crankBaselineVolts - BATTERY_CRANK_SAG_MIN_V));
      bool smartRiseMet = sagConfirmed &&
                          (liveV >= BATTERY_SMART_RISE_MIN_V) &&
                          (liveV >= (crankBaselineVolts + BATTERY_SMART_DELTA_V));
      if (liveV >= BATTERY_ENGINE_RUNNING_V) {
        cachedBatteryVolts = liveV;
        engineRunningDetectedByVolt = true;
        engineStartedInCycle = true;
        engineFiredEarly = true;
        SARAMA_LOGLN(F("[STARTER] Mesin terdeteksi hidup (voltase kiprok >=13.4V) -> hentikan crank lebih awal!"));
      } else if (smartRiseMet) {
        if (smartCrankRiseSinceMs == 0) {
          smartCrankRiseSinceMs = now;
          smartCrankRiseTicks = 1;
        } else if (smartCrankRiseTicks < 255) {
          smartCrankRiseTicks++;
        }
        if (smartCrankRiseTicks >= SMART_CRANK_CONFIRM_TICKS &&
            elapsedSince(now, smartCrankRiseSinceMs) >= SMART_CRANK_HOLD_MS) {
          cachedBatteryVolts = liveV;
          engineRunningDetectedByVolt = true;
          engineStartedInCycle = true;
          engineFiredEarly = true;
          SARAMA_LOGLN(F("[STARTER] Mesin terdeteksi hidup (smart charging dV) -> hentikan crank lebih awal!"));
        }
      } else {
        smartCrankRiseTicks = 0;
        smartCrankRiseSinceMs = 0;
      }
    }
    if (engineFiredEarly || crankElapsed >= crankDurMs) {
      if (engineFiredEarly) {
        recordMotorLearnedCrankMs((uint16_t)crankElapsed);
      }
      const float savedBaselineV = crankBaselineVolts;
      const float savedMinV      = lastCrankMinVolts;
      stopStarterOutputKeepKontak();
      const bool baselineValid = (savedBaselineV >= 9.0f && savedBaselineV <= 14.5f);
      const bool sagConfirmed  = baselineValid &&
                                 (savedMinV >= 5.0f) &&
                                 (savedMinV <= (savedBaselineV - BATTERY_CRANK_SAG_MIN_V));
      const bool canAutoRetry  = !engineFiredEarly &&
                                 !engineRunningDetectedByVolt &&
                                 dsAutoRetryCount == 0 &&
                                 kontakOn &&
                                 !cfg.modeAman &&
                                 !physicalKeyOwnsKontak &&
                                 !theftLockPending &&
                                 !isStarterInCooldown(now) &&
                                 sagConfirmed &&
                                 liveV >= 9.0f &&
                                 liveV <= 14.5f &&
                                 liveV < BATTERY_ENGINE_RUNNING_V &&
                                 liveV < (savedBaselineV + BATTERY_ENGINE_DELTA_V);
      if (canAutoRetry) {
        dsRetryBaselineVolts = savedBaselineV;
        dsRetryMinVolts = savedMinV;
        dsPhase = DS_RETRY_WAIT;
        dsTimerMs = now;
        dsAutoRetryCount = 1;
        SARAMA_LOGLN(F("[STARTER] Mesin belum terdeteksi hidup -> jeda 2,5 dtk lalu auto-retry crank 1x."));
      } else {
        dsRetryBaselineVolts = 0.0f;
        dsRetryMinVolts = 0.0f;
        dsPhase = DS_IDLE;
      }
      broadcastWsStatus();
    }
  } else if (dsPhase == DS_RETRY_WAIT) {
    float liveV = readBatteryVoltageV();
    const unsigned long retryWaitElapsed = elapsedSince(now, dsTimerMs);
    const bool retryVibDetected = retryWaitElapsed > 350UL &&
                                  klGetarMs != 0 &&
                                  elapsedSince(now, klGetarMs) < (retryWaitElapsed - 350UL);
    if (!kontakOn || cfg.modeAman || physicalKeyOwnsKontak || theftLockPending ||
        liveV < 5.0f || dsRetryBaselineVolts < 9.0f || dsRetryBaselineVolts > 14.5f) {
      dsRetryBaselineVolts = 0.0f;
      dsRetryMinVolts = 0.0f;
      dsPhase = DS_IDLE;
    } else if (engineRunningDetectedByVolt ||
               liveV >= BATTERY_ENGINE_RUNNING_V ||
               liveV >= (dsRetryBaselineVolts + BATTERY_ENGINE_DELTA_V)) {
      cachedBatteryVolts = liveV;
      engineRunningDetectedByVolt = true;
      engineStartedInCycle = true;
      dsRetryBaselineVolts = 0.0f;
      dsRetryMinVolts = 0.0f;
      dsPhase = DS_IDLE;
      SARAMA_LOGLN(F("[STARTER] Mesin menyala terlambat saat jeda -> batal auto-retry."));
      broadcastWsStatus();
    } else if (retryVibDetected) {
      engineStartedInCycle = true;
      dsRetryBaselineVolts = 0.0f;
      dsRetryMinVolts = 0.0f;
      dsPhase = DS_IDLE;
      SARAMA_LOGLN(F("[STARTER] Getaran mesin terdeteksi saat jeda -> batal auto-retry."));
      broadcastWsStatus();
    } else if (retryWaitElapsed >= 2500UL) {
      if (liveV < 9.0f || liveV > 14.5f) {
        dsRetryBaselineVolts = 0.0f;
        dsRetryMinVolts = 0.0f;
        dsPhase = DS_IDLE;
        broadcastWsStatus();
      } else {
        dsRetryBaselineVolts = 0.0f;
        dsRetryMinVolts = 0.0f;
        recordStarterCrankAttempt(now);
        crankBaselineVolts = liveV;
        lastCrankMinVolts = 0.0f;
        smartCrankRiseTicks = 0;
        smartCrankRiseSinceMs = 0;
        starterOn = true;
        starterStartMs = now;
        crankAttemptedInCycle = true;
        setRelay(PIN_RELAY_STARTER, true);
        engageStarterGuard(constrain((unsigned long)cfg.starterCrankMs, STARTER_CRANK_MIN_MS, STARTER_CRANK_MAX_MS) + 400UL);
        dsPhase = DS_CRANKING;
        dsTimerMs = now;
        SARAMA_LOGLN(F("[STARTER] Auto-retry crank otomatis (1x)."));
        broadcastWsStatus();
      }
    }
  }

  // Timer pemanasan habis: keputusannya ada di keyless_motor.h (sama untuk ESP8266 dan ESP32-C3)
  if (warmupActive && (long)(now - warmupEndAtMs) >= 0) {
    warmupActive = false;
    warmupEndAtMs = 0;
    warmupHabis(now);
  }

  // OEM Auto-Relock (Re-Arm): kunci kembali ke Mode Aman bila 45 dtk tidak ada kontak ON setelah Unlock
  if (autoRelockArmed) {
    if (kontakOn || cfg.modeAman || bengkelModeActive ||
        inSetupApMode || rollLearnStep != 0 || rfLearnTarget != RF_LEARN_NONE || otaUpdateAuthorized || otaUploadSeen) {
      autoRelockArmed = false;
      autoRelockStartedMs = 0;
    } else if (elapsedSince(now, autoRelockStartedMs) >= AUTO_RELOCK_IDLE_MS) {
      bool wasEmergencyPinTrip = emergencyPinTripActive;
      autoRelockArmed = false;
      autoRelockStartedMs = 0;
      SARAMA_LOGLN(F("[OEM RE-ARM] 45 dtk tanpa kontak ON setelah Unlock -> Auto-Lock kembali ke Mode Aman!"));
      if (wasEmergencyPinTrip) {
        applyModeAman(false);
        flushConfigNow();
        forceBeepCount(3); // 3x beep pendek paksa (termasuk Mode Senyap) tanda sesi PIN Darurat terkunci kembali
      } else {
        kunciOtomatis(true);
        tungguPergiLama = true; // Terbuka tetapi tidak dipakai: jangan langsung terbuka lagi selama HP masih di sekitar motor
      }
    }
  }

  // Jalur K5 kini khusus SEIN/HAZARD independen (updateSeinTimer dipanggil bersama updateBeepTimer)

  // Proteksi Anti-Begal Kunci Fisik & Auto-Lock Kunci Tertinggal (10 / 15 / 20 detik)
  {
    const bool bleAuthedNow = bleClientConnected && bleClientAuthed;
    const bool ownerPhoneConnected = (WiFi.status() == WL_CONNECTED && (hasAuthenticatedWsClient() || wifiSessionVerified)) || bleAuthedNow;
    if (ownerPhoneConnected) {
      rfUnlockedThisTrip = false;
      emergencyPinTripActive = false;
    }

    const bool keyProtectionActive =
      (antiBegalKeySec > 0) &&
      !theftLockPending &&
      kontakOn &&
      physicalKeyOwnsKontak &&
      !rfTripExempt() &&
      !rfUnlockedThisTrip &&
      !emergencyPinTripActive &&
      !bengkelModeActive &&
      !inSetupApMode &&
      !otaUpdateAuthorized &&
      !otaUploadSeen;

    if (keyProtectionActive && !ownerPhoneConnected) {
      if (keyAntiBegalStartedMs == 0) {
        keyAntiBegalStartedMs = now;
      }
      const unsigned long timeoutMs = (unsigned long)antiBegalKeySec * 1000UL;
      const unsigned long warnSpanMs = (timeoutMs >= 15000UL) ? 5000UL : 4000UL;
      const unsigned long warnStartMs = (timeoutMs > warnSpanMs) ? (timeoutMs - warnSpanMs) : 0UL;
      const unsigned long lostMs = elapsedSince(now, keyAntiBegalStartedMs);

      if (lostMs >= timeoutMs) {
        keyAntiBegalStartedMs = 0;
        keyAntiBegalWarnActive = false;
        keyAntiBegalWarnPulse = false;
        keyOffAutoLockArmed = false;
        failSafeTriggered = true;
        onOwnerLost(now); // Sirine menyala; mesin tidak diputus di jalan, terkunci saat kontak OFF
        SARAMA_LOG(F("[ANTI-BEGAL KUNCI] Sinyal HP terputus "));
        SARAMA_LOG((unsigned int)antiBegalKeySec);
        SARAMA_LOGLN(F(" dtk saat kunci fisik ON -> sirine aktif, terkunci saat kontak OFF."));
        if (!sleepModeActive) {
          broadcastWsStatus();
        }
      } else if (lostMs >= warnStartMs) {
        if (!keyAntiBegalWarnActive) {
          keyAntiBegalWarnActive = true;
          keyAntiBegalWarnLastMs = now;
          keyAntiBegalWarnPulse = true;
          if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() &&
              !hotspotCountdownWarnActive && !bleAntiBegalWarnActive) {
            setRelay(PIN_RELAY_BEEP, true);
          }
        } else if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() &&
                   !hotspotCountdownWarnActive && !bleAntiBegalWarnActive &&
                   elapsedSince(now, keyAntiBegalWarnLastMs) >= HOTSPOT_LOSS_WARN_BLINK_MS) {
          keyAntiBegalWarnLastMs = now;
          keyAntiBegalWarnPulse = !keyAntiBegalWarnPulse;
          setRelay(PIN_RELAY_BEEP, keyAntiBegalWarnPulse);
        }
      }
    } else {
      keyAntiBegalStartedMs = 0;
      if (keyAntiBegalWarnActive) {
        keyAntiBegalWarnActive = false;
        keyAntiBegalWarnPulse = false;
        if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive() &&
            !hotspotCountdownWarnActive && !bleAntiBegalWarnActive) {
          setRelay(PIN_RELAY_BEEP, false);
        }
      }
    }

    // Auto-Lock saat kunci fisik baru diputar OFF tanpa koneksi HP (mencegah kunci tertinggal / selesai perjalanan darurat PIN)
    if (keyOffAutoLockArmed) {
      if ((!keyOffAutoLockForce && antiBegalKeySec == 0) || cfg.modeAman || kontakOn || bengkelModeActive ||
          ownerPhoneConnected || inSetupApMode || otaUpdateAuthorized || otaUploadSeen) {
        keyOffAutoLockArmed = false;
        keyOffAutoLockForce = false;
        keyOffAutoLockAtMs = 0;
      } else if (elapsedSince(now, keyOffAutoLockAtMs) >= 10000UL) {
        bool wasEmergencyPinTrip = keyOffAutoLockForce;
        keyOffAutoLockArmed = false;
        keyOffAutoLockForce = false;
        keyOffAutoLockAtMs = 0;
        if (wasEmergencyPinTrip) {
          applyModeAman(false);
          flushConfigNow();
          forceBeepCount(3); // 3x beep pendek paksa (termasuk Mode Senyap) tanda sesi PIN Darurat terkunci kembali
        } else {
          applyModeAman(true);
          flushConfigNow();
        }
        SARAMA_LOGLN(F("[AUTO-LOCK KUNCI] Kunci fisik OFF tanpa koneksi HP >= 10 dtk -> otomatis kunci Mode Aman!"));
      }
    }
  }

  // Auto-nonaktif Mode Bengkel/Valet setelah 4 jam idle (kontak/starter OFF) agar tidak lupa dimatikan
  if (bengkelModeActive) {
    if (kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
      bengkelModeStartedMs = now;
    } else if (bengkelModeStartedMs != 0 && elapsedSince(now, bengkelModeStartedMs) >= BENGKEL_AUTO_OFF_MS) {
      SARAMA_LOGLN(F("[BENGKEL] Batas 4 jam idle tercapai -> Mode Bengkel otomatis dinonaktifkan."));
      actionModeBengkelOff();
    }
  }

  updateTheftGuard(now);
  if (phoneKeysLoop(now)) broadcastWsStatus();
  updateBeepTimer(now);
  updateSeinTimer(now);
}

void updatePhysicalInputsAndTamper(unsigned long now) {
  // 1. Sensor Kunci Kontak Fisik D2 (hanya aktif jika ENABLE_KONTAK_FISIK_D2 = true)
  bool rawKeyOn = readPhysicalKontakOn();
  
  // Abaikan kedipan LOW sesaat akibat tegangan aki drop (voltage sag) saat motor baru distarter (selama starterOn aktif atau 1500ms setelah starter)
  static bool starterSagActive = false;
  static unsigned long lastStarterActiveMs = 0;
  if (starterOn || dsPhase != DS_IDLE) {
    starterSagActive = true;
    lastStarterActiveMs = now;
  } else if (starterSagActive && elapsedSince(now, lastStarterActiveMs) >= 1500UL) {
    starterSagActive = false;
  }
  bool starterSagImmunity = starterSagActive;

  if (rawKeyOn != physicalKeyLastRaw) {
    physicalKeyLastRaw = rawKeyOn;
    physicalKeyChangedMs = now;
  }
  unsigned long debounceTime = starterSagImmunity ? 300UL : (rawKeyOn ? PHYSICAL_KEY_DEBOUNCE_MS : 30UL);
  bool holdOffKeyOffForSag = !rawKeyOn && physicalKeyOwnsKontak && starterSagImmunity;
  if (!holdOffKeyOffForSag && elapsedSince(now, physicalKeyChangedMs) >= debounceTime && rawKeyOn != physicalKeyStable) {
    physicalKeyStable = rawKeyOn;
    if (physicalKeyStable) {
      if (!cfg.modeAman) {
        // Mode Normal: kunci kontak asli tetap berfungsi seperti standar pabrik meski WiFi dalam Mode Hemat
        if (!kontakOn) {
          physicalKeyOwnsKontak = true;
          setStateSource("key");
          actionKontakOnPhysicalFactory();
        } else if (!physicalKeyOwnsKontak &&
                   kontakTurnedOnAtMs > 0 &&
                   elapsedSince(now, kontakTurnedOnAtMs) >= 1500UL) {
          // Handover aman saat berkendara (mis. baterai HP hampir habis):
          // Pengendara memutar kunci kontak fisik ke ON saat mesin sudah menyala dari Aplikasi/RF.
          // Jeda >=1,5 dtk dari kontakTurnedOnAtMs memastikan bukan feedback relay D6 sesaat.
          physicalKeyOwnsKontak = true;
          smartKeyStarterActive = false;
          warmupActive = false;
          warmupEndAtMs = 0;
          setStateSource("key");
          setRelay(PIN_RELAY_STANDAR, false); // Kembalikan fungsi switch standar samping asli pabrik & hemat arus koil relay
          if (hotspotCountdownWarnActive) {
            hotspotCountdownWarnActive = false;
            hotspotWarnPulse = false;
            if (beepRemaining == 0 && !alarmTriggered && !isFinderSequenceActive()) {
              setRelay(PIN_RELAY_BEEP, false);
            }
          }
          queueBeep(1);
          SARAMA_LOGLN(F("[KONTAK_FISIK] Handover aktif: kendali dialihkan ke Kunci Kontak Fisik (aman bila HP padam)."));
          if (!sleepModeActive) {
            broadcastWsStatus();
          }
        }
      } else {
        // Mode Aman aktif & kunci dipaksa ON -> tahan semua relay OFF + beep peringatan 10 dtk (WiFi tetap sesuai status saat ini)
        physicalKeyOwnsKontak = false;
        if (!kontakOn) {
          starterOn = false;
          starterPreDelayActive = false;
          dsPhase = DS_IDLE;
          dsAutoRetryCount = 0;
          dsRetryBaselineVolts = 0.0f;
          dsRetryMinVolts = 0.0f;
          setRelay(PIN_RELAY_KONTAK, false);
          setRelay(PIN_RELAY_STARTER, false);
          setRelay(PIN_RELAY_STANDAR, false);
          cancelFinderSequence();
          disarmBeepHardwareCutoff();
          hotspotCountdownWarnActive = false;
          hotspotWarnPulse = false;
          beepRemaining = 0;
          beepIsHigh = false;
          setStateSource("key");
          setMotorLastAlarmReason("tamper_key");
          autoStartTampered = true;
          alarmTriggered = true;
          alarmTriggeredMs = now;
          alarmLastBlinkMs = now;
          alarmHornPulse = true;
          setRelay(PIN_RELAY_BEEP, true);
          if (!sleepModeActive) {
            broadcastWsStatus();
          }
        }
      }
    } else {
      if (physicalKeyOwnsKontak) {
        physicalKeyOwnsKontak = false;
        if (kontakOn) {
          setStateSource("key");
          actionKontakOff();
        }
        if ((antiBegalKeySec > 0 || emergencyPinTripActive) && !cfg.modeAman && !bengkelModeActive) {
          keyOffAutoLockArmed = true;
          keyOffAutoLockForce = emergencyPinTripActive;
          keyOffAutoLockAtMs = now;
        }
        emergencyPinTripActive = false;
      }
    }
  }

  // 2. Tombol Starter Fisik A0 (Diam >900, Ditekan <350)
  //    - Di Mode Normal: 100% murni standar pabrik (hanya memutar starter saat kontak ON; tidak ada 3x klik).
  //    - Di Mode Aman: Fitur SmartKey 3x Cepat Terproteksi & PIN Darurat 4 Digit (tahan 4 detik).
  bool rfHoldInProgress = (rfStartStopLastPacketMs != 0 && !rfStartStopHoldFired) ||
                          (rfLockLastPacketMs != 0 && !rfLockHoldSleepFired) ||
                          (rfUnlockLastPacketMs != 0 && !rfUnlockHoldWakeFired);

  // Izinkan polling A0 saat Kontak ON, Mode Aman, Mode Normal keyless (Kontak OFF), atau PIN Darurat aktif
  bool needPollA0 = ((!rfHoldInProgress || physicalStarterOwnsCrank || (!cfg.modeAman && kontakOn)) &&
                    (kontakOn || !sleepModeActive || pinEntryEnabled()));

  unsigned long starterPollIntervalMs = (sleepModeActive && !kontakOn && !emergPinEntryActive) ? 120UL : PHYSICAL_STARTER_POLL_MS;
  if (!needPollA0) {
    physicalStarterLastRaw = false;
    physicalStarterStable = false;
    starterClickCount = 0;
  } else if (elapsedSince(now, lastStarterA0PollMs) >= starterPollIntervalMs) {
    lastStarterA0PollMs = now;
    int rawA0 = analogRead(PIN_STARTER_FISIK);
    bool rawPressed = physicalStarterLastRaw ? (rawA0 < starterA0ReleaseThreshold)
                                             : (rawA0 < starterA0PressThreshold);
    if (rawPressed != physicalStarterLastRaw) {
      physicalStarterLastRaw = rawPressed;
      physicalStarterChangedMs = now;
    }

    if (elapsedSince(now, physicalStarterChangedMs) >= 30UL && rawPressed != physicalStarterStable) {
      physicalStarterStable = rawPressed;

      if (physicalStarterStable) {
        // === TOMBOL BARU SAJA DITEKAN (PRESS EVENT) ===
        starterLastPressMs = now;

        // --- PEMBATALAN PEMANASAN LEWAT TOMBOL STARTER ---
        if (!emergPinEntryActive && (warmupActive || warmupWarnActive)) {
          warmupActive = false;
          warmupEndAtMs = 0;
          starterClickCount = 0;
          cancelWarmupWarn();
          queueBeep(1);
          SARAMA_LOGLN(F("[WARMUP] Dibatalkan oleh tombol starter -> mesin tetap hidup."));
          broadcastWsStatus();
        }
        // --- MODE INPUT PIN DARURAT (4 DIGIT VIA TOMBOL STARTER) ---
        else if (emergPinEntryActive) {
          if (!emergPinWaitEnterRelease) {
            if (emergPinCurrentClicks < 9) {
              emergPinCurrentClicks++;
            }
            emergPinLastActivityMs = now;
            emergPinLastReleaseMs = 0;
          }
        }
        // --- MODE NORMAL (KONTAK ON DARI KUNCI FISIK) ---
        // Jika sedang di Mode Normal dengan kunci fisik: tombol starter murni untuk memutar dinamo starter 1x
        else if (!cfg.modeAman && kontakOn && !sesiStarterModul()) {
          if (kontakOn && !theftLockPending && !starterOn && !starterPreDelayActive && dsPhase == DS_IDLE) {
            physicalStarterOwnsCrank = true;
            engineStartedInCycle = true;
            starterPreDelayActive = false;
            starterOn = true;
            starterStartMs = now;
            crankAttemptedInCycle = true;
            setRelay(PIN_RELAY_STARTER, true);
            engageStarterGuard(MAX_STARTER_MS + 400UL);
            if (!sleepModeActive) {
              broadcastWsStatus();
            }
          }
        } else {
          // --- MODE AMAN / SESI SMARTKEY (FITUR 3X CEPAT TERPROTEKSI) ---
          if (starterLastReleaseMs == 0 || elapsedSince(now, starterLastReleaseMs) > STARTER_CLICK_GAP_MS) {
            starterClickCount = 1;
          } else {
            starterClickCount++;
          }

          SARAMA_LOG(F("[SMARTKEY_STARTER] Ketukan ke-"));
          SARAMA_LOG(starterClickCount);
          SARAMA_LOG(F(" | Kontak: "));
          SARAMA_LOGLN(kontakOn ? F("ON") : F("OFF"));

          // KASUS 1: KONTAK MASIH OFF (DI MODE AMAN) -> 3x Cepat untuk Nyalakan Kontak
          if (!kontakOn) {
            if (starterClickCount >= 3) {
              starterClickCount = 0;
              starterLastReleaseMs = 0;

              // OPSI 2 TERPROTEKSI: Wajib sesi Aplikasi terverifikasi (WS HMAC/BLE) & dekat motor atau Remote RF
              int currentRssi = (WiFi.status() == WL_CONNECTED) ? WiFi.RSSI() : -127;
              bool phoneNearby = (WiFi.status() == WL_CONNECTED) &&
                                 hasAuthenticatedWsClient() &&
                                 (currentRssi < 0) &&
                                 (currentRssi >= SMARTKEY_STARTER_MIN_RSSI_DBM);
              bool isAuthorized = phoneNearby || ownerPhoneNear() || rfAuthorizedStart ||
                                  (!cfg.modeAman && (terbukaOlehJarak || emergencyPinTripActive));

              if (isAuthorized) {
                SARAMA_LOGLN(F("[SMARTKEY_STARTER] 3x Klik Terproteksi VALID (HP dekat) -> Hidupkan Kontak!"));
                actionKontakOnFromSmartStarter();
              } else {
                SARAMA_LOG(F("[SMARTKEY_STARTER] 3x Klik DITOLAK: HP Pemilik tidak dekat motor (RSSI="));
                SARAMA_LOG(currentRssi);
                SARAMA_LOGLN(F(" dBm)!"));
                forceFastBeepCount(3, 60UL, 60UL); // 3x beep cepat peringatan akses ditolak
              }
            }
          }
          // KASUS 2: KONTAK SUDAH ON DARI SMARTKEY
          else if (sesiStarterModul()) {
            // Mesin belum hidup: 3x klik cepat langsung matikan kontak.
            // Mesin mungkin sedang hidup/melaju: wajib 2x ketuk lalu TAHAN (cegah mati tak sengaja saat berkendara).
            if (starterClickCount >= 3 && !motorMungkinDikendarai()) {
              starterClickCount = 0;
              starterLastReleaseMs = 0;
              SARAMA_LOGLN(F("[SMARTKEY_STARTER] 3x Klik Cepat saat Kontak ON (mesin mati) -> Matikan Kontak & Kunci Mode Aman!"));
              if (starterOn) {
                stopStarterOutputKeepKontak();
              }
              actionMatikanFromSmartStarter();
            }
          }
        }
      } else {
        // === TOMBOL DILEPAS (RELEASE EVENT) ===
        starterLastReleaseMs = now;

        if (emergPinEntryActive) {
          if (emergPinWaitEnterRelease) {
            emergPinWaitEnterRelease = false;
            emergPinLastActivityMs = now;
          } else if (emergPinCurrentClicks > 0) {
            emergPinLastReleaseMs = now;
            emergPinLastActivityMs = now;
          }
        }

        // Jika tombol dilepas saat starter dinamo sedang memutar
        if (physicalStarterOwnsCrank) {
          stopStarterOutputKeepKontak();
          if (!sleepModeActive) {
            broadcastWsStatus();
          }
        }
      }
    }

    // --- PIN DARURAT TOMBOL STARTER: Tahan 4 detik saat Mode Aman & Kontak OFF ---
    if (pinEntryEnabled() && cfg.modeAman && !kontakOn && !emergPinEntryActive &&
        physicalStarterStable && starterLastPressMs > 0 &&
        elapsedSince(now, starterLastPressMs) >= 4000UL) {
      starterClickCount = 0;
      if (emergPinLockedUntilMs != 0 && (long)(now - emergPinLockedUntilMs) < 0) {
        starterLastPressMs = now;
        forceFastBeepCount(4, 60UL, 60UL);
        SARAMA_LOGLN(F("[PIN_DARURAT] Terkunci sementara 5 menit karena salah 3x."));
      } else {
        if (emergPinLockedUntilMs != 0) {
          emergPinLockedUntilMs = 0;
        }
        emergPinEntryActive = true;
        emergPinWaitEnterRelease = true;
        emergPinDigitIdx = 0;
        emergPinCurrentClicks = 0;
        emergPinLastActivityMs = now;
        emergPinLastReleaseMs = 0;
        forceLongBeepCount(1); // 1x beep panjang tanda siap input digit 1
        SARAMA_LOGLN(F("[PIN_DARURAT] Mode input PIN aktif (4 digit 1..5)."));
      }
    }

    // Evaluasi jeda antar-digit PIN (1,4 dtk setelah klik dilepas) & timeout sesi (25 dtk)
    if (emergPinEntryActive) {
      if (!cfg.modeAman || kontakOn || !pinEntryEnabled()) {
        emergPinEntryActive = false;
        emergPinWaitEnterRelease = false;
        emergPinDigitIdx = 0;
        emergPinCurrentClicks = 0;
      } else if (!emergPinWaitEnterRelease && !physicalStarterStable &&
                 emergPinCurrentClicks > 0 && emergPinLastReleaseMs > 0 &&
                 elapsedSince(now, emergPinLastReleaseMs) >= 1400UL) {
        emergPinEntered[emergPinDigitIdx] = emergPinCurrentClicks;
        emergPinDigitIdx++;
        emergPinCurrentClicks = 0;
        emergPinLastReleaseMs = 0;
        emergPinLastActivityMs = now;

        if (emergPinDigitIdx < 4) {
          forceBeepCount(1); // Konfirmasi digit diterima
        } else {
          emergPinEntryActive = false;
          emergPinWaitEnterRelease = false;
          emergPinDigitIdx = 0;
          const uint8_t pinOwner = matchEnteredPin(emergPinEntered);
          if (pinOwner != 0) {
            setRobberyLock(false);
            clearPinFailures();
            if (pinOwner == 1) phoneOpenRecoveryWindow(now);
            emergencyPinTripActive = true;
            failSafeTriggered = true;
            actionModeNormal();
            forceBeepCount(2); // 2x beep konfirmasi PIN benar (termasuk saat Mode Senyap)
            SARAMA_LOGLN(F("[PIN_DARURAT] PIN BENAR -> Mode Normal darurat aktif untuk 1 perjalanan!"));
          } else {
            if (recordPinFailure(now)) {
              forceFastBeepCount(5, 60UL, 60UL);
              SARAMA_LOGLN(F("[PIN_DARURAT] Salah 3x -> terkunci (5 mnt, 15 mnt, lalu 1 jam)!"));
            } else {
              forceFastBeepCount(3, 60UL, 60UL);
              SARAMA_LOGLN(F("[PIN_DARURAT] PIN salah!"));
            }
          }
        }
      } else if (elapsedSince(now, emergPinLastActivityMs) >= 25000UL) {
        emergPinEntryActive = false;
        emergPinWaitEnterRelease = false;
        emergPinDigitIdx = 0;
        emergPinCurrentClicks = 0;
        forceFastBeepCount(2, 60UL, 60UL);
        SARAMA_LOGLN(F("[PIN_DARURAT] Timeout input PIN dibatalkan."));
      }
    }

    // Eksekusi putar dinamo starter HANYA saat tombol benar-benar ditahan melewati ambang halus
    // - Belum hidup (!engineStartedInCycle): tahan >= 280ms (setelah pompa injeksi siap 800ms) -> putar dinamo mulus
    // - Sudah hidup (engineStartedInCycle): ketukan cepat 1x/2x/3x 100% TIDAK memutar dinamo;
    //   hanya tahan panjang darurat >= 950ms jika mesin benar-benar mati mendadak
    if (physicalStarterStable &&
        kontakOn &&
        sesiStarterModul() &&
        starterClickCount == 1 &&
        !theftLockPending &&
        !starterOn &&
        !starterPreDelayActive &&
        dsPhase == DS_IDLE) {
      unsigned long smartPumpWaitMs = ((unsigned long)cfg.fuelPumpDelayMs < STARTER_INJECTION_DELAY_MS)
        ? (unsigned long)cfg.fuelPumpDelayMs
        : STARTER_INJECTION_DELAY_MS;
      bool pumpPrimed = (kontakTurnedOnAtMs == 0) || (elapsedSince(now, kontakTurnedOnAtMs) >= smartPumpWaitMs);
      unsigned long requiredHoldMs = engineStartedInCycle ? STARTER_RESTART_HOLD_MS : STARTER_CRANK_HOLD_MS;
      if (pumpPrimed && elapsedSince(now, starterLastPressMs) >= requiredHoldMs) {
        float liveV = readBatteryVoltageV();
        const bool stalledFromCharge = (enginePeakRunningV >= BATTERY_ENGINE_RUNNING_V) &&
                                       (liveV > 5.0f) &&
                                       (liveV <= (enginePeakRunningV - 0.60f)) &&
                                       (liveV < 13.20f);
        if (stalledFromCharge) {
          engineRunningDetectedByVolt = false;
          engineStartedInCycle = false;
          crankAttemptedInCycle = false;
          enginePeakRunningV = 0.0f;
        }
        if (engineRunningDetectedByVolt || liveV >= BATTERY_ENGINE_RUNNING_V) {
          if (liveV >= BATTERY_ENGINE_RUNNING_V) {
            engineRunningDetectedByVolt = true;
            engineStartedInCycle = true;
          }
          SARAMA_LOGLN(F("[SMARTKEY_STARTER] Mesin sudah hidup (>=13.4V) — blokir starter anti-grind."));
          starterClickCount = 0;
          forceFastBeepCount(3, 60UL, 60UL);
        } else if (isStarterInCooldown(now)) {
          SARAMA_LOGLN(F("[SMARTKEY_STARTER] Dinamo sedang pendinginan 5 detik — tunggu sebentar."));
          starterClickCount = 0;
          forceFastBeepCount(3, 60UL, 60UL);
        } else {
          SARAMA_LOGLN(engineStartedInCycle
            ? F("[SMARTKEY_STARTER] Tahan darurat -> Starter ulang mesin!")
            : F("[SMARTKEY_STARTER] Tahan starter valid -> Dinamo Starter Memutar Mesin!"));
          starterClickCount = 0; // Sudah menjadi aksi tahan starter, bukan urutan multi-klik
          recordStarterCrankAttempt(now);
          physicalStarterOwnsCrank = true;
          starterPreDelayActive = false;
          starterOn = true;
          starterStartMs = now;
          setRelay(PIN_RELAY_STANDAR, true); // Bypass standar samping
          crankAttemptedInCycle = true;
          setRelay(PIN_RELAY_STARTER, true);
          engageStarterGuard(MAX_STARTER_MS + 400UL);
          if (!sleepModeActive) {
            broadcastWsStatus();
          }
        }
      }
    }

    // Saat mesin hidup (sesi SmartKey/App): 2x ketuk lalu TAHAN (>=800ms) untuk mematikan & mengunci Mode Aman
    if (physicalStarterStable &&
        kontakOn &&
        sesiStarterModul() &&
        motorMungkinDikendarai() &&
        starterClickCount >= 3 &&
        starterLastPressMs > 0 &&
        elapsedSince(now, starterLastPressMs) >= STARTER_STOP_HOLD_MS) {
      starterClickCount = 0;
      starterLastReleaseMs = 0;
      SARAMA_LOGLN(F("[SMARTKEY_STARTER] 2x Ketuk + Tahan saat mesin hidup -> Matikan Motor & Kunci Mode Aman!"));
      if (starterOn) {
        stopStarterOutputKeepKontak();
      }
      actionMatikanFromSmartStarter();
    }

    // Auto-reset hitungan ketukan jika jeda melebihi batas gap (550ms)
    if (starterClickCount > 0 && !physicalStarterStable && starterLastReleaseMs > 0) {
      if (elapsedSince(now, starterLastReleaseMs) > STARTER_CLICK_GAP_MS) {
        starterClickCount = 0;
      }
    }
  }

  // 2b. Auto-OFF 1 Menit Khusus Kontak dari 3x Klik SmartKey
  //     Jika kontak dinyalakan lewat 3x klik namun dalam 60 detik tidak ada perintah starter sama sekali,
  //     otomatis matikan kontak dan kunci kembali ke Mode Aman agar aki tidak tekor.
  if (smartKeyStarterActive &&
      kontakOn &&
      !engineStartedInCycle &&
      !crankAttemptedInCycle &&
      !starterOn &&
      !starterPreDelayActive &&
      dsPhase == DS_IDLE &&
      kontakTurnedOnAtMs > 0 &&
      elapsedSince(now, kontakTurnedOnAtMs) >= SMARTKEY_IDLE_KONTAK_MS) {
    SARAMA_LOGLN(F("[SMARTKEY_STARTER] 1 menit tanpa starter -> Otomatis matikan kontak & kunci Mode Aman!"));
    actionMatikanFromSmartStarter();
  }

  // 2c. OEM Auto-OFF Kontak Idle 2 Menit (Anti-Aki Tekor)
  if (!smartKeyStarterActive &&
      kontakOn &&
      !motorHadRunInCycle &&
      !engineStartedInCycle &&
      !crankAttemptedInCycle &&
      !engineRunningDetectedByVolt &&
      !(cachedBatteryVolts >= BATTERY_ENGINE_DELTA_MIN_V) &&
      !(klGetarMs != 0 && elapsedSince(now, klGetarMs) < 30000UL) &&
      !physicalKeyOwnsKontak &&
      !bengkelModeActive &&
      !warmupActive &&
      !starterOn &&
      !starterPreDelayActive &&
      dsPhase == DS_IDLE &&
      kontakTurnedOnAtMs > 0 &&
      elapsedSince(now, kontakTurnedOnAtMs) >= IDLE_IGNITION_AUTO_OFF_MS) {
    SARAMA_LOGLN(F("[OEM SAFETY] 2 menit Kontak ON dari Aplikasi/RF tanpa starter -> Otomatis matikan kontak (anti-aki tekor)."));
    actionKontakOff();
  }

  // 2d. Starter pernah berputar tetapi pengisian aki tidak terdeteksi: mesin mungkin hidup dan motor sedang dikendarai
  //     (kiprok lemah), jadi kontak TIDAK boleh diputus otomatis. Cukup ingatkan dengan beep berkala agar aki tidak tekor.
  static unsigned long crankUnprovenSinceMs = 0;
  if (kontakOn && crankAttemptedInCycle && !engineRunningDetectedByVolt && !motorHadRunInCycle && !chargingWeakActive && !physicalKeyOwnsKontak &&
      !bengkelModeActive && !starterOn && !starterPreDelayActive && dsPhase == DS_IDLE &&
      cachedBatteryVolts > 5.0f && cachedBatteryVolts < BATTERY_ENGINE_STALL_V) {
    if (crankUnprovenSinceMs == 0) {
      crankUnprovenSinceMs = now;
    } else if (elapsedSince(now, crankUnprovenSinceMs) >= CRANK_UNPROVEN_REMIND_MS) {
      crankUnprovenSinceMs = now;
      forceBeepCount(2);
      SARAMA_LOGLN(F("[AKI] Kontak ON tanpa pengisian aki -> 2x beep pengingat (kontak tidak diputus demi keselamatan)."));
    }
  } else {
    crankUnprovenSinceMs = 0;
  }

  // 3. Peringatan Mode Aman 10 detik saat kontak fisik D2 dipaksa (Sirine SFM-27: 180ms ON / 140ms OFF)
  if (alarmTriggered) {
    unsigned long alarmInterval = alarmHornPulse ? ALARM_ON_MS : ALARM_OFF_MS;
    const unsigned long alarmDur = panicAlarmActive ? PANIC_ALARM_MS : (theftLockPending ? THEFT_SIREN_MS : MODE_AMAN_ALARM_MS);
    if (elapsedSince(now, alarmTriggeredMs) >= alarmDur) {
      alarmTriggered = false;
      panicAlarmActive = false;
      alarmHornPulse = false;
      if (beepRemaining == 0 && !isFinderSequenceActive() && !hotspotCountdownWarnActive && !bleAntiBegalWarnActive && !keyAntiBegalWarnActive && !autoOffWarnActive) {
        setRelay(PIN_RELAY_BEEP, false);
      }
      if (!hazardActive && seinPulseRemaining == 0) {
        setRelay(PIN_RELAY_SEIN, false);
      }
      if (!sleepModeActive) {
        broadcastWsStatus();
      }
    } else if (beepRemaining == 0 && !isFinderSequenceActive() && (elapsedSince(now, alarmLastBlinkMs) >= alarmInterval)) {
      alarmLastBlinkMs = now;
      alarmHornPulse = !alarmHornPulse;
      setRelay(PIN_RELAY_BEEP, alarmHornPulse);
    }
  }

  // 4. Sensor Getar HW-072 pada Pin D0 (GPIO16 dengan INPUT_PULLDOWN_16)
  //    - Aktif saat ENABLE_VIBRATION_SENSOR_D0 && cfg.vibrationSensorOn && cfg.modeAman && !kontakOn
  //      (tetap aktif saat Mode Hemat Daya agar proteksi anti-maling tidak padam saat parkir lama)
  //    - Dilengkapi: Arming Delay 2,5 dtk, Buzzer/Sirine Blanking (anti-loop bunyi terus),
  //      Proteksi Pin Stuck-HIGH (trimpot terlalu sensitif), dan Filter Multi-Pulsa (anti-EMI WiFi)
  static bool          vibModeWasActive      = false;
  static unsigned long vibModeEnteredMs      = 0;
  static unsigned long vibWarnAwayAtMs       = 0;
  static unsigned long vibLastAudioActiveMs  = 0;
  static unsigned long vibLastAlarmEndedMs   = 0;
  static bool          vibPrevAlarmTriggered = false;
  static bool          vibArmed              = false;
  static unsigned long vibIdleLowSinceMs     = 0;
  static bool          vibStuckWarnLogged    = false;
  static bool          vibLastActive         = false;
  static unsigned long vibHighStartMs        = 0;
  static bool          vibPulseCountedInHigh = false;
  static uint8_t       vibPulseCount         = 0;
  static unsigned long vibWindowStartMs      = 0;

  if (vibPrevAlarmTriggered && !alarmTriggered) {
    vibLastAlarmEndedMs = now;
    vibArmed = false;
    vibIdleLowSinceMs = 0;
    vibPulseCount = 0;
  }
  vibPrevAlarmTriggered = alarmTriggered;

  bool audioOrRelayBusy = alarmTriggered || (beepRemaining > 0) || isFinderSequenceActive() || hotspotCountdownWarnActive || bleAntiBegalWarnActive || keyAntiBegalWarnActive || autoOffWarnActive || (seinPulseRemaining > 0);
  if (audioOrRelayBusy) {
    vibLastAudioActiveMs = now;
  } else if (vibLastAudioActiveMs != 0 && elapsedSince(now, vibLastAudioActiveMs) >= VIBRATION_POST_QUIET_MS) {
    vibLastAudioActiveMs = 0;
  }
  if (vibLastAlarmEndedMs != 0 && elapsedSince(now, vibLastAlarmEndedMs) >= VIBRATION_ALARM_COOLDOWN_MS) {
    vibLastAlarmEndedMs = 0;
  }

  static bool vibArmingGraceDone = false;
  static uint8_t vibFullAlarmCycles = 0;
  static unsigned long vibLastFullAlarmMs = 0;
  bool canMonitorVibration = ENABLE_VIBRATION_SENSOR_D0 && cfg.vibrationSensorOn && cfg.modeAman && !kontakOn && !bengkelModeActive;
  vibDiagCanMonitor = canMonitorVibration;
  vibDiagAudioBusy  = audioOrRelayBusy;
  if (!canMonitorVibration) {
    vibModeWasActive      = false;
    vibWarnAwayAtMs       = 0;
    vibArmingGraceDone    = false;
    vibFullAlarmCycles    = 0;
    vibLastFullAlarmMs    = 0;
    vibArmed              = false;
    vibIdleLowSinceMs     = 0;
    vibStuckWarnLogged    = false;
    vibLastActive         = false;
    vibHighStartMs        = 0;
    vibPulseCountedInHigh = false;
    vibPulseCount         = 0;
    vibWindowStartMs      = 0;
    vibDiagArmed          = false;
    vibDiagInGrace        = false;
    vibDiagInQuiet        = false;
    vibDiagInCool         = false;
    vibDiagRawActive      = (digitalRead(PIN_VIBRATION_SENSOR) == (VIBRATION_SENSOR_ACTIVE_LOW ? LOW : HIGH));
    vibDiagPulseCount     = 0;
    vibDiagHighDurMs      = 0;
  } else {
    if (!vibModeWasActive) {
      vibModeWasActive      = true;
      vibModeEnteredMs      = now;
      vibWarnAwayAtMs       = 0;
      vibArmingGraceDone    = false;
      vibArmed              = false;
      vibIdleLowSinceMs     = 0;
      vibStuckWarnLogged    = false;
      vibLastActive         = false;
      vibHighStartMs        = 0;
      vibPulseCountedInHigh = false;
      vibPulseCount         = 0;
      vibWindowStartMs      = 0;
    }

    if (!vibArmingGraceDone && elapsedSince(now, vibModeEnteredMs) >= VIBRATION_ARM_DELAY_MS) {
      vibArmingGraceDone = true;
    }
    bool inArmingGrace  = !vibArmingGraceDone;
    bool inAudioQuiet   = audioOrRelayBusy || (vibLastAudioActiveMs != 0 && elapsedSince(now, vibLastAudioActiveMs) < VIBRATION_POST_QUIET_MS);
    bool inAlarmCool    = (vibLastAlarmEndedMs != 0 && elapsedSince(now, vibLastAlarmEndedMs) < VIBRATION_ALARM_COOLDOWN_MS);
    bool rawVibActive   = (digitalRead(PIN_VIBRATION_SENSOR) == (VIBRATION_SENSOR_ACTIVE_LOW ? LOW : HIGH));

    if (inArmingGrace || inAudioQuiet || inAlarmCool) {
      // Abaikan seluruh getaran selama jeda aktivasi, bunyi buzzer/sirine/kedip sein, dan cooldown; wajib diam stabil lagi sebelum armed
      vibArmed              = false;
      vibIdleLowSinceMs     = 0;
      vibLastActive         = rawVibActive;
      vibHighStartMs        = 0;
      vibPulseCountedInHigh = false;
      vibPulseCount         = 0;
      vibWindowStartMs      = 0;
    } else if (!vibArmed) {
      // Wajib stabil diam (LOW) minimal 350ms sebelum sensor resmi aktif (cegah bunyi nonstop jika trimpot HW-072 terlalu sensitif / kabel salah)
      if (!rawVibActive) {
        if (vibIdleLowSinceMs == 0) {
          vibIdleLowSinceMs = now;
        } else if (elapsedSince(now, vibIdleLowSinceMs) >= VIBRATION_IDLE_SETTLE_MS) {
          vibArmed           = true;
          vibStuckWarnLogged = false;
          vibLastActive      = false;
          vibHighStartMs     = 0;
          vibPulseCount      = 0;
        }
      } else {
        vibIdleLowSinceMs = 0;
        if (!vibStuckWarnLogged && elapsedSince(now, vibModeEnteredMs) >= (VIBRATION_ARM_DELAY_MS + 1000UL)) {
          vibStuckWarnLogged = true;
          SARAMA_LOGLN(F("[VIBRATION] Peringatan: Pin D0 tertahan aktif! Putar trimpot HW-072 hingga LED DO padam saat motor diam."));
        }
      }
    } else {
      // Sensor aktif & sudah stabil diam -> lakukan verifikasi pulsa getar nyata
      if (vibPulseCount > 0 && elapsedSince(now, vibWindowStartMs) > VIBRATION_PULSE_WINDOW_MS) {
        vibPulseCount = 0;
      }

      const uint8_t reqVibPulses = (vibSensitivityLevel == 1) ? 3 : ((vibSensitivityLevel == 3) ? 1 : VIBRATION_REQUIRED_PULSES);
      const unsigned long reqVibSustainedMs = (vibSensitivityLevel == 1) ? 220UL : ((vibSensitivityLevel == 3) ? 60UL : VIBRATION_SUSTAINED_MS);
      bool triggerVibrationAlarm = false;
      if (rawVibActive) {
        if (!vibLastActive || vibHighStartMs == 0) {
          vibHighStartMs        = now;
          vibPulseCountedInHigh = false;
        } else {
          unsigned long highDur = elapsedSince(now, vibHighStartMs);
          if (!vibPulseCountedInHigh && highDur >= VIBRATION_MIN_PULSE_MS) {
            vibPulseCountedInHigh = true;
            if (vibPulseCount == 0) {
              vibWindowStartMs = now;
            }
            vibPulseCount++;
            if (vibPulseCount >= reqVibPulses) {
              triggerVibrationAlarm = true;
            }
          }
          if (highDur >= reqVibSustainedMs) {
            triggerVibrationAlarm = true;
          }
        }
      } else {
        vibHighStartMs        = 0;
        vibPulseCountedInHigh = false;
      }
      vibLastActive = rawVibActive;

      if (triggerVibrationAlarm) {
        vibPulseCount         = 0;
        vibWindowStartMs      = 0;
        vibHighStartMs        = 0;
        vibPulseCountedInHigh = false;
        vibArmed              = false; // Wajib stabil diam lagi setelah siklus selesai
        vibIdleLowSinceMs     = 0;

        if (vibFullAlarmCycles > 0 && vibLastFullAlarmMs != 0 && elapsedSince(now, vibLastFullAlarmMs) >= VIBRATION_CYCLE_RESET_MS) {
          vibFullAlarmCycles = 0;
        }
        bool inWarnAwayWindow = (vibWarnAwayAtMs != 0 &&
                                 elapsedSince(now, vibWarnAwayAtMs) <= VIBRATION_WARNAWAY_WINDOW_MS);
        if (!inWarnAwayWindow) {
          // Tahap 1 (Warn-Away): Senggolan ringan pertama -> 3x beep cepat peringatan (sopan di parkiran)
          vibWarnAwayAtMs = now;
          SARAMA_LOGLN(F("[VIBRATION] Tahap 1 (Warn-Away): Senggolan ringan -> 3x beep cepat peringatan (siaga Full Alarm 10 dtk)."));
          cancelFinderSequence();
          forceFastBeepCount(3, 70UL, 70UL);
        } else if (vibFullAlarmCycles >= ALARM_VIB_MAX_CYCLES) {
          // OEM Anti-Aki Tekor: batas 3 siklus sirine penuh per sesi parkir (reset otomatis 30 mnt tenang / Mode Normal)
          vibWarnAwayAtMs = 0;
          SARAMA_LOGLN(F("[VIBRATION] Batas 3 siklus Full Alarm tercapai -> tahan sirine 10 dtk demi hemat aki (kunci paksa D2 tetap aktif penuh)."));
          cancelFinderSequence();
          forceFastBeepCount(2, 60UL, 60UL);
        } else {
          // Tahap 2 (Full Alarm): Digoyang lagi dalam 10 detik -> Sirine Alarm 10 dtk penuh & Tamper Telemetry
          vibWarnAwayAtMs = 0;
          vibFullAlarmCycles++;
          vibLastFullAlarmMs = now;
          SARAMA_LOGLN(F("[VIBRATION] Tahap 2 (Full Alarm): Getaran berulang -> Picu Sirine Alarm 10 dtk & Tamper Telemetry!"));
          cancelFinderSequence();
          disarmBeepHardwareCutoff();
          hotspotCountdownWarnActive = false;
          hotspotWarnPulse = false;
          beepRemaining = 0;
          beepIsHigh = false;
          setMotorLastAlarmReason("vibration");
          alarmTriggered = true;
          alarmTriggeredMs = now;
          alarmLastBlinkMs = now;
          alarmHornPulse = true;
          setRelay(PIN_RELAY_BEEP, true);
          if (!sleepModeActive) {
            broadcastWsStatus();
          }
        }
      }
    }
    vibDiagArmed      = vibArmed;
    vibDiagInGrace    = inArmingGrace;
    vibDiagInQuiet    = inAudioQuiet;
    vibDiagInCool     = inAlarmCool;
    vibDiagRawActive  = rawVibActive;
    vibDiagPulseCount = vibPulseCount;
    vibDiagHighDurMs  = (rawVibActive && vibHighStartMs != 0) ? elapsedSince(now, vibHighStartMs) : 0UL;
  }
}

// --- Serial Monitor CLI Produksi dipindahkan ke serial_cli.h ---

