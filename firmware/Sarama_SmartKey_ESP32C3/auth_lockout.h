#pragma once

// ============================================================================
// PENAHAN SALAH KODE (berkas ini identik di ketiga firmware)
// Dihitung per alamat: perangkat lain di hotspot yang sama tidak bisa ikut mengunci HP pemilik.
// Bluetooth punya tempat sendiri, jadi tidak tergusur dan tidak ikut tertahan oleh percobaan lewat Wi-Fi.
// ============================================================================

struct AuthPeer { uint32_t ip; uint8_t fails; unsigned long lockedUntilMs; unsigned long seenMs; };

static const uint8_t  AUTH_PEER_SLOTS = 4;
static const uint32_t AUTH_PEER_BLE   = 0xFFFFFFFFUL;
static AuthPeer authPeers[AUTH_PEER_SLOTS + 1] = {}; // Tempat terakhir khusus Bluetooth

static AuthPeer* findAuthPeer(uint32_t ip) {
  if (ip == AUTH_PEER_BLE) return &authPeers[AUTH_PEER_SLOTS];
  for (uint8_t i = 0; i < AUTH_PEER_SLOTS; i++) if (authPeers[i].fails != 0 && authPeers[i].ip == ip) return &authPeers[i];
  return nullptr;
}

bool isAuthLocked(uint32_t ip, unsigned long now) {
  AuthPeer* p = findAuthPeer(ip);
  if (p == nullptr || p->fails < AUTH_MAX_FAILS) return false;
  if ((long)(now - p->lockedUntilMs) >= 0) {
    p->fails = 0;
    return false;
  }
  return true;
}

void recordAuthFailure(uint32_t ip, unsigned long now) {
  AuthPeer* p = findAuthPeer(ip);
  if (p == nullptr) { // Alamat baru: pakai tempat kosong, atau gantikan yang paling lama tidak terlihat
    p = &authPeers[0];
    for (uint8_t i = 0; i < AUTH_PEER_SLOTS; i++) {
      if (authPeers[i].fails == 0) { p = &authPeers[i]; break; }
      if ((long)(authPeers[i].seenMs - p->seenMs) < 0) p = &authPeers[i];
    }
    p->fails = 0;
  }
  p->ip = ip;
  p->seenMs = now;
  if (p->fails < 255) p->fails++;
  if (p->fails >= AUTH_MAX_FAILS) p->lockedUntilMs = now + AUTH_LOCKOUT_MS;
}

void resetAuthFailures(uint32_t ip) {
  AuthPeer* p = findAuthPeer(ip);
  if (p != nullptr) p->fails = 0;
}

static uint32_t httpPeerIp() { return (uint32_t)server.client().remoteIP(); }
