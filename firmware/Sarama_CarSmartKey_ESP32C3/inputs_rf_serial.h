#pragma once
#include <Arduino.h>
#include <WiFi.h>
#include "config.h"
#include "crypto_auth.h"
#include "state_globals.h"
#include "car_storage.h"
#include "car_actions.h"

// Sensor SW-420 mengeluarkan pulsa pendek yang terputus-putus saat mobil terbentur, bukan sinyal yang menyala terus.
// Interrupt menghitung pulsanya supaya tidak ada yang terlewat saat loop sibuk mengurus Wi-Fi/Bluetooth.
static volatile uint32_t vibRiseUs = 0;
static volatile uint8_t  vibPulses = 0;
static void IRAM_ATTR vibEdgeIsr() {
  const uint32_t t = micros();
  if (digitalRead(PIN_VIB) == HIGH) {
    vibRiseUs = (t == 0) ? 1 : t;
  } else {
    if (vibRiseUs != 0 && (uint32_t)(t - vibRiseUs) >= VIBRATION_MIN_PULSE_US && vibPulses < 255) vibPulses = vibPulses + 1;
    vibRiseUs = 0;
  }
}

// true = satu benturan nyata. Kepekaan: Rendah 3, Normal 2, Tinggi 1 sentakan dalam 0,9 detik, atau guncangan yang menetap.
static bool getarTerdeteksi(unsigned long now, bool pantau, bool levelAktif) {
  static bool          siaga = false;
  static uint8_t       jumlah = 0;
  static unsigned long diamSejakMs = 0, guncangSejakMs = 0, jendelaMs = 0;
  noInterrupts();
  const uint8_t baru = vibPulses;
  vibPulses = 0;
  interrupts();
  if (!pantau) {
    siaga = false;
    diamSejakMs = 0;
    return false;
  }
  if (!siaga) {
    if (levelAktif) diamSejakMs = 0;
    else if (diamSejakMs == 0) diamSejakMs = (now == 0) ? 1 : now;
    else if (elapsedSince(now, diamSejakMs) >= VIBRATION_IDLE_SETTLE_MS) {
      siaga = true;
      jumlah = 0;
      guncangSejakMs = 0;
    }
    return false;
  }
  if (jumlah != 0 && elapsedSince(now, jendelaMs) > VIBRATION_PULSE_WINDOW_MS) jumlah = 0;
  if (baru != 0) {
    if (jumlah == 0) jendelaMs = now;
    jumlah = (baru >= 100 || jumlah >= 100) ? 100 : (uint8_t)(jumlah + baru);
  }
  if (!levelAktif) guncangSejakMs = 0;
  else if (guncangSejakMs == 0) guncangSejakMs = (now == 0) ? 1 : now;
  const uint8_t       perluPulsa = (vibSensitivityLevel == 1) ? 3 : ((vibSensitivityLevel == 3) ? 1 : 2);
  const unsigned long perluMs    = (vibSensitivityLevel == 1) ? 220UL : ((vibSensitivityLevel == 3) ? 60UL : 120UL);
  if (jumlah < perluPulsa && !(guncangSejakMs != 0 && elapsedSince(now, guncangSejakMs) >= perluMs)) return false;
  siaga = false;
  diamSejakMs = 0;
  return true;
}

// Rem diinjak atau rem tangan dilepas pada mobil yang dihidupkan dari luar: ada yang mulai mengemudi. Sah bila HP pemilik ada, kunci
// dibuka dengan sah, atau mobil dihidupkan oleh remote yang berhak. Selain itu pasti pembobol: mesin dimatikan selagi mobil masih diam.
// false = ditolak. Pintu yang dibuka paksa ditangani terpisah, jadi remote tidak perlu ditekan lagi setelah masuk.
static bool pengemudiMengambilAlih(unsigned long now) {
  if (!remoteStartActive || !(kontakHidup || startState != START_IDLE)) return true;
  if ((bleClientConnected && bleClientAuthed) || hasAuthenticatedWsClient() || carStartAuthorized(now)) {
    remoteStartActive    = false;
    remoteStartEndAtMs   = 0;
    amanSebelumStartLuar = false;
    driveAuthorized      = true;
    bip(1, 90, 0);
    SARAMA_LOGLN(F("[JALAN] Pengemudi mengambil alih -> mode berkendara."));
    broadcastStatusAll();
    return true;
  }
  SARAMA_LOGLN(F("[ANTI-HIJACK] Mobil dipakai tanpa HP, tanpa buka kunci, dan tanpa remote -> matikan mesin & kunci!"));
  setCarLastAlarmReason("anti_hijack");
  aksiMatikanMesin(false);
  setModeAman(true);
  aksiKunciPintu();
  bip(10, 140, 140, true);
  return false;
}

static unsigned long remTanganDitarikMs = 0;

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
      phoneClearAll();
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
    remTanganDitarikMs = !handbrakeStable ? 0 : (now == 0 ? 1 : now);
    broadcastStatusAll();
    if (!handbrakeStable && startState != START_WAIT_ECU && !pengemudiMengambilAlih(now)) return; // Mobil manual bisa berangkat tanpa menginjak rem
  }

  // Opsional: rem tangan ditarik selagi mesin hidup = kunci yang dipasang dari dalam dibuka (seperti posisi P pada matik)
  if (remTanganDitarikMs != 0 && elapsedSince(now, remTanganDitarikMs) >= REM_TANGAN_BUKA_HOLD_MS) {
    remTanganDitarikMs = 0;
    if (bukaRemTanganAktif && mesinMungkinHidup() && startState == START_IDLE && pintuTerkunci && bukaSaatMatiPerlu &&
        !remoteStartActive && !cfg.modeAman && !bengkelModeActive && hijackStage == HIJACK_IDLE) {
      aksiBukaPintu();
      bip(1, 200, 0);
    }
  }

  if (rawIgnSense != ignSenseLastRaw) {
    ignSenseLastRaw = rawIgnSense;
    ignSenseChangedMs = now;
  }
  const unsigned long ignDebounceMs = (originalKeyActive && !rawIgnSense) ? ORIGINAL_KEY_OFF_MS : DEBOUNCE_INPUT_MS;
  if (elapsedSince(now, ignSenseChangedMs) >= ignDebounceMs && rawIgnSense != ignSenseStable) {
    ignSenseStable = rawIgnSense;
    const bool luarModul = !kontakHidup && !mesinHidup && startState == START_IDLE; // IG1 hidup bukan dari relay modul
    if (originalKeyActive && !ignSenseStable) {
      SARAMA_LOGLN(F("[KUNCI ASLI] Kunci diputar OFF -> mesin mati."));
      setStateSource("key");
      aksiMatikanMesin(false);
    } else if (ignSenseStable && luarModul && !cfg.modeAman && carStartAuthorized(now)) {
      acceptOriginalKey(now);
    } else if (ignSenseStable && luarModul && !cfg.modeAman) {
      originalKeyPendingMs = (now == 0) ? 1 : now;
      bip(2, 60, 60, true);
      SARAMA_LOGLN(F("[KUNCI ASLI] HP pemilik belum terdeteksi -> menunggu 10 dtk sebelum alarm."));
      broadcastStatusAll();
    } else if (ignSenseStable && !kontakHidup && !mesinHidup && startState == START_IDLE && !bengkelModeActive) {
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

  if (originalKeyPendingMs != 0) {
    if (!ignSenseStable || cfg.modeAman || kontakHidup || startState != START_IDLE) {
      originalKeyPendingMs = 0;
    } else if (carStartAuthorized(now)) {
      acceptOriginalKey(now);
    } else if (elapsedSince(now, originalKeyPendingMs) >= ORIGINAL_KEY_GRACE_MS) {
      originalKeyPendingMs = 0;
      ignTamperActive = true;
      SARAMA_LOGLN(F("[TAMPER] Kunci/jumper ON tanpa HP pemilik -> alarm & immobilizer terkunci!"));
      setModeAman(true);
      flushConfigNow();
      triggerAlarmPintu(now, false, "tamper_ig1");
    }
  }

  // Mode Aman baru dibuka sementara kunci asli masih ON: wajib diputar OFF lalu ON lagi
  static bool amanSebelumnya = false;
  if (amanSebelumnya && !cfg.modeAman && ignSenseStable && !kontakHidup && !bengkelModeActive) {
    bip(3, 70, 70, true);
    SARAMA_LOGLN(F("[KUNCI ASLI] Kunci masih ON saat dibuka -> putar OFF lalu ON kembali."));
  }
  amanSebelumnya = cfg.modeAman;

  if (rawRem != remLastRaw) {
    remLastRaw = rawRem;
    remChangedMs = now;
  }
  if (elapsedSince(now, remChangedMs) >= DEBOUNCE_INPUT_MS && rawRem != remStable) {
    remStable = rawRem;
    kontakOnSinceMs = kontakHidup ? now : 0; // Pedal rem bergerak = ada pengemudi -> mulai ulang hitungan auto-OFF kontak
    if (remStable) {
      if (!pengemudiMengambilAlih(now)) return;
      if (alarmRemAktif && (cfg.modeAman || pintuTerkunci) && !kontakHidup && !mesinHidup && startState == START_IDLE && !bengkelModeActive) {
        remDiinjakTerkunciMs = (now == 0) ? 1 : now;
      }
      // Pintu belum rapat saat mesin hidup: bunyi sekali, seperti peringatan pintu pabrikan
      if (mesinMungkinHidup() && startState != START_WAIT_ECU && startState != START_CRANKING && startState != START_RETRY_WAIT && digitalRead(PIN_SENSOR) == LOW &&
          !peringatanPintuSudah && !bengkelModeActive && hijackStage == HIJACK_IDLE) {
        peringatanPintuSudah = true;
        bip(3, 60, 60, true);
      }
      // Kunci otomatis: mesin sudah distarter, semua pintu tertutup, pedal rem diinjak. Tidak saat anti-begal berjalan,
      // supaya orang di dalam tidak terkurung.
      if (cfg.autoLockRem && mesinMungkinHidup() && startState != START_WAIT_ECU && startState != START_CRANKING && startState != START_RETRY_WAIT &&
          !pintuTerkunci && digitalRead(PIN_SENSOR) != LOW && !tundaKunciOtomatis && !bengkelModeActive &&
          hijackStage == HIJACK_IDLE && !(bukaRemTanganAktif && handbrakeStable)) {
        remSejakPintu = true; // Ada kaki di pedal: pengemudi di dalam, jadi dibuka lagi saat mesin dimatikan
        aksiKunciPintu();
      }
    }
  }

  // Alarm Rem Parkir: rem diinjak saat mobil terkunci. Ditahan sebentar supaya pemilik yang akan mengetuk PIN Darurat tidak kena alarm.
  if (remDiinjakTerkunciMs != 0) {
    if (!alarmRemAktif || tombolStable || emergPinEntryActive || alarmPintuAktif || kontakHidup || bengkelModeActive || !(cfg.modeAman || pintuTerkunci)) {
      remDiinjakTerkunciMs = 0;
    } else if (elapsedSince(now, remDiinjakTerkunciMs) >= BRAKE_ALARM_DELAY_MS) {
      remDiinjakTerkunciMs = 0;
      alarmRemBunyi = true;
      setCarLastAlarmReason("brake");
      bip(30, 100, 150, true);
      kedipSein(8);
      broadcastStatusAll();
    }
  }
  if (alarmRemBunyi && buzSisaBip <= 0) alarmRemBunyi = false;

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
          if (hijackStage != HIJACK_IDLE) {
            // Tidak ada tombol pembatalan: hanya HP pemilik yang membatalkan. Pemilik dengan HP mati cukup menepi, matikan mesin,
            // lalu masukkan PIN Darurat.
            if (handbrakeStable) {
              tombolEmergencyStopFired = true;
              aksiMatikanMesin(true);
            } else {
              SARAMA_LOGLN(F("[ANTI-BEGAL] Klik diabaikan: menepi & tarik rem tangan untuk mematikan mesin."));
            }
          } else if (!mesinHidup && startState == START_IDLE &&
                     (!engineCrankedThisCycle || handbrakeStable ||
                      elapsedSince(now, lastCrankEndMs) <= CRANK_RETRY_WINDOW_MS)) {
            if (carStartAuthorized(now)) {
              driveAuthorized = true;
              aksiStartMesin(false);
            } else {
              SARAMA_LOGLN(F("[START] Ditolak: HP pemilik tidak terdeteksi di dekat mobil."));
              setStateSource("no_owner");
              bip(3, 60, 60, true);
              broadcastStatusAll();
            }
          } else if (handbrakeStable) {
            tombolEmergencyStopFired = true;
            aksiMatikanMesin(true);
          } else {
            SARAMA_LOGLN(F("[SAFETY] Klik 1x diabaikan saat rem tangan turun -> tahan tombol 2 dtk untuk Emergency Stop."));
          }
        } else {
          // Setelah starter pernah berputar mesin mungkin hidup: tanpa rem, 1x klik hanya berlaku bila rem tangan aktif
          if (!mesinHidup && startState == START_IDLE && (!engineCrankedThisCycle || handbrakeStable)) {
            countPushNonRem++;
            if (countPushNonRem == 1 && !acHidup) {
              aksiAcOn();
            } else if (countPushNonRem == 2 && !kontakHidup) {
              if (carStartAuthorized(now)) {
                driveAuthorized = true;
                aksiKontakOn();
              } else {
                countPushNonRem = 1;
                setStateSource("no_owner");
                bip(3, 60, 60, true);
                broadcastStatusAll();
              }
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
    if (tombolStable && !tombolEmergencyStopFired && (mesinMungkinHidup() || startState != START_IDLE) &&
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
    if (pinEntryEnabled() && !kontakHidup && !mesinHidup && startState == START_IDLE) {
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
            SARAMA_LOGLN(F("[PIN DARURAT] Masih terkunci karena terlalu banyak percobaan salah."));
          } else {
            if (emergPinLockedUntilMs != 0) {
              emergPinLockedUntilMs = 0;
            }
            // Sirine sengaja tetap berbunyi sampai PIN benar, agar mode PIN tidak dipakai maling untuk membungkam alarm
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
            const uint8_t pinOwner = matchEnteredPin(emergPinEntered);
            memset(emergPinEntered, 0, sizeof(emergPinEntered));
            if (pinOwner != 0) {
              setRobberyLock(false);
              clearPinFailures();
              if (pinOwner == 1) phoneOpenRecoveryWindow(now);
              emergencyPinTripActive = true;
              terakhirTanpaHp = true;
              setModeAman(false);
              aksiBukaPintu();
              bip(2, 120, 90, true);
              SARAMA_LOGLN(F("[PIN DARURAT] PIN cocok! Mode Aman terbuka untuk 1x perjalanan pulang."));
            } else {
              if (recordPinFailure(now)) {
                bip(4, 150, 90, true);
                SARAMA_LOGLN(F("[PIN DARURAT] 3x salah -> terkunci (5 mnt, 15 mnt, lalu 1 jam)."));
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
          recordPinFailure(now); // Percobaan yang ditinggalkan tetap dihitung gagal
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
  static unsigned long doorStartMs = 0;
  static unsigned long remoteDoorStartMs = 0;
  static unsigned long driveDoorStartMs = 0;
  bool pintuBuka  = (digitalRead(PIN_SENSOR) == LOW);
  bool getarAktif = (digitalRead(PIN_VIB) == HIGH);

  if (!pintuBuka) peringatanPintuSudah = false;
  if (accTahanSampaiMs != 0) {
    if (kontakHidup || startState != START_IDLE || !acHidup) accTahanSampaiMs = 0;
    else if (pintuBuka || cfg.modeAman || batteryLowActive || !accTahanAktif || (long)(now - accTahanSampaiMs) >= 0) akhiriAccTahan();
  }

  if (!kontakHidup || pintuBuka) remSejakPintu = false;
  else if (remStable && !remoteStartActive) remSejakPintu = true;

  // Hazard Otomatis Saat Pintu Dibuka (Khusus Mobil V4.3, default OFF)
  static unsigned long doorHazardDebounceMs = 0;
  const bool wantDoorHazard = hazardPintuAktif && (kontakHidup || mesinHidup) && !cfg.modeAman && !bengkelModeActive && pintuBuka;
  if (wantDoorHazard) {
    if (!doorHazardBlinking) {
      if (doorHazardDebounceMs == 0) doorHazardDebounceMs = (now == 0) ? 1UL : now;
      else if (elapsedSince(now, doorHazardDebounceMs) >= DEBOUNCE_INPUT_MS) {
        doorHazardDebounceMs = 0;
        doorHazardBlinking = true;
        if (!hazardAktif && !alarmPintuAktif && hijackStage < HIJACK_SIREN) {
          seinSisaKedip = 0;
          seinSedangNyala = true;
          seinTimer = now;
          setRelayPin(PIN_SEIN, true);
        }
      }
    }
  } else {
    doorHazardDebounceMs = 0;
    if (doorHazardBlinking) {
      doorHazardBlinking = false;
      if (!hazardAktif && !alarmPintuAktif && hijackStage < HIJACK_SIREN && seinSisaKedip <= 0) {
        seinSedangNyala = false;
        setRelayPin(PIN_SEIN, false);
      }
    }
  }

  if (kontakHidup && pintuBuka) tundaKunciOtomatis = false; // Pintu sudah dibuka: kunci otomatis berlaku lagi

  // Pintu dibuka selagi kontak ON: pintunya sudah tidak terkunci lagi, dan kunci otomatis berlaku kembali saat jalan
  static unsigned long pintuSaatJalanMs = 0;
  if (kunciDariDalam && kontakHidup && pintuBuka) {
    if (pintuSaatJalanMs == 0) pintuSaatJalanMs = (now == 0) ? 1 : now;
    else if (elapsedSince(now, pintuSaatJalanMs) >= DOOR_UNLOCKED_HOLD_MS) {
      pintuTerkunci  = false;
      kunciDariDalam = false; // bukaSaatMatiPerlu tetap: pintu lain masih terkunci sampai mesin dimatikan
      broadcastStatusAll();
    }
  } else {
    pintuSaatJalanMs = 0;
  }

  // OEM Auto-Relock 45 detik: batal segera jika pintu dibuka, kontak/mesin/AC/starter/SetupAP/RF/OTA/Bengkel aktif
  if (carAutoRelockArmed) {
    if (pintuTerkunci || pintuBuka || kontakHidup || mesinHidup || acHidup || startState != START_IDLE ||
        bengkelModeActive || inSetupApMode || rollLearnStep != 0 || rfLearnSlot != RF_LEARN_NONE || otaUpdateAuth || otaUploadSeen) {
      carAutoRelockArmed     = false;
      carAutoRelockStartedMs = 0;
    } else if (elapsedSince(now, carAutoRelockStartedMs) >= CAR_AUTO_RELOCK_IDLE_MS) {
      carAutoRelockArmed     = false;
      carAutoRelockStartedMs = 0;
      setModeAman(true);
      aksiKunciPintu(true);
      tungguPergiLama = true; // Terbuka tetapi pintu tidak dibuka: jangan langsung terbuka lagi selama HP masih di sekitar mobil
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

  // Re-arm otomatis setelah perjalanan PIN Darurat selesai: tunggu pengemudi buka-tutup pintu (atau 10 menit)
  if (emergPinRearmAfterExit) {
    if (kontakHidup || mesinHidup || startState != START_IDLE || bengkelModeActive || cfg.modeAman) {
      emergPinRearmAfterExit = false;
      emergPinRearmDoorSeen  = false;
      emergPinRearmSinceMs   = 0;
    } else if (pintuBuka) {
      emergPinRearmDoorSeen = true;
      emergPinRearmSinceMs  = now;
    } else if ((emergPinRearmDoorSeen && elapsedSince(now, emergPinRearmSinceMs) >= 4000UL) ||
               elapsedSince(now, emergPinRearmSinceMs) >= UNATTENDED_DUDUK_MS) { // Belum ada pintu dibuka: mungkin masih duduk di dalam
      emergPinRearmAfterExit = false;
      emergPinRearmDoorSeen  = false;
      emergPinRearmSinceMs   = 0;
      setModeAman(true);
      aksiKunciPintu();
      SARAMA_LOGLN(F("[PIN DARURAT] Pengemudi selesai keluar -> Mode Aman & kunci pintu aktif kembali."));
    }
  }

  // Mobil ditinggal tanpa dikunci & HP pemilik tidak di dekatnya -> kunci sendiri.
  // Selama belum ada pintu dibuka sesudah mesin mati (atau terakhir dipakai dengan remote/PIN saja), pengemudi mungkin masih duduk di
  // dalam (mis. HP-nya mati), jadi ditunggu 10 menit. Bila dipakai tanpa HP, yang diaktifkan hanya alarm + pemutus mesin, pintu tidak dikunci.
  static unsigned long unattendedSinceMs = 0;
  static bool pernahKontak = false, sudahKeluar = false, pintuSebelumnya = false;
  if (kontakHidup) { pernahKontak = true; sudahKeluar = false; }
  else if (cfg.modeAman) pernahKontak = sudahKeluar = false;
  else if (pintuSebelumnya && !pintuBuka && pernahKontak) sudahKeluar = true;
  pintuSebelumnya = pintuBuka;
  const bool ownerConnected = (bleClientConnected && bleClientAuthed) || hasAuthenticatedWsClient();
  const bool ownerNear = carOwnerNear();
  if (ownerNear) setRobberyLock(false); // Sesudah perampasan, HP harus benar-benar di dekat mobil
  if (ownerNear) lastOwnerNearMs = (now == 0) ? 1 : now;
  if (ownerConnected) terakhirTanpaHp = false;
  if (ownerConnected && !ownerPaired) {
    ownerPaired = true;
    persistGuardState();
  }
  if (ownerPaired && !ownerNear && !cfg.modeAman && !kontakHidup && !mesinHidup && !acHidup && startState == START_IDLE &&
      !pintuBuka && !bengkelModeActive && !inSetupApMode && !emergPinRearmAfterExit && rfLearnSlot == RF_LEARN_NONE && !otaUpdateAuth) {
    if (unattendedSinceMs == 0) {
      unattendedSinceMs = (now == 0) ? 1 : now;
    } else if (elapsedSince(now, unattendedSinceMs) >= (((terakhirTanpaHp || pernahKontak) && !sudahKeluar) ? UNATTENDED_DUDUK_MS : UNATTENDED_LOCK_MS)) {
      unattendedSinceMs = 0;
      setModeAman(true);
      if (terakhirTanpaHp) {
        bip(1, 180, 0);
        kedipSein(1);
        broadcastStatusAll();
        SARAMA_LOGLN(F("[AUTO-LOCK] Mobil ditinggal (dipakai tanpa HP) -> alarm & pemutus mesin aktif, pintu tidak dikunci."));
      } else {
        aksiKunciPintu(true);
        SARAMA_LOGLN(F("[AUTO-LOCK] Mobil ditinggal tanpa HP pemilik -> terkunci otomatis."));
      }
    }
  } else {
    unattendedSinceMs = 0;
  }

  // 4. Anti-Begal (Anti-Carjacking) Bertahap OEM:
  //    Hanya terpicu jika: mesin hidup + pintu dibuka-tutup + BLE/WS pemilik menghilang (bukan Mode Bengkel)
  //    Tidak pernah memutus mesin saat melaju; hanya mengunci permanen saat berhenti & rem tangan aktif >= 3 dtk.
  static unsigned long ownerGoneSinceMs = 0;
  if (antiBegalAktif && mesinMungkinHidup() && !remoteStartActive && !bengkelModeActive && !cfg.modeAman && !hijackDismissedThisTrip) {
    const bool ownerPresent = (bleClientConnected && bleClientAuthed) || hasAuthenticatedWsClient();
    if (ownerPresent) ownerGoneSinceMs = 0;
    else if (ownerGoneSinceMs == 0) ownerGoneSinceMs = (now == 0) ? 1 : now;
    // HP yang sudah lama hilang tanpa kejadian pintu berarti HP mati, bukan perampasan:
    // penumpang yang turun setelah itu tidak boleh memicu anti-begal.
    const bool pintuMencurigakan = ownerPresent || hijackStage != HIJACK_IDLE || elapsedSince(now, ownerGoneSinceMs) < HIJACK_DOOR_MEMORY_MS;
    if (pintuBuka && pintuMencurigakan) {
      if (driveDoorStartMs == 0) driveDoorStartMs = now;
      else if (elapsedSince(now, driveDoorStartMs) >= DEBOUNCE_INPUT_MS) {
        hijackDoorOpenedDuringDrive = true;
      }
    } else {
      driveDoorStartMs = 0;
    }

    if (ownerPresent) {
      ownerSeenThisTrip = true;
      if (pintuBuka) hijackDoorClosedMs = 0;
      else if (hijackDoorOpenedDuringDrive && hijackDoorClosedMs == 0) hijackDoorClosedMs = (now == 0) ? 1 : now;
      if (hijackStage != HIJACK_IDLE) {
        const unsigned long pintuDitutupMs = hijackDoorClosedMs;
        SARAMA_LOGLN(F("[ANTI-BEGAL] HP pemilik terdeteksi kembali -> Anti-Begal dibatalkan."));
        resetAntiBegalState(true);
        hijackDoorOpenedDuringDrive = true; // Sinyal bisa hilang-timbul saat mobil dibawa menjauh
        hijackDoorClosedMs          = pintuDitutupMs;
        broadcastStatusAll();
      }
      // Pelaku bisa menutup pintu selagi HP korban masih terjangkau, jadi kejadian pintu diingat selama 2 menit
      if (hijackStage == HIJACK_IDLE && hijackDoorClosedMs != 0 && elapsedSince(now, hijackDoorClosedMs) >= HIJACK_DOOR_MEMORY_MS) {
        hijackDoorOpenedDuringDrive = false;
        hijackDoorClosedMs          = 0;
      }
    } else if (hijackDoorOpenedDuringDrive && ownerSeenThisTrip) {
      if (hijackStage == HIJACK_IDLE && !pintuBuka) {
        hijackStage          = HIJACK_WARN;
        setHijackPersisted(true);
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
          SARAMA_LOGLN(F("[ANTI-BEGAL] Tahap 3 (>60 dtk): Menunggu rem tangan aktif 3 dtk untuk mengunci permanen."));
          broadcastStatusAll();
        }
      } else if (hijackStage == HIJACK_WAIT_BRAKE) {
        // Rem kaki yang ditahan (turunan, macet) BUKAN bukti mobil berhenti -> hanya rem tangan/Netral yang boleh memutus mesin
        const bool stopSignal = handbrakeStable;
        if (stopSignal) {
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
    ownerGoneSinceMs = 0;
    if (hijackStage != HIJACK_IDLE) {
      resetAntiBegalState(true);
    }
  }

  // Anti-echo relay/sirine: hindari bunyi bip/sein/central lock memicu sensor getar SW-420
  bool audioOrRelayBusy = buzSedangNyala || seinSedangNyala || cariSisaSet > 0 ||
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

  // Jika dikunci saat pintu masih terbuka, tunda aktivasi alarm pintu sampai pintu benar-benar ditutup rapat
  if (!pintuTerkunci && !cfg.modeAman) {
    pintuTungguTutup     = false;
    pintuTutupDebounceMs = 0;
  } else if (kontakHidup) {
    pintuTungguTutup     = false;
    pintuTutupDebounceMs = 0;
  } else if (pintuTungguTutup) {
    if (!pintuBuka) {
      if (pintuTutupDebounceMs == 0) {
        pintuTutupDebounceMs = (now == 0) ? 1UL : now;
      } else if (elapsedSince(now, pintuTutupDebounceMs) >= 400UL) {
        pintuTungguTutup     = false;
        pintuTutupDebounceMs = 0;
        bip(1, 140, 0);
        kedipSein(1);
        SARAMA_LOGLN(F("[LOCK] Pintu sudah ditutup -> alarm pintu aktif."));
      }
    } else {
      pintuTutupDebounceMs = 0;
    }
  }

  // Keselamatan: selama kontak ON mobil mungkin sedang melaju. Alarm di sini mengaktifkan Mode Aman (memutus IMMO_CUT),
  // jadi tidak boleh pernah terpicu saat kontak/starter aktif. Pembukaan paksa saat Remote Start ditangani blok Anti-Hijack di atas.
  const bool alarmSiaga = (pintuTerkunci || cfg.modeAman) && !kontakHidup && !mesinHidup && startState == START_IDLE &&
                          !alarmPintuAktif && !bengkelModeActive && !pintuTungguTutup;
  if (alarmSiaga && pintuBuka) {
    // Pintu dibuka paksa SELALU langsung memicu sirine penuh (tanpa peringatan singkat / tanpa masa tenang)
    if (doorStartMs == 0) doorStartMs = now;
    else if (elapsedSince(now, doorStartMs) >= DEBOUNCE_INPUT_MS) {
      doorStartMs = 0;
      triggerAlarmPintu(now, false, "door");
    }
  } else {
    doorStartMs = 0;
  }

  const bool pantauGetar = alarmSiaga && !pintuBuka && vibSensorOn && !inAudioQuiet && !emergPinEntryActive &&
                           alarmVibCycleCount < ALARM_VIB_MAX_CYCLES;
  if (getarTerdeteksi(now, pantauGetar, getarAktif)) {
    const bool isFollowUpHit = (vibWarnAwayAtMs != 0) && (elapsedSince(now, vibWarnAwayAtMs) <= VIBRATION_WARNAWAY_WINDOW_MS);
    if (isFollowUpHit) {
      SARAMA_LOGLN(F("[ALARM] Benturan ke-2 dalam 10 dtk -> sirine penuh aktif!"));
      triggerAlarmPintu(now, true, "vibration");
    } else {
      vibWarnAwayAtMs = now;
      bip(2, 90, 90, true);
      kedipSein(2);
      SARAMA_LOGLN(F("[ALARM] Benturan ke-1 -> peringatan singkat."));
    }
  }
}

void prosesRemoteRF(unsigned long now) {
  // Sinyal remote bisa terputus sesaat walau tombol masih ditahan: setelah mesin dinyalakan, jangan langsung dianggap tekan baru
  if (rfMesinLastPkt != 0 && elapsedSince(now, rfMesinLastPkt) > (rfMesinFired ? RF_HOLD_RELEASE_MS : RF_PACKET_GAP_MS)) {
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
  if (rfCariLastPkt != 0 && elapsedSince(now, rfCariLastPkt) > RF_PACKET_GAP_MS) {
    rfCariHoldStart  = 0;
    rfCariLastPkt    = 0;
    rfCariPanicFired = false;
  }

  // Terkunci atau kontak menyala: remote asing yang ditekan orang tidak boleh ikut terekam
  if (rfLearnSlot != RF_LEARN_NONE &&
      (cfg.modeAman || kontakHidup || startState != START_IDLE || elapsedSince(now, rfLearnStartMs) >= RF_LEARN_TIMEOUT_MS)) {
    rfLearnSlot = RF_LEARN_NONE;
  }

  rfPacketRolling = false;
  unsigned long val = 0;
  const RollResult roll = rollPoll(now);
  if (roll >= ROLL_BTN1 && roll <= ROLL_BTN4) {
    rfPacketRolling = true;
    val = rollCode((uint8_t)(roll - ROLL_BTN1 + 1));
  } else {
    if (roll == ROLL_LEARN_OK) {
      bip(1, 120, 0, true);
      broadcastStatusAll();
    } else if (roll == ROLL_LEARN_DONE) {
      bip(3, 120, 120, true);
      SARAMA_LOGLN(F("[ROLLING] Remote rolling code terdaftar."));
      broadcastStatusAll();
    } else if (roll == ROLL_LEARN_FAIL) {
      bip(1, 450, 0, true);
      SARAMA_LOGLN(F("[ROLLING] Pendaftaran gagal: waktu habis atau kunci tidak cocok."));
      broadcastStatusAll();
    } else if (roll == ROLL_REPLAY) {
      SARAMA_LOGLN(F("[ROLLING] Kode lama ditolak (rekaman diputar ulang)."));
    }
    if (rollLearnStep != 0 && (cfg.modeAman || kontakHidup)) rollLearnStep = 0;
    if (!mySwitch.available()) return;
    val = mySwitch.getReceivedValue();
    mySwitch.resetAvailable();
    if (val == 0 || isRollCode((uint32_t)val) || rfMasihDitahan((uint32_t)val, now)) return;
  }

  if (rfLearnSlot != RF_LEARN_NONE && !rfPacketRolling) {
    const RfTekan tekan = rfTerimaRekaman((uint32_t)val, now);
    if (tekan == RF_TEKAN_PERTAMA) bip(1, 120, 0, true); // Tekan sekali lagi untuk menyimpan
    if (tekan != RF_TEKAN_KEDUA) return;
    lastRfCode = val;
    lastRfMs   = now;
    rfAbaikanSampaiLepas((uint32_t)val, now);
    const bool terekam = rfRekamKode((uint8_t)rfLearnSlot, (uint32_t)val);
    rfLearnSlot = RF_LEARN_NONE;
    if (!terekam) {
      SARAMA_LOGLN(F("[RF] Ditolak: tombol ini sudah terdaftar di remote yang satunya."));
      bip(1, 450, 0, true);
      broadcastStatusAll();
      return;
    }
    rfSaveSeq++;
    saveConfig();
    flushConfigNow();
    bip(2, 120, 120, true);
    kedipSein(2);
    broadcastStatusAll();
    return;
  }

  if (!cfg.remoteRFAktif) return;
  const uint8_t tombol = rfPacketRolling ? (uint8_t)(roll - ROLL_BTN1 + 1) : rfTombolBiasa((uint32_t)val);

  // Wajib dengan HP: remote apa pun hanya boleh unlock/start bila HP pemilik dekat, ATAU rfTanpaHpBoleh() mengizinkan,
  // ATAU flag RF_STATIC_ALLOW_UNLOCK_START diaktifkan secara eksplisit.
  const bool rfSensitiveAllowed = !rfLockedOut() && (RF_STATIC_ALLOW_UNLOCK_START || rfTanpaHpBoleh(rfPacketRolling) || carOwnerNear());

  if (tombol != 3) {
    rfCariHoldStart  = 0;
    rfCariLastPkt    = 0;
    rfCariPanicFired = false;
  }

  if (tombol == 4) {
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
          bip(2, 60, 60, true);
        }
      } else { // Ketukan sebelum menahan tidak membatalkan perintah
        if (mesinHidup || kontakHidup || startState != START_IDLE) {
          // Hanya saat mobil terbukti diam. Berlaku sama untuk remote biasa dan rolling code.
          if (bolehMatikanDariLuar()) {
            setStateSource("rf");
            aksiMatikanMesin(false);
          } else {
            SARAMA_LOGLN(F("[RF] Matikan mesin ditolak: rem tangan belum aktif."));
            bip(2, 60, 60, true);
            setStateSource("rf_brake");
            broadcastStatusAll();
          }
        } else if (rfSensitiveAllowed) {
          setStateSource("rf");
          aksiStartMesin(true, 0, true);
          if (carStartRejectReason != nullptr) {
            setStateSource(!handbrakeStable ? "rf_brake" : (digitalRead(PIN_SENSOR) == LOW ? "rf_door" : "rf_tolak"));
            broadcastStatusAll();
          } else {
            driveAuthorized = rfTanpaHpBoleh(rfPacketRolling); // Pemegang remote boleh langsung mengemudi walau HP tidak ada
            terakhirTanpaHp = !carOwnerNear();
          }
        } else {
          SARAMA_LOGLN(F("[RF] Remote Start ditolak: wajib HP pemilik di dekat mobil atau PIN."));
          bip(2, 60, 60, true);
          setStateSource("rf_blocked");
          broadcastStatusAll();
        }
      }
    }
    return;
  }

  rfMesinSeqCount  = 0;
  rfMesinLastSeqMs = 0;

  // Tombol 3 (Cari Mobil 1x tekan / Panic Alarm 30 dtk jika ditahan ~2,8 detik) — di atas debounce 700ms agar paket tahan terbaca
  if (tombol == 3) {
    bool isNewCariPress = (rfCariLastPkt == 0) || (elapsedSince(now, rfCariLastPkt) > RF_PACKET_GAP_MS);
    if (isNewCariPress) {
      if (val == lastRfCode && elapsedSince(now, lastRfMs) < 700UL) return;
      lastRfCode       = val;
      lastRfMs         = now;
      rfCariHoldStart  = now;
      rfCariLastPkt    = now;
      rfCariPanicFired = false;
      setStateSource("rf");
      aksiCariMobil();
    } else {
      rfCariLastPkt = now;
      lastRfCode    = val;
      lastRfMs      = now;
      if (!rfCariPanicFired && elapsedSince(now, rfCariHoldStart) >= RF_FINDER_PANIC_HOLD_MS) {
        rfCariPanicFired = true;
        setStateSource("rf");
        aksiPanicMobil();
      }
    }
    return;
  }

  if (val == lastRfCode && elapsedSince(now, lastRfMs) < 700UL) return;
  lastRfCode = val;
  lastRfMs   = now;

  if (tombol == 1) {
    setStateSource("rf");
    aksiKunciMobil();
  } else if (tombol == 2) {
    if (rfSensitiveAllowed) {
      setStateSource("rf");
      aksiBukaMobil();
      terakhirTanpaHp = !carOwnerNear();
    } else {
      SARAMA_LOGLN(F("[RF] Unlock ditolak: wajib HP pemilik di dekat mobil atau PIN."));
      bip(2, 60, 60, true);
      setStateSource("rf_blocked");
      broadcastStatusAll();
    }
  }
}
