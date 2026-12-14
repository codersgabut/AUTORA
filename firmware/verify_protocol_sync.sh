#!/usr/bin/env bash
set -euo pipefail

# Verifikasi konsistensi protokol & flag produksi seluruh firmware (ESP8266 Motor, ESP32-C3 Motor, dan ESP32-C3 Mobil).
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ESP8266_CFG="${ROOT_DIR}/firmware/Sarama_SmartKey/config.h"
MOTOR_CFG="${ROOT_DIR}/firmware/Sarama_SmartKey_ESP32C3/config.h"
CAR_CFG="${ROOT_DIR}/firmware/Sarama_CarSmartKey_ESP32C3/config.h"
APP_GRADLE="${ROOT_DIR}/app/build.gradle.kts"

extract_define() {
  local file="$1"
  local macro="$2"
  sed -n "s/^[[:space:]]*#define[[:space:]]\+${macro}[[:space:]]\+\([^[:space:]\/]*\).*/\1/p" "$file" | head -n 1 | tr -d '"'
}

extract_const_num() {
  local file="$1"
  local name="$2"
  sed -n "s/.*${name}[[:space:]]*=[[:space:]]*\([0-9]\+\).*/\1/p" "$file" | head -n 1
}

FAIL=0
check_eq() {
  local label="$1"
  local actual="$2"
  local expected="$3"
  if [ -z "$actual" ] || [ "$actual" != "$expected" ]; then
    echo "FAIL: ${label} (actual='${actual}', expected='${expected}')"
    FAIL=1
  else
    echo "OK:   ${label} = ${actual}"
  fi
}

echo "=== Verifikasi Sinkronisasi Protokol & Konfigurasi Produksi (ESP8266 + ESP32-C3) ==="

# 1. BLE GATT UUIDs wajib identik agar 1 aplikasi Bikora dapat scan Motor & Mobil ESP32-C3
check_eq "BLE Service UUID" \
  "$(extract_define "$CAR_CFG" "CAR_BLE_SERVICE_UUID")" \
  "$(extract_define "$MOTOR_CFG" "BIKORA_BLE_SERVICE_UUID")"

check_eq "BLE CMD Char UUID" \
  "$(extract_define "$CAR_CFG" "CAR_BLE_CMD_CHAR_UUID")" \
  "$(extract_define "$MOTOR_CFG" "BIKORA_BLE_CMD_CHAR_UUID")"

check_eq "BLE Status Char UUID" \
  "$(extract_define "$CAR_CFG" "CAR_BLE_STATUS_CHAR_UUID")" \
  "$(extract_define "$MOTOR_CFG" "BIKORA_BLE_STATUS_CHAR_UUID")"

# 2. Port jaringan standar (HTTP 80, WS 81, UDP Discovery 4210) di ketiga firmware
check_eq "ESP8266 HTTP_PORT" "$(extract_const_num "$ESP8266_CFG" "HTTP_PORT")" "80"
check_eq "ESP8266 WS_PORT" "$(extract_const_num "$ESP8266_CFG" "WS_PORT")" "81"
check_eq "ESP8266 UDP_DISCOVERY_PORT" "$(extract_const_num "$ESP8266_CFG" "UDP_DISCOVERY_PORT")" "4210"
check_eq "HTTP_PORT (Car == Motor C3)" "$(extract_const_num "$CAR_CFG" "HTTP_PORT")" "$(extract_const_num "$MOTOR_CFG" "HTTP_PORT")"
check_eq "WS_PORT (Car == Motor C3)" "$(extract_const_num "$CAR_CFG" "WS_PORT")" "$(extract_const_num "$MOTOR_CFG" "WS_PORT")"
check_eq "UDP_DISCOVERY_PORT (Car == Motor C3)" "$(extract_const_num "$CAR_CFG" "UDP_DISCOVERY_PORT")" "$(extract_const_num "$MOTOR_CFG" "UDP_DISCOVERY_PORT")"

# 3. Flag produksi & keamanan wajib
check_eq "Motor ESP8266 REQUIRE_SERIAL_LOCK" "$(extract_define "$ESP8266_CFG" "REQUIRE_SERIAL_LOCK")" "true"
check_eq "Motor ESP32-C3 REQUIRE_SERIAL_LOCK" "$(extract_define "$MOTOR_CFG" "REQUIRE_SERIAL_LOCK")" "true"
check_eq "Car ESP32-C3 REQUIRE_SERIAL_LOCK" "$(extract_define "$CAR_CFG" "REQUIRE_SERIAL_LOCK")" "true"
check_eq "Motor ESP8266 COMMERCIAL_LOCKED_SETUP_AP" "$(extract_define "$ESP8266_CFG" "COMMERCIAL_LOCKED_SETUP_AP")" "true"
check_eq "Motor ESP32-C3 COMMERCIAL_LOCKED_SETUP_AP" "$(extract_define "$MOTOR_CFG" "COMMERCIAL_LOCKED_SETUP_AP")" "true"
check_eq "Car ESP32-C3 COMMERCIAL_LOCKED_SETUP_AP" "$(extract_define "$CAR_CFG" "COMMERCIAL_LOCKED_SETUP_AP")" "true"
check_eq "Motor ESP8266 HTTP_HMAC_REQUIRED" "$(extract_define "$ESP8266_CFG" "HTTP_HMAC_REQUIRED")" "true"
check_eq "Motor ESP32-C3 HTTP_HMAC_REQUIRED" "$(extract_define "$MOTOR_CFG" "HTTP_HMAC_REQUIRED")" "true"
check_eq "Car ESP32-C3 HTTP_HMAC_REQUIRED" "$(extract_define "$CAR_CFG" "HTTP_HMAC_REQUIRED")" "true"
check_eq "Car ESP32-C3 PCB_V43_X3" "$(extract_define "$CAR_CFG" "PCB_V43_X3")" "1"
check_eq "Car ESP32-C3 RF_STATIC_ALLOW_UNLOCK_START" "$(extract_define "$CAR_CFG" "RF_STATIC_ALLOW_UNLOCK_START")" "false"

# 4. Paritas ring-buffer nonce HTTP, antrean BLE, & Warn-Away antar-firmware (cegah drift)
ESP8266_OTA="${ROOT_DIR}/firmware/Sarama_SmartKey/web_ota_routes.h"
MOTOR_OTA="${ROOT_DIR}/firmware/Sarama_SmartKey_ESP32C3/web_ota_routes.h"
CAR_OTA="${ROOT_DIR}/firmware/Sarama_CarSmartKey_ESP32C3/web_ota_routes.h"
MOTOR_BLE="${ROOT_DIR}/firmware/Sarama_SmartKey_ESP32C3/ble_protocol.h"
CAR_STATE="${ROOT_DIR}/firmware/Sarama_CarSmartKey_ESP32C3/state_globals.h"
check_eq "Motor ESP8266 HTTP_NONCE_SLOTS" "$(extract_const_num "$ESP8266_OTA" "HTTP_NONCE_SLOTS")" "8"
check_eq "Motor ESP32-C3 HTTP_NONCE_SLOTS" "$(extract_const_num "$MOTOR_OTA" "HTTP_NONCE_SLOTS")" "8"
check_eq "Car ESP32-C3 CAR_HTTP_NONCE_SLOTS" "$(extract_const_num "$CAR_OTA" "CAR_HTTP_NONCE_SLOTS")" "8"
check_eq "Motor ESP32-C3 BLE_CMD_QUEUE_SIZE" "$(extract_const_num "$MOTOR_BLE" "BLE_CMD_QUEUE_SIZE")" "8"
check_eq "Car ESP32-C3 CAR_BLE_CMD_QUEUE_SIZE" "$(extract_const_num "$CAR_STATE" "CAR_BLE_CMD_QUEUE_SIZE")" "8"
check_eq "Motor VIBRATION_WARNAWAY_WINDOW_MS (ESP8266 == C3)" \
  "$(extract_const_num "$ESP8266_CFG" "VIBRATION_WARNAWAY_WINDOW_MS")" \
  "$(extract_const_num "$MOTOR_CFG" "VIBRATION_WARNAWAY_WINDOW_MS")"

# 5. Validasi format SemVer independen untuk App & masing-masing firmware (ESP8266 + ESP32-C3 Motor + ESP32-C3 Mobil)
check_semver() {
  local label="$1"
  local actual="$2"
  if [[ "$actual" =~ ^[0-9]+\.[0-9]+\.[0-9]+([-.][0-9A-Za-z.]+)?$ ]]; then
    echo "OK:   $label = $actual"
  else
    echo "FAIL: $label bukan format SemVer valid (actual='$actual')"
    FAIL=1
  fi
}
APP_VER=$(sed -n 's/.*versionName *= *"\([^"]*\)".*/\1/p' "$APP_GRADLE" | head -n 1)
ESP8266_VER=$(extract_define "$ESP8266_CFG" "FIRMWARE_VERSION")
MOTOR_VER=$(extract_define "$MOTOR_CFG" "FIRMWARE_VERSION")
CAR_VER=$(extract_define "$CAR_CFG" "FIRMWARE_VERSION")
check_semver "App versionName" "$APP_VER"
check_semver "Motor ESP8266 FIRMWARE_VERSION" "$ESP8266_VER"
check_semver "Motor ESP32-C3 FIRMWARE_VERSION" "$MOTOR_VER"
check_semver "Car ESP32-C3 FIRMWARE_VERSION" "$CAR_VER"

if [ "$FAIL" -ne 0 ]; then
  echo "ERROR: Ditemukan ketidaksinkronan konfigurasi/protokol firmware!"
  exit 1
fi

echo "ALL CHECKS PASSED."
