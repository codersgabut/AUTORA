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
      triggerAlarmPintu(now, false, "tamper_ig1");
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
          setCarLastAlarmReason("anti_hijack");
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
          // Wajib menepi & tarik rem tangan + injak rem kaki + tekan tombol Push Start 5x dalam 5 dtk di tahap aktif mana pun sebelum mesin dimatikan
          if ((hijackStage == HIJACK_WARN || hijackStage == HIJACK_SIREN || hijackStage == HIJACK_WAIT_BRAKE) && handbrakeStable) {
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
          } else if (hijackStage == HIJACK_WARN || hijackStage == HIJACK_SIREN || hijackStage == HIJACK_WAIT_BRAKE) {
            // Abaikan klik override saat mobil belum berhenti / rem tangan belum ditarik
            SARAMA_LOGLN(F("[ANTI-BEGAL] Override ditolak: wajib menepi & aktifkan rem tangan sebelum mesin dimatikan."));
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
    tombolEmergencyStopFired = false;

    // PIN Darurat Hybrid Mobil saat Mode Aman:
    // - Masuk mode PIN: injak rem + tahan Push Start 3 dtk
    // - Ketuk 4 digit (1..5): kaki boleh lepas rem, cukup ketuk tombol Push Start (jeda 1.4 dtk antar digit)
    if (emergencyPinEnabled && !kontakHidup && !mesinHidup && startState == START_IDLE) {
      int adcTombol = analogRead(PIN_TOMBOL);
      bool rawTombol = tombolLastRaw ? (adcTombol < 2400) : (adcTombol < 1400);
      if (rawTombol != tombolLastRaw) {
        tombolLastRaw = rawTombol;
        tombolChangedMs = now;
      }
      if (elapsedSince(now, tombolChangedMs) >= DEBOUNCE_INPUT_MS && rawTombol != tombolStable) {
        tombolStable = rawTombol;
        if (!emergPinEntryActive) {
          if (tombolStable && remStable) {
            tombolHoldStartMs = now;
          } else {
            tombolHoldStartMs = 0;
          }
        } else {
          if (tombolStable) {
            if (!emergPinWaitEnterRelease && emergPinCurrentClicks < 5) {
              emergPinCurrentClicks++;
              emergPinLastActivityMs = now;
              bip(1, 55, 0, true);
            }
          } else {
            if (emergPinWaitEnterRelease) {
              emergPinWaitEnterRelease = false;
              emergPinLastActivityMs = now;
            } else if (emergPinCurrentClicks > 0) {
              emergPinLastReleaseMs = now;
              emergPinLastActivityMs = now;
            }
          }
        }
      }

      if (!emergPinEntryActive) {
        if (tombolStable && remStable && tombolHoldStartMs != 0 &&
            elapsedSince(now, tombolHoldStartMs) >= EMERG_PIN_HOLD_ENTER_MS) {
          tombolHoldStartMs = 0;
          if (emergPinLockedUntilMs != 0 && (long)(now - emergPinLockedUntilMs) < 0) {
            bip(3, 120, 80, true);
            SARAMA_LOGLN(F("[PIN DARURAT] Terkunci sementara 60 dtk karena 3x salah."));
          } else {
            if (emergPinLockedUntilMs != 0) {
              emergPinLockedUntilMs = 0;
              emergPinFailCount = 0;
            }
            // Diamkan sirine & hazard sesaat agar konfirmasi beep digit terdengar jelas
            disarmCarBuzCutoff();
            alarmPintuAktif = false;
            alarmPintuStartedMs = 0;
            sirineManualAktif = false;
            buzSisaBip = 0;
            buzSedangNyala = false;
            setRelayPin(PIN_BUZZER, false);
            if (!hazardAktif) {
              seinSisaKedip = 0;
              seinSedangNyala = false;
              setRelayPin(PIN_SEIN, false);
            }
            emergPinEntryActive = true;
            emergPinWaitEnterRelease = true;
            emergPinDigitIdx = 0;
            emergPinCurrentClicks = 0;
            emergPinLastActivityMs = now;
            emergPinLastReleaseMs = 0;
            bip(1, 280, 0, true);
            SARAMA_LOGLN(F("[PIN DARURAT] Mode input PIN aktif — lepas rem & ketuk 4 digit (1..5)."));
          }
        }
      } else {
        if (!emergPinWaitEnterRelease && !tombolStable && emergPinCurrentClicks > 0 &&
            emergPinLastReleaseMs != 0 && elapsedSince(now, emergPinLastReleaseMs) >= EMERG_PIN_DIGIT_GAP_MS) {
          emergPinEntered[emergPinDigitIdx] = emergPinCurrentClicks;
          emergPinDigitIdx++;
          emergPinCurrentClicks = 0;
          emergPinLastReleaseMs = 0;
          emergPinLastActivityMs = now;
          if (emergPinDigitIdx < 4) {
            bip(2, 60, 60, true);
          } else {
            emergPinEntryActive = false;
            emergPinWaitEnterRelease = false;
            emergPinDigitIdx = 0;
            uint8_t diff = 0;
            for (uint8_t i = 0; i < 4; i++) {
              diff |= (uint8_t)(emergPinEntered[i] ^ emergencyPin[i]);
            }
            memset(emergPinEntered, 0, sizeof(emergPinEntered));
            if (diff == 0) {
              emergPinFailCount = 0;
              emergPinLockedUntilMs = 0;
              emergencyPinTripActive = true;
              setModeAman(false);
              aksiBukaPintu();
              bip(2, 120, 90, true);
              SARAMA_LOGLN(F("[PIN DARURAT] PIN cocok! Mode Aman terbuka untuk 1x perjalanan pulang."));
            } else {
              emergPinFailCount++;
              if (emergPinFailCount >= EMERG_PIN_MAX_FAILS) {
                emergPinLockedUntilMs = now + EMERG_PIN_LOCKOUT_MS;
                emergPinFailCount = 0;
                bip(4, 150, 90, true);
                SARAMA_LOGLN(F("[PIN DARURAT] 3x salah -> input dikunci 60 dtk."));
              } else {
                bip(3, 120, 80, true);
                SARAMA_LOGLN(F("[PIN DARURAT] PIN salah!"));
              }
            }
          }
        } else if (elapsedSince(now, emergPinLastActivityMs) >= EMERG_PIN_TIMEOUT_MS) {
          emergPinEntryActive = false;
          emergPinWaitEnterRelease = false;
          emergPinDigitIdx = 0;
          emergPinCurrentClicks = 0;
          bip(2, 140, 80, true);
          SARAMA_LOGLN(F("[PIN DARURAT] Timeout 25 dtk -> dibatalkan."));
        }
      }
    } else {
      tombolHoldStartMs = 0;
      emergPinEntryActive = false;
      emergPinWaitEnterRelease = false;
      emergPinDigitIdx = 0;
      emergPinCurrentClicks = 0;
    }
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
        triggerAlarmPintu(now, false, "anti_hijack");
        return;
      }
    } else {
      remoteDoorStartMs = 0;
    }
  } else {
    remoteDoorStartMs = 0;
  }

  // Re-arm otomatis setelah perjalanan PIN Darurat selesai: tunggu pengemudi buka-tutup pintu (atau 60 dtk)
  if (emergPinRearmAfterExit) {
    if (kontakHidup || mesinHidup || startState != START_IDLE || bengkelModeActive || cfg.modeAman) {
      emergPinRearmAfterExit = false;
      emergPinRearmDoorSeen  = false;
      emergPinRearmSinceMs   = 0;
    } else if (pintuBuka) {
      emergPinRearmDoorSeen = true;
      emergPinRearmSinceMs  = now;
    } else if ((emergPinRearmDoorSeen && elapsedSince(now, emergPinRearmSinceMs) >= 4000UL) ||
               elapsedSince(now, emergPinRearmSinceMs) >= 60000UL) {
      emergPinRearmAfterExit = false;
      emergPinRearmDoorSeen  = false;
      emergPinRearmSinceMs   = 0;
      setModeAman(true);
      aksiKunciPintu();
      SARAMA_LOGLN(F("[PIN DARURAT] Pengemudi selesai keluar -> Mode Aman & kunci pintu aktif kembali."));
    }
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
          hijackStopHoldStartMs = 0;
          SARAMA_LOGLN(F("[ANTI-BEGAL] Tahap 3 (>60 dtk): Menunggu mobil berhenti (rem ditahan >= 3 dtk atau rem tangan ditarik) tanpa cut-off paksa saat melaju."));
          broadcastStatusAll();
        }
      } else if (hijackStage == HIJACK_WAIT_BRAKE) {
        if (hijackOverrideClicks > 0 && elapsedSince(now, hijackOverrideFirstMs) > HIJACK_OVERRIDE_WINDOW_MS) {
          hijackOverrideClicks  = 0;
          hijackOverrideFirstMs = 0;
        }
        const bool overrideInProgress = (hijackOverrideClicks > 0);
        const bool stopSignal = (remStable || handbrakeStable);
        if (stopSignal && !overrideInProgress) {
          if (hijackStopHoldStartMs == 0) {
            hijackStopHoldStartMs = now;
          } else if (elapsedSince(now, hijackStopHoldStartMs) >= HIJACK_STOP_HOLD_MS) {
            SARAMA_LOGLN(F("[ANTI-BEGAL] Mobil berhenti -> Cut-Off Aman dieksekusi, mesin mati & Immobilizer dikunci permanen!"));
            aksiMatikanMesin(false);
            setModeAman(true);
            flushConfigNow(); // Simpan Mode Aman segera agar cabut-pasang aki tidak bisa me-reset immobilizer
            triggerAlarmPintu(now, false, "anti_begal");
            return;
          }
        } else {
          hijackStopHoldStartMs = 0;
        }
      }
    }
  } else {
    driveDoorStartMs = 0;
    if (hijackStage != HIJACK_IDLE) {
      resetAntiBegalState(true);
    }
  }

  // Anti-echo relay/sirine: hindari bunyi bip/sein/central lock memicu sensor getar SW-420
  bool audioOrRelayBusy = buzSedangNyala || seinSedangNyala || sirineManualAktif ||
                          alarmPintuAktif || (pinPulsaAktif != 255);
  if (audioOrRelayBusy) {
    vibLastAudioOrRelayMs = now;
  }
  bool inAudioQuiet = audioOrRelayBusy ||
                      (vibLastAudioOrRelayMs != 0 && elapsedSince(now, vibLastAudioOrRelayMs) < VIBRATION_POST_QUIET_MS);

  // Reset batas siklus alarm getar setelah 30 menit tenang
  if (alarmVibCycleCount > 0 && vibLastFullAlarmMs != 0 &&
      elapsedSince(now, vibLastFullAlarmMs) >= VIBRATION_CYCLE_RESET_MS) {
    alarmVibCycleCount = 0;
    vibWarnAwayAtMs    = 0;
    vibLastFullAlarmMs = 0;
    SARAMA_LOGLN(F("[ALARM] 30 menit tenang -> hitungan siklus sensor getar direset."));
  }

  if ((pintuTerkunci || cfg.modeAman) && !mesinHidup && !alarmPintuAktif && !bengkelModeActive && !emergPinEntryActive) {
    if (pintuBuka) {
      // Pintu dibuka paksa SELALU langsung memicu sirine penuh (tanpa warn-away / tanpa quiet period)
      vibStartMs = 0;
      if (doorStartMs == 0) doorStartMs = now;
      else if (elapsedSince(now, doorStartMs) >= DEBOUNCE_INPUT_MS) {
        doorStartMs = 0;
        triggerAlarmPintu(now, false, "door");
      }
    } else if (getarAktif && !inAudioQuiet && alarmVibCycleCount < ALARM_VIB_MAX_CYCLES) {
      doorStartMs = 0;
      const unsigned long vibHoldMs = (vibSensitivityLevel == 1) ? 160UL : ((vibSensitivityLevel == 3) ? 25UL : 60UL);
      if (vibStartMs == 0) vibStartMs = now;
      else if (elapsedSince(now, vibStartMs) >= vibHoldMs) {
        vibStartMs = 0;
        const bool isFollowUpHit = (vibWarnAwayAtMs != 0) &&
                                   (elapsedSince(now, vibWarnAwayAtMs) <= VIBRATION_WARNAWAY_WINDOW_MS);
        if (isFollowUpHit) {
          vibWarnAwayAtMs    = 0;
          vibLastFullAlarmMs = now;
          SARAMA_LOGLN(F("[ALARM] Getaran ke-2 dalam 10 dtk -> sirine penuh aktif!"));
          triggerAlarmPintu(now, true, "vibration");
        } else {
          vibWarnAwayAtMs       = now;
          vibLastAudioOrRelayMs = now;
          bip(2, 90, 90, true);
          kedipSein(2);
          SARAMA_LOGLN(F("[ALARM] Getaran ke-1 -> peringatan singkat (warn-away)."));
        }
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
    // Jika tekan sebelumnya sudah memicu aksi tahan atau ditahan >1.1 dtk (bukan klik cepat), reset urutan kombinasi WiFi
    if (rfMesinFired || (rfMesinHoldStart != 0 && elapsedSince(now, rfMesinHoldStart) > 1100UL)) {
      rfMesinSeqCount  = 0;
      rfMesinLastSeqMs = 0;
    }
    rfMesinHoldStart = 0;
    rfMesinLastPkt   = 0;
    rfMesinFired     = false;
  }
  if (rfMesinSeqCount > 0 && rfMesinLastSeqMs != 0 && elapsedSince(now, rfMesinLastSeqMs) > RF_WIFI_RESET_SEQ_GAP_MS) {
    rfMesinSeqCount  = 0;
    rfMesinLastSeqMs = 0;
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
      if (rfMesinSeqCount > 0 && rfMesinLastSeqMs != 0 && elapsedSince(now, rfMesinLastSeqMs) > RF_WIFI_RESET_SEQ_GAP_MS) {
        rfMesinSeqCount = 0;
      }
      rfMesinSeqCount++;
      rfMesinHoldStart = now;
      rfMesinLastSeqMs = now;
      rfMesinFired     = false;
      if (rfMesinSeqCount >= 2) {
        SARAMA_LOG(F("[RF] Kombinasi cepat Tombol Mesin ke-"));
        SARAMA_LOGLN(rfMesinSeqCount);
      }
    }
    rfMesinLastPkt = now;
    if (!rfMesinFired && elapsedSince(now, rfMesinHoldStart) >= RF_HOLD_START_MS) {
      rfMesinFired         = true;
      uint8_t completedSeq = rfMesinSeqCount;
      rfMesinSeqCount      = 0;
      rfMesinLastSeqMs     = 0;
      lastRfCode           = val;
      lastRfMs             = now;
      if (completedSeq >= 4) {
        if (!cfg.modeAman && !kontakHidup && !mesinHidup && startState == START_IDLE && !inSetupApMode) {
          SARAMA_LOGLN(F("[RF] Tombol Mesin (3x klik cepat + tahan 2 dtk) -> Buka Mode Setup AP!"));
          enterCarSetupApMode(true);
        } else {
          SARAMA_LOGLN(F("[RF] Buka Setup AP via RF ditolak: pastikan Mode Normal & kontak/mesin OFF."));
        }
      } else if (completedSeq == 1) {
        if (mesinHidup || kontakHidup) {
          aksiMatikanMesin(false);
        } else if (rfSensitiveAllowed) {
          setModeAman(false);
          aksiStartMesin(true);
        } else {
          SARAMA_LOGLN(F("[RF] Remote Start ditolak (anti-replay: hubungkan BLE terautentikasi)."));
        }
      }
    }
    return;
  }

  rfMesinSeqCount  = 0;
  rfMesinLastSeqMs = 0;
  if (val == lastRfCode && elapsedSince(now, lastRfMs) < 700UL) return;
  lastRfCode = val;
  lastRfMs   = now;

  if (cfg.rfKunci != 0 && val == cfg.rfKunci) {
    // Keselamatan: saat mesin/kontak hidup, hanya kunci pintu tanpa memutus IMMO_CUT di jalan!
    if (!kontakHidup && !mesinHidup && startState == START_IDLE) {
      setModeAman(true);
    } else {
      SARAMA_LOGLN(F("[RF] Kunci pintu saat mesin hidup -> Mode Aman/IMMO_CUT ditahan demi keselamatan."));
    }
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
      if (kontakHidup || mesinHidup || startState != START_IDLE) {
        bip(2, 60, 60, true);
        SARAMA_LOGLN(F("[RF] Mode Aman ditolak saat kontak/mesin hidup agar IMMO_CUT tidak memutus mesin di jalan."));
      } else {
        setModeAman(true);
        bip(3, 120, 120);
        kedipSein(3);
        broadcastStatusAll();
      }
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
  } else if (siapKunciProximity && rssi <= cfg.rssiKunci && hasAuthenticatedWsClient()) {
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
