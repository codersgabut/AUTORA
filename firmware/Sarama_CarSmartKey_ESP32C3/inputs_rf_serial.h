#pragma once
#include <Arduino.h>
#include <WiFi.h>
#include "config.h"
#include "crypto_auth.h"
#include "state_globals.h"
#include "car_storage.h"
#include "car_actions.h"

void prosesInputFisikMobil(unsigned long now) {
  // 0. Tombol RESET Fisik (SW1 di GPIO9, tahan 5 detik = Reset Wi-Fi & masuk Setup AP)
  //    Keamanan: Ditolak saat Mode Aman atau saat kontak/mesin/AC/starter aktif agar aman saat berkendara.
  if (!cfg.modeAman && !kontakHidup && !mesinHidup && !acHidup && startState == START_IDLE && digitalRead(PIN_RESET_BTN) == LOW) {
    if (resetBtnHoldStart == 0) {
      resetBtnHoldStart = now;
    } else if (elapsedSince(now, resetBtnHoldStart) >= RESET_HOLD_MS) {
      resetBtnHoldStart = 0;
      cfg.ssid[0] = '\0';
      cfg.pass[0] = '\0';
      cfg.wifiProvisioned = false;
      saveConfig();
      flushConfigNow();
      bip(3, 180, 120, true);
      kedipSein(3);
      SARAMA_LOGLN(F("[RESET] Tombol RESET ditahan 5 dtk -> Reset Wi-Fi & Restart ke Setup AP!"));
      otaRebootPending = true;
      otaRebootAtMs = now + 900UL;
      return;
    }
  } else {
    resetBtnHoldStart = 0;
  }

  // 1. Debounce Pedal Rem (U4 PC817C), Rem Tangan/Netral HBK (U7 PC817C), & Deteksi Jumper IG1 (U8 PC817C)
  bool rawRem       = (digitalRead(PIN_REM) == LOW);
  bool rawHandbrake = (digitalRead(PIN_HBK) == LOW);
  bool rawIgnSense  = (digitalRead(PIN_IGN_SENSE) == LOW);
  if (rawHandbrake != handbrakeLastRaw) {
    handbrakeLastRaw = rawHandbrake;
    handbrakeChangedMs = now;
  }
  if (elapsedSince(now, handbrakeChangedMs) >= DEBOUNCE_INPUT_MS && rawHandbrake != handbrakeStable) {
    handbrakeStable = rawHandbrake;
    broadcastStatusAll();
  }

  if (rawIgnSense != ignSenseLastRaw) {
    ignSenseLastRaw = rawIgnSense;
    ignSenseChangedMs = now;
  }
  if (elapsedSince(now, ignSenseChangedMs) >= DEBOUNCE_INPUT_MS && rawIgnSense != ignSenseStable) {
    ignSenseStable = rawIgnSense;
    if (ignSenseStable && !kontakHidup && !mesinHidup && startState == START_IDLE && !bengkelModeActive) {
      // Deteksi Jumper Paksa (+12V masuk ke jalur IG1 padahal modul tidak menyalakan kontak!)
      ignTamperActive = true;
      SARAMA_LOGLN(F("[TAMPER] Jumper paksa +12V terdeteksi pada IG1! Alarm aktif & Immobilizer terkunci!"));
      setModeAman(true);
      flushConfigNow();
      triggerAlarmPintu(now, false);
    } else if (!ignSenseStable && ignTamperActive) {
      ignTamperActive = false;
      broadcastStatusAll();
    } else {
      broadcastStatusAll();
    }
  }

  if (rawRem != remLastRaw) {
    remLastRaw = rawRem;
    remChangedMs = now;
  }
  if (elapsedSince(now, remChangedMs) >= DEBOUNCE_INPUT_MS && rawRem != remStable) {
    remStable = rawRem;
    if (remStable) {
      // OEM Keyless Takeover / Anti-Hijack saat mesin menyala dari Remote Start
      if (remoteStartActive && (mesinHidup || startState != START_IDLE)) {
        const bool ownerPresent = (bleClientConnected && bleClientAuthed) ||
                                  hasAuthenticatedWsClient() ||
                                  bengkelModeActive;
        if (ownerPresent) {
          remoteStartActive  = false;
          remoteStartEndAtMs = 0;
          bip(1, 90, 0);
          SARAMA_LOGLN(F("[TAKEOVER] Rem diinjak dengan HP terautentikasi -> berpindah mulus ke mode berkendara!"));
          broadcastStatusAll();
        } else {
          SARAMA_LOGLN(F("[ANTI-HIJACK] Rem diinjak saat Remote Start TANPA HP terautentikasi -> matikan mesin & kunci!"));
          aksiMatikanMesin(false);
          setModeAman(true);
          aksiKunciPintu();
          bip(10, 140, 140, true);
          return;
        }
      }
      if (alarmRemAktif && siapAlarmRem && !bengkelModeActive) {
        alarmRemBunyi = true;
        siapAlarmRem  = false;
        bip(30, 100, 150, true);
        broadcastStatusAll();
      }
      if (mesinHidup) {
        countInjakRem++;
        if (countInjakRem == 2 && !pintuTerkunci && cfg.autoLockRem && !bengkelModeActive) {
          countInjakRem = 0;
          aksiKunciPintu();
        } else if (countInjakRem >= 3) {
          countInjakRem = 0;
        }
      }
    }
  }

  // 2. Debounce Tombol Push Start/Stop (GPIO1 ADC1_CH1, Active-LOW ke GND)
  //    Keselamatan OEM:
  //    - Mesin mati + rem diinjak -> 1x klik start mesin
  //    - Mesin hidup + rem kaki & rem tangan (parkir) -> 1x klik matikan mesin & buka pintu
  //    - Mesin hidup + rem tangan turun (melaju) -> 1x klik diabaikan (anti tersenggol), wajib tahan 2 dtk untuk Emergency Stop
  if (!cfg.modeAman) {
    int adcTombol = analogRead(PIN_TOMBOL);
    bool rawTombol = tombolLastRaw ? (adcTombol < 2400) : (adcTombol < 1400);
    if (rawTombol != tombolLastRaw) {
      tombolLastRaw = rawTombol;
      tombolChangedMs = now;
    }
    if (elapsedSince(now, tombolChangedMs) >= DEBOUNCE_INPUT_MS && rawTombol != tombolStable) {
      tombolStable = rawTombol;
      if (tombolStable) {
        tombolHoldStartMs        = now;
        tombolEmergencyStopFired = false;
        if (remStable) {
          // Emergency Override Pemilik saat HP habis baterai di jalan:
          // Wajib menepi & tarik rem tangan + injak rem kaki + tekan tombol Push Start 5x dalam 5 dtk saat Tahap 1 (HIJACK_WARN)
          if (hijackStage == HIJACK_WARN && handbrakeStable) {
            if (hijackOverrideClicks == 0 || elapsedSince(now, hijackOverrideFirstMs) > HIJACK_OVERRIDE_WINDOW_MS) {
              hijackOverrideClicks  = 1;
              hijackOverrideFirstMs = now;
            } else {
              hijackOverrideClicks++;
            }
            if (hijackOverrideClicks >= 5) {
              hijackDismissedThisTrip = true;
              resetAntiBegalState(true);
              bip(2, 80, 80, true);
              SARAMA_LOGLN(F("[ANTI-BEGAL] Dibatalkan via Emergency Override (Rem Tangan + Rem Kaki + 5x Push Start)."));
              broadcastStatusAll();
            }
          } else if (hijackStage == HIJACK_WARN || hijackStage == HIJACK_SIREN) {
            // Abaikan klik override saat mobil masih melaju / sudah masuk tahap sirine penuh
            SARAMA_LOGLN(F("[ANTI-BEGAL] Override ditolak: wajib menepi & aktifkan rem tangan saat Tahap 1."));
          } else if (!mesinHidup && startState == START_IDLE) {
            aksiStartMesin(false);
          } else if (handbrakeStable) {
            tombolEmergencyStopFired = true;
            aksiMatikanMesin(true);
          } else {
            SARAMA_LOGLN(F("[SAFETY] Klik 1x diabaikan saat rem tangan turun -> tahan tombol 2 dtk untuk Emergency Stop."));
          }
        } else {
          if (!mesinHidup && startState == START_IDLE) {
            countPushNonRem++;
            if (countPushNonRem == 1 && !acHidup) {
              aksiAcOn();
            } else if (countPushNonRem == 2 && !kontakHidup) {
              aksiKontakOn();
            } else if (countPushNonRem >= 3) {
              aksiMatikanMesin(false);
            }
          }
        }
      } else {
        tombolHoldStartMs        = 0;
        tombolEmergencyStopFired = false;
      }
    }
    // Emergency Engine Stop saat melaju (rem tangan turun): tahan tombol Push Start >= 2 detik
    if (tombolStable && !tombolEmergencyStopFired && (mesinHidup || startState != START_IDLE) &&
        tombolHoldStartMs != 0 && elapsedSince(now, tombolHoldStartMs) >= PUSH_EMERGENCY_STOP_HOLD_MS) {
      tombolEmergencyStopFired = true;
      SARAMA_LOGLN(F("[SAFETY] Tombol Push Start ditahan 2 dtk -> Emergency Engine Stop!"));
      aksiMatikanMesin(false);
    }
  } else {
    tombolHoldStartMs        = 0;
    tombolEmergencyStopFired = false;
  }

  // 3. Sensor Pintu (U5 PC817C, GPIO4 Active-LOW) & Sensor Getar SW-420 (GPIO6 HIGH)
  static unsigned long vibStartMs = 0;
  static unsigned long doorStartMs = 0;
  static unsigned long remoteDoorStartMs = 0;
  static unsigned long driveDoorStartMs = 0;
  bool pintuBuka  = (digitalRead(PIN_SENSOR) == LOW);
  bool getarAktif = (digitalRead(PIN_VIB) == HIGH);

  // OEM Auto-Relock 45 detik: batal segera jika pintu dibuka, kontak/mesin/AC/starter/SetupAP/RF/OTA/Bengkel aktif
  if (carAutoRelockArmed) {
    if (pintuTerkunci || pintuBuka || kontakHidup || mesinHidup || acHidup || startState != START_IDLE ||
        bengkelModeActive || inSetupApMode || rfLearnSlot != RF_LEARN_NONE || otaUpdateAuth || otaUploadSeen) {
      carAutoRelockArmed     = false;
      carAutoRelockStartedMs = 0;
    } else if (elapsedSince(now, carAutoRelockStartedMs) >= CAR_AUTO_RELOCK_IDLE_MS) {
      carAutoRelockArmed     = false;
      carAutoRelockStartedMs = 0;
      setModeAman(true);
      aksiKunciPintu();
      SARAMA_LOGLN(F("[OEM RE-ARM] 45 dtk setelah Unlock tanpa buka pintu/kontak -> Auto-Relock & Mode Aman aktif!"));
    }
  }

  // Anti-Hijack OEM: Pintu dibuka paksa saat Remote Start (mesin hidup, pintu masih terkunci)
  if (pintuTerkunci && remoteStartActive && !bengkelModeActive) {
    if (pintuBuka) {
      if (remoteDoorStartMs == 0) remoteDoorStartMs = now;
      else if (elapsedSince(now, remoteDoorStartMs) >= DEBOUNCE_INPUT_MS) {
        remoteDoorStartMs = 0;
        SARAMA_LOGLN(F("[ANTI-HIJACK] Pintu dibuka paksa saat Remote Start -> matikan mesin & bunyikan alarm!"));
        aksiMatikanMesin(false);
        triggerAlarmPintu(now, false);
        return;
      }
    } else {
      remoteDoorStartMs = 0;
    }
  } else {
    remoteDoorStartMs = 0;
  }

  // 4. Anti-Begal (Anti-Carjacking) Bertahap OEM:
  //    Hanya terpicu jika: mesin hidup + pintu dibuka-tutup + BLE/WS pemilik menghilang (bukan Mode Bengkel)
  if (antiBegalAktif && mesinHidup && !remoteStartActive && !bengkelModeActive && !cfg.modeAman && !hijackDismissedThisTrip) {
    const bool ownerPresent = (bleClientConnected && bleClientAuthed) || hasAuthenticatedWsClient();
    if (pintuBuka) {
      if (driveDoorStartMs == 0) driveDoorStartMs = now;
      else if (elapsedSince(now, driveDoorStartMs) >= DEBOUNCE_INPUT_MS) {
        hijackDoorOpenedDuringDrive = true;
      }
    } else {
      driveDoorStartMs = 0;
    }

    if (ownerPresent) {
      if (hijackStage != HIJACK_IDLE) {
        SARAMA_LOGLN(F("[ANTI-BEGAL] HP pemilik terdeteksi kembali -> Anti-Begal dibatalkan."));
        resetAntiBegalState(true);
        broadcastStatusAll();
      } else if (!pintuBuka && hijackDoorOpenedDuringDrive) {
        hijackDoorOpenedDuringDrive = false;
      }
    } else if (hijackDoorOpenedDuringDrive) {
      if (hijackStage == HIJACK_IDLE && !pintuBuka) {
        hijackStage          = HIJACK_WARN;
        hijackStartedMs      = now;
        hijackLastWarnBeepMs = now;
        bip(2, 100, 100, true);
        SARAMA_LOGLN(F("[ANTI-BEGAL] Tahap 1 (0-30 dtk): Pintu buka-tutup tanpa HP pemilik -> peringatan kabin!"));
        broadcastStatusAll();
      } else if (hijackStage == HIJACK_WARN) {
        if (elapsedSince(now, hijackLastWarnBeepMs) >= 5000UL) {
          hijackLastWarnBeepMs = now;
          bip(1, 90, 0, true);
        }
        if (elapsedSince(now, hijackStartedMs) >= HIJACK_WARN_MS) {
          hijackStage = HIJACK_SIREN;
          buzTimer    = now;
          seinTimer   = now;
          SARAMA_LOGLN(F("[ANTI-BEGAL] Tahap 2 (30-60 dtk): Sirine & Hazard penuh aktif!"));
          broadcastStatusAll();
        }
      } else if (hijackStage == HIJACK_SIREN) {
        if (elapsedSince(now, hijackStartedMs) >= HIJACK_SIREN_MS) {
          hijackStage = HIJACK_WAIT_BRAKE;
          SARAMA_LOGLN(F("[ANTI-BEGAL] Tahap 3 (>60 dtk): Menunggu pedal rem diinjak untuk cut-off aman!"));
          broadcastStatusAll();
        }
      } else if (hijackStage == HIJACK_WAIT_BRAKE) {
        if (remStable || elapsedSince(now, hijackStartedMs) >= HIJACK_FORCE_CUTOFF_MS) {
          SARAMA_LOGLN(F("[ANTI-BEGAL] Cut-Off Aman dieksekusi -> mesin mati, Immobilizer dikunci permanen!"));
          aksiMatikanMesin(false);
          setModeAman(true);
          flushConfigNow(); // Simpan Mode Aman segera agar cabut-pasang aki tidak bisa me-reset immobilizer
          triggerAlarmPintu(now, false);
          return;
        }
      }
    }
  } else {
    driveDoorStartMs = 0;
    if (hijackStage != HIJACK_IDLE) {
      resetAntiBegalState(true);
    }
  }

  if ((pintuTerkunci || cfg.modeAman) && !mesinHidup && !alarmPintuAktif && !bengkelModeActive) {
    if (pintuBuka) {
      vibStartMs = 0;
      if (doorStartMs == 0) doorStartMs = now;
      else if (elapsedSince(now, doorStartMs) >= DEBOUNCE_INPUT_MS) {
        doorStartMs = 0;
        triggerAlarmPintu(now, false);
      }
    } else if (getarAktif && alarmVibCycleCount < ALARM_VIB_MAX_CYCLES) {
      doorStartMs = 0;
      const unsigned long vibHoldMs = (vibSensitivityLevel == 1) ? 160UL : ((vibSensitivityLevel == 3) ? 25UL : 60UL);
      if (vibStartMs == 0) vibStartMs = now;
      else if (elapsedSince(now, vibStartMs) >= vibHoldMs) {
        vibStartMs = 0;
        triggerAlarmPintu(now, true);
      }
    } else {
      doorStartMs = 0;
      vibStartMs = 0;
    }
  } else {
    doorStartMs = 0;
    vibStartMs = 0;
  }
}

void prosesRemoteRF(unsigned long now) {
  if (rfMesinLastPkt != 0 && elapsedSince(now, rfMesinLastPkt) > RF_PACKET_GAP_MS) {
    rfMesinHoldStart = 0;
    rfMesinLastPkt   = 0;
    rfMesinFired     = false;
  }

  if (rfLearnSlot != RF_LEARN_NONE && elapsedSince(now, rfLearnStartMs) >= RF_LEARN_TIMEOUT_MS) {
    rfLearnSlot = RF_LEARN_NONE;
  }

  if (!mySwitch.available()) return;
  unsigned long val = mySwitch.getReceivedValue();
  mySwitch.resetAvailable();
  if (val == 0) return;

  if (rfLearnSlot != RF_LEARN_NONE) {
    if (val == lastRfCode && elapsedSince(now, lastRfMs) < 400UL) return;
    lastRfCode = val;
    lastRfMs   = now;
    uint32_t learned = (uint32_t)val;
    if (rfLearnSlot != RF_LEARN_KUNCI && cfg.rfKunci    == learned) cfg.rfKunci    = 0;
    if (rfLearnSlot != RF_LEARN_BUKA  && cfg.rfBuka     == learned) cfg.rfBuka     = 0;
    if (rfLearnSlot != RF_LEARN_MESIN && cfg.rfMesin    == learned) cfg.rfMesin    = 0;
    if (rfLearnSlot != RF_LEARN_AMAN  && cfg.rfModeAman == learned) cfg.rfModeAman = 0;
    if (rfLearnSlot == RF_LEARN_KUNCI) cfg.rfKunci    = learned;
    if (rfLearnSlot == RF_LEARN_BUKA)  cfg.rfBuka     = learned;
    if (rfLearnSlot == RF_LEARN_MESIN) cfg.rfMesin    = learned;
    if (rfLearnSlot == RF_LEARN_AMAN)  cfg.rfModeAman = learned;
    rfLearnSlot = RF_LEARN_NONE;
    saveConfig();
    flushConfigNow();
    bip(2, 120, 120, true);
    kedipSein(2);
    broadcastStatusAll();
    return;
  }

  if (!cfg.remoteRFAktif) return;

  // Anti-replay: RF 433MHz static code hanya boleh unlock/start jika BLE terautentikasi
  // terhubung dekat, ATAU opsi runtime rfAllowNoPhone diaktifkan pemilik di aplikasi,
  // ATAU flag RF_STATIC_ALLOW_UNLOCK_START diaktifkan secara eksplisit.
  const bool rfSensitiveAllowed = RF_STATIC_ALLOW_UNLOCK_START || rfAllowNoPhone || (bleClientConnected && bleClientAuthed);

  if (cfg.rfMesin != 0 && val == cfg.rfMesin) {
    if (rfMesinLastPkt == 0) {
      rfMesinHoldStart = now;
      rfMesinFired     = false;
    }
    rfMesinLastPkt = now;
    if (!rfMesinFired && elapsedSince(now, rfMesinHoldStart) >= RF_HOLD_START_MS) {
      rfMesinFired = true;
      lastRfCode = val;
      lastRfMs   = now;
      if (mesinHidup || kontakHidup) {
        aksiMatikanMesin(false);
      } else if (rfSensitiveAllowed) {
        setModeAman(false);
        aksiStartMesin(true);
      } else {
        SARAMA_LOGLN(F("[RF] Remote Start ditolak (anti-replay: hubungkan BLE terautentikasi)."));
      }
    }
    return;
  }

  if (val == lastRfCode && elapsedSince(now, lastRfMs) < 700UL) return;
  lastRfCode = val;
  lastRfMs   = now;

  if (cfg.rfKunci != 0 && val == cfg.rfKunci) {
    setModeAman(true);
    aksiKunciPintu();
  } else if (cfg.rfBuka != 0 && val == cfg.rfBuka) {
    if (rfSensitiveAllowed) {
      setModeAman(false);
      aksiBukaPintu();
    } else {
      SARAMA_LOGLN(F("[RF] Unlock ditolak (anti-replay: hubungkan BLE terautentikasi)."));
    }
  } else if (cfg.rfModeAman != 0 && val == cfg.rfModeAman) {
    if (!cfg.modeAman) {
      setModeAman(true);
      bip(3, 120, 120);
      kedipSein(3);
      broadcastStatusAll();
    } else if (rfSensitiveAllowed) {
      setModeAman(false);
      bip(2, 120, 120);
      kedipSein(2);
      broadcastStatusAll();
    } else {
      SARAMA_LOGLN(F("[RF] Nonaktifkan Mode Aman ditolak (anti-replay: butuh BLE terautentikasi)."));
    }
  }
}

void prosesProximityWiFi() {
  static unsigned long lastWifiProxMs = 0;
  static uint8_t wifiNearTicks = 0;
  static uint8_t wifiAwayTicks = 0;
  if (!cfg.modeProximity || (bleClientConnected && bleClientAuthed) || wifiCutoffByLowBatt || WiFi.status() != WL_CONNECTED ||
      kontakHidup || mesinHidup || startState != START_IDLE || bengkelModeActive) {
    wifiNearTicks = 0;
    wifiAwayTicks = 0;
    return;
  }
  unsigned long now = millis();
  if (elapsedSince(now, lastWifiProxMs) < 1000UL) return;
  lastWifiProxMs = now;
  int rssi = WiFi.RSSI();
  if (rssi >= 0 || rssi <= -120) {
    wifiNearTicks = 0;
    wifiAwayTicks = 0;
    return;
  }
  if (siapBukaProximity && rssi >= cfg.rssiBuka && hasAuthenticatedWsClient()) {
    wifiAwayTicks = 0;
    if (++wifiNearTicks >= 2) {
      wifiNearTicks = 0;
      setModeAman(false);
      aksiBukaPintu();
    }
  } else if (siapKunciProximity && rssi <= cfg.rssiKunci) {
    wifiNearTicks = 0;
    if (++wifiAwayTicks >= 3) {
      wifiAwayTicks = 0;
      setModeAman(true);
      aksiKunciPintu();
    }
  } else {
    wifiNearTicks = 0;
    wifiAwayTicks = 0;
  }
}
