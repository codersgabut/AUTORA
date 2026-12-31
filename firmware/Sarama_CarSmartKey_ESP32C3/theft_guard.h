#pragma once
#include <Arduino.h>
#include <WiFi.h>
#include "config.h"
#include "state_globals.h"
#include "car_storage.h"

// ============================================================================
// PENJAGA ANTI-BEGAL & ANTI-MALING MOBIL
// ============================================================================
static const float         OWNER_NEAR_RSSI     = -82.0f;
static const unsigned long OWNER_NEAR_GRACE_MS = 30000UL;   // Sinyal HP putus sesaat
static const unsigned long START_GRANT_MS      = 60000UL;   // Setelah buka kunci sah (60 dtk)
static const unsigned long RESTART_GRANT_MS    = 30000UL;   // Setelah mesin dimatikan oleh pengemudi sah
static const unsigned long UNATTENDED_LOCK_MS  = 120000UL;
static const unsigned long UNATTENDED_DUDUK_MS = 600000UL;  // Tanpa HP dan belum ada yang keluar: pengemudi mungkin masih duduk di dalam

// HP pemilik terverifikasi DAN dekat
static inline bool carOwnerNear() {
  if (bleClientConnected && bleClientAuthed && bleRssiSamples >= 2 && bleRssiAvg >= OWNER_NEAR_RSSI) return true;
  if (WiFi.status() != WL_CONNECTED || !hasAuthenticatedWsClient()) return false;
  const int rssi = WiFi.RSSI();
  return rssi < 0 && (float)rssi >= OWNER_NEAR_RSSI;
}

static inline void grantCarStart(unsigned long durationMs) {
  startGrantUntilMs = millis() + durationMs;
  if (startGrantUntilMs == 0) startGrantUntilMs = 1;
}

// Tombol Push Start hanya bekerja untuk pemilik: HP dekat, PIN darurat, Mode Bengkel, atau izin sementara
static bool carStartAuthorized(unsigned long now) {
  if (startGrantUntilMs != 0 && (long)(now - startGrantUntilMs) >= 0) startGrantUntilMs = 0;
  return !ownerPaired || bengkelModeActive || emergencyPinTripActive || (kontakHidup && driveAuthorized) ||
         carOwnerNear() || startGrantUntilMs != 0 ||
         (lastOwnerNearMs != 0 && elapsedSince(now, lastOwnerNearMs) <= OWNER_NEAR_GRACE_MS);
}

static void setHijackPersisted(bool on) {
  if (hijackPersisted == on) return;
  hijackPersisted = on;
  persistGuardState();
}

static unsigned long pinLockDurationMs() {
  if (pinFailTotal < 3) return 0UL;
  if (pinFailTotal < 6) return 300000UL;   // 5 menit
  if (pinFailTotal < 9) return 900000UL;   // 15 menit
  return 3600000UL;                        // 1 jam
}

// true = baru saja terkunci
static bool recordPinFailure(unsigned long now) {
  if (pinFailTotal < 252) pinFailTotal++;
  else pinFailTotal = 252;
  persistGuardState();
  if (pinFailTotal % 3 != 0) return false;
  emergPinLockedUntilMs = now + pinLockDurationMs();
  if (emergPinLockedUntilMs == 0) emergPinLockedUntilMs = 1;
  return true;
}

static void clearPinFailures() {
  emergPinLockedUntilMs = 0;
  if (pinFailTotal == 0) return;
  pinFailTotal = 0;
  persistGuardState();
}

// Setelah boot: aki dicabut saat dibegal -> langsung terkunci; masa kunci PIN dimulai ulang.
static void guardApplyAtBoot(bool tripRestored) {
  if (hijackPersisted && !tripRestored) {
    setRobberyLock(true);
    cfg.modeAman  = true;
    pintuTerkunci = true;
    saveConfig();
    flushConfigNow();
    setHijackPersisted(false);
  }
  if (pinFailTotal >= 3) emergPinLockedUntilMs = millis() + pinLockDurationMs();
}
