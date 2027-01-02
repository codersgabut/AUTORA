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
check_eq "Motor ESP32-C3 RF_STATIC_ALLOW_UNLOCK_START" "$(extract_define "$MOTOR_CFG" "RF_STATIC_ALLOW_UNLOCK_START")" "false"
check_eq "Car ESP32-C3 RF_STATIC_ALLOW_UNLOCK_START" "$(extract_define "$CAR_CFG" "RF_STATIC_ALLOW_UNLOCK_START")" "false"

# 4. Paritas ring-buffer nonce HTTP, antrean BLE, & Warn-Away antar-firmware (cegah drift)
MOTOR_BLE="${ROOT_DIR}/firmware/Sarama_SmartKey_ESP32C3/ble_protocol.h"
CAR_STATE="${ROOT_DIR}/firmware/Sarama_CarSmartKey_ESP32C3/state_globals.h"
check_eq "HTTP_NONCE_SLOTS (http_auth.h bersama)" "$(extract_const_num "${ROOT_DIR}/firmware/Sarama_SmartKey_ESP32C3/http_auth.h" "HTTP_NONCE_SLOTS")" "8"
check_eq "Motor ESP32-C3 BLE_CMD_QUEUE_SIZE" "$(extract_const_num "$MOTOR_BLE" "BLE_CMD_QUEUE_SIZE")" "8"
check_eq "Car ESP32-C3 CAR_BLE_CMD_QUEUE_SIZE" "$(extract_const_num "$CAR_STATE" "CAR_BLE_CMD_QUEUE_SIZE")" "8"
check_eq "Motor VIBRATION_WARNAWAY_WINDOW_MS (ESP8266 == C3)" \
  "$(extract_const_num "$ESP8266_CFG" "VIBRATION_WARNAWAY_WINDOW_MS")" \
  "$(extract_const_num "$MOTOR_CFG" "VIBRATION_WARNAWAY_WINDOW_MS")"
check_eq "Car VIBRATION_WARNAWAY_WINDOW_MS (Car == Motor C3)" \
  "$(extract_const_num "$CAR_CFG" "VIBRATION_WARNAWAY_WINDOW_MS")" \
  "$(extract_const_num "$MOTOR_CFG" "VIBRATION_WARNAWAY_WINDOW_MS")"

# 4b. Paritas WS Auth Timeout, Heartbeat, Error Code AUTH_TIMEOUT, vehicleType & Car RF Slot
ESP8266_WS="${ROOT_DIR}/firmware/Sarama_SmartKey/ws_protocol.h"
MOTOR_WS="${ROOT_DIR}/firmware/Sarama_SmartKey_ESP32C3/ws_protocol.h"
CAR_WS="${ROOT_DIR}/firmware/Sarama_CarSmartKey_ESP32C3/ws_protocol.h"
CAR_INO="${ROOT_DIR}/firmware/Sarama_CarSmartKey_ESP32C3/Sarama_CarSmartKey_ESP32C3.ino"
check_eq "Motor ESP8266 WS_AUTH_TIMEOUT_MS" "$(extract_const_num "$ESP8266_CFG" "WS_AUTH_TIMEOUT_MS")" "4000"
check_eq "Motor ESP32-C3 WS_AUTH_TIMEOUT_MS" "$(extract_const_num "$MOTOR_CFG" "WS_AUTH_TIMEOUT_MS")" "4000"
check_eq "Car ESP32-C3 CAR_WS_AUTH_TIMEOUT_MS" "$(extract_const_num "$CAR_WS" "CAR_WS_AUTH_TIMEOUT_MS")" "4000"

check_grep() {
  local label="$1"
  local pattern="$2"
  local file="$3"
  if grep -qE "$pattern" "$file"; then
    echo "OK:   ${label}"
  else
    echo "FAIL: ${label} (pola '${pattern}' tidak ditemukan di ${file})"
    FAIL=1
  fi
}

check_grep "ESP8266 WS AUTH_TIMEOUT" 'AUTH_TIMEOUT' "$ESP8266_WS"
check_grep "Motor C3 WS AUTH_TIMEOUT" 'AUTH_TIMEOUT' "$MOTOR_WS"
check_grep "Car C3 WS AUTH_TIMEOUT" 'AUTH_TIMEOUT' "$CAR_WS"
check_grep "ESP8266 WS vehicleType motor" 'vehicleType.*motor' "$ESP8266_WS"
check_grep "Motor C3 WS vehicleType motor" 'vehicleType.*motor' "$MOTOR_WS"
check_grep "Car C3 WS Heartbeat 25000/6000/3" 'enableHeartbeat\(25000, 6000, 3\)' "$CAR_INO"
CAR_ACT="${ROOT_DIR}/firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h"
check_grep "Car C3 nomor rekam remote == rflearn/1..4" 'RF_LEARN_KUNCI = 1, RF_LEARN_BUKA = 2, RF_LEARN_CARI = 3, RF_LEARN_MESIN = 4' "${ROOT_DIR}/firmware/Sarama_CarSmartKey_ESP32C3/state_globals.h"
check_grep "Car C3 urutan kode remote Utama" 'RFB_UTAMA \{&cfg.rfKunci, &cfg.rfBuka, &cfg.rfModeAman, &cfg.rfMesin\}' "$CAR_ACT"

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

# 6. Verifikasi fitur OEM Tahap 1 + 2 (NVS, OTA battery guard, reset reason DTC, BLE eco adv, Car cooldown)
check_contains() {
  local label="$1"
  local file="$2"
  local pattern="$3"
  if grep -q "$pattern" "$file"; then
    echo "OK:   $label"
  else
    echo "FAIL: $label (tidak ditemukan '$pattern' di $file)"
    FAIL=1
  fi
}
check_contains "Motor C3 OTA_MIN_BATTERY_V (config.h)" "$MOTOR_CFG" "OTA_MIN_BATTERY_V"
check_contains "Car C3 OTA_MIN_BATTERY_V (config.h)" "$CAR_CFG" "OTA_MIN_BATTERY_V"
check_contains "Motor C3 OTA battery guard (web_ota_routes.h)" "firmware/Sarama_SmartKey_ESP32C3/web_ota_routes.h" "OTA_MIN_BATTERY_V"
check_contains "Car C3 OTA battery guard (web_ota_routes.h)" "firmware/Sarama_CarSmartKey_ESP32C3/web_ota_routes.h" "OTA_MIN_BATTERY_V"
check_contains "Motor C3 Preferences.h (NVS)" "firmware/Sarama_SmartKey_ESP32C3/Sarama_SmartKey_ESP32C3.ino" "Preferences.h"
check_contains "Car C3 Preferences.h (NVS)" "firmware/Sarama_CarSmartKey_ESP32C3/car_storage.h" "Preferences.h"
check_contains "Motor C3 esp_reset_reason" "firmware/Sarama_SmartKey_ESP32C3/Sarama_SmartKey_ESP32C3.ino" "esp_reset_reason"
check_contains "Car C3 esp_reset_reason" "firmware/Sarama_CarSmartKey_ESP32C3/Sarama_CarSmartKey_ESP32C3.ino" "esp_reset_reason"
check_contains "Motor C3 BLE_ADV_ECO_IDLE_MS" "$MOTOR_CFG" "BLE_ADV_ECO_IDLE_MS"
check_contains "Car C3 BLE_ADV_ECO_IDLE_MS" "$CAR_CFG" "BLE_ADV_ECO_IDLE_MS"
check_contains "Car C3 starterCooldownSec" "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h" "starterCooldownSec"

# 7. Verifikasi Arsitektur Ideal v2 (protoVer, stateSeq, warmupRemSec, lastAlarm ESP8266, Panic C3, BLE ackId & delta-V)
check_contains "ESP8266 protoVer:2 (ws_protocol.h)" "firmware/Sarama_SmartKey/ws_protocol.h" 'protoVer\\":2'
check_contains "Motor C3 protoVer:2 (ws_protocol.h)" "firmware/Sarama_SmartKey_ESP32C3/ws_protocol.h" 'protoVer\\":2'
check_contains "Car C3 protoVer:2 (car_actions.h)" "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h" 'protoVer\\":2'
check_contains "ESP8266 stateSeq (ws_protocol.h)" "firmware/Sarama_SmartKey/ws_protocol.h" 'stateSeq\\":'
check_contains "Motor C3 stateSeq (ws_protocol.h)" "firmware/Sarama_SmartKey_ESP32C3/ws_protocol.h" 'stateSeq\\":'
check_contains "Motor C3 status BLE memakai penyusun yang sama dengan WebSocket" "firmware/Sarama_SmartKey_ESP32C3/ble_protocol.h" "formatWsStatusJson("
check_contains "Car C3 stateSeq (car_actions.h)" "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h" 'stateSeq\\":'
check_contains "ESP8266 warmupRemSec (ws_protocol.h)" "firmware/Sarama_SmartKey/ws_protocol.h" 'warmupRemSec\\":'
check_contains "Motor C3 warmupRemSec (ws_protocol.h)" "firmware/Sarama_SmartKey_ESP32C3/ws_protocol.h" 'warmupRemSec\\":'
check_contains "ESP8266 lastAlarm (ws_protocol.h)" "firmware/Sarama_SmartKey/ws_protocol.h" 'lastAlarm\\":'
check_contains "Motor C3 RF_LOCK_PANIC_WINDOW_MS (config.h)" "$MOTOR_CFG" "RF_LOCK_PANIC_WINDOW_MS"
check_contains "Motor C3 RF_LOCK_PANIC_WINDOW_MS (inputs_rf_serial.h)" "firmware/Sarama_SmartKey_ESP32C3/inputs_rf_serial.h" "RF_LOCK_PANIC_WINDOW_MS"
check_contains "Motor C3 physicalKeyOn (ws_protocol.h)" "firmware/Sarama_SmartKey_ESP32C3/ws_protocol.h" 'physicalKeyOn\\":'
check_contains "Motor C3 ackId (ws_protocol.h)" "firmware/Sarama_SmartKey_ESP32C3/ws_protocol.h" 'ackId\\":'
check_contains "Car C3 BLE ackId (ble_protocol.h)" "firmware/Sarama_CarSmartKey_ESP32C3/ble_protocol.h" "bleAckBuf"
check_contains "Motor C3 BATTERY_ENGINE_DELTA_V (config.h)" "$MOTOR_CFG" "BATTERY_ENGINE_DELTA_V"

# 8. Verifikasi Regresi Audit Keamanan & Keselamatan (Tahap 1 & 2)
check_contains "ESP8266 WS wajib HMAC (no serial bypass)" "firmware/Sarama_SmartKey/ws_protocol.h" "Verifikasi HMAC diperlukan."
check_contains "Motor C3 WS wajib HMAC (no serial bypass)" "firmware/Sarama_SmartKey_ESP32C3/ws_protocol.h" "Verifikasi HMAC diperlukan."
check_contains "Motor C3 physical starter sets engineStartedInCycle" "firmware/Sarama_SmartKey_ESP32C3/inputs_rf_serial.h" "engineStartedInCycle = true;"
check_contains "Mobil tombol 4 = start biasa tanpa batas waktu" "firmware/Sarama_CarSmartKey_ESP32C3/inputs_rf_serial.h" "aksiStartMesin(true, 0, true);"
check_contains "Mobil tombol Mesin aplikasi = tombol 4" "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h" "aksiStartMesin(true, 0, true); }); }"
check_contains "Car C3 Valet mode clears sein relay" "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h" "disarmCarBuzCutoff();"
check_contains "Motor C3 OTA rollback deferred 20s" "firmware/Sarama_SmartKey_ESP32C3/Sarama_SmartKey_ESP32C3.ino" "now >= 20000UL"
check_contains "Car C3 OTA rollback deferred 20s" "firmware/Sarama_CarSmartKey_ESP32C3/Sarama_CarSmartKey_ESP32C3.ino" "now >= 20000UL"
check_contains "Motor C3 override verifyRollbackLater (rollback OTA nyata)" "firmware/Sarama_SmartKey_ESP32C3/Sarama_SmartKey_ESP32C3.ino" 'extern "C" bool verifyRollbackLater() { return true; }'
check_contains "Car C3 override verifyRollbackLater (rollback OTA nyata)" "firmware/Sarama_CarSmartKey_ESP32C3/Sarama_CarSmartKey_ESP32C3.ino" 'extern "C" bool verifyRollbackLater() { return true; }'
check_contains "Car C3 alarm tidak aktif saat kontak ON" "firmware/Sarama_CarSmartKey_ESP32C3/inputs_rf_serial.h" "const bool alarmSiaga = (pintuTerkunci || cfg.modeAman) && !kontakHidup && !mesinHidup && startState == START_IDLE"
check_contains "Car C3 anti-begal hanya memutus saat rem tangan aktif" "firmware/Sarama_CarSmartKey_ESP32C3/inputs_rf_serial.h" "const bool stopSignal = handbrakeStable;"
for FW_DIR in Sarama_SmartKey Sarama_SmartKey_ESP32C3 Sarama_CarSmartKey_ESP32C3; do
  check_contains "${FW_DIR} pemulihan perjalanan setelah restart" "firmware/${FW_DIR}/${FW_DIR}.ino" "tripSaveLoop(now);"
done
for FW_DIR in Sarama_SmartKey Sarama_SmartKey_ESP32C3; do
  check_contains "${FW_DIR} RF tidak mematikan mesin yang melaju" "firmware/${FW_DIR}/inputs_rf_serial.h" "rfBolehMatikanMesin()"
  check_contains "${FW_DIR} HP hilang -> kunci saat kontak OFF" "firmware/${FW_DIR}/inputs_rf_serial.h" "onOwnerLost(now);"
done
check_contains "Mobil start jarak jauh wajib rem tangan" "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h" "if (tolakStartJarakJauh()) return;"
for H in rolling_remote.h access_pass.h remote_biasa.h shared_utils.h auth_lockout.h http_auth.h phone_keys.h; do
  for FW_DIR in Sarama_SmartKey Sarama_CarSmartKey_ESP32C3; do
    if cmp -s "firmware/Sarama_SmartKey_ESP32C3/${H}" "firmware/${FW_DIR}/${H}"; then
      echo "OK: ${H} di ${FW_DIR} identik dengan Motor C3"
    else
      echo "FAIL: ${H} di ${FW_DIR} berbeda dari Motor C3"
      FAIL=1
    fi
  done
done
for H in motor_commands.h keyless_motor.h; do
  if cmp -s "firmware/Sarama_SmartKey_ESP32C3/${H}" "firmware/Sarama_SmartKey/${H}"; then
    echo "OK: ${H} identik di kedua firmware motor"
  else
    echo "FAIL: ${H} berbeda antara ESP8266 dan Motor C3"
    FAIL=1
  fi
done
check_eq "Motor ESP8266 RF_STATIC_ALLOW_UNLOCK_START" "$(extract_define "$ESP8266_CFG" "RF_STATIC_ALLOW_UNLOCK_START")" "false"
check_contains "Remote biasa hanya ikut izin Tanpa HP bila diizinkan sendiri" "firmware/Sarama_SmartKey_ESP32C3/access_pass.h" "return rfAllowNoPhone && (rolling || rfBiasaTanpaHp);"
for FW_DIR in Sarama_SmartKey Sarama_SmartKey_ESP32C3; do
  check_contains "${FW_DIR} memuat remote biasa Utama & Cadangan" "firmware/${FW_DIR}/${FW_DIR}.ino" "rfBiasaLoad();"
  check_contains "${FW_DIR} status mengirim izin remote biasa" "firmware/${FW_DIR}/ws_protocol.h" 'rfBiasaBebas'
done
check_contains "Mobil memuat remote biasa Utama & Cadangan" "firmware/Sarama_CarSmartKey_ESP32C3/Sarama_CarSmartKey_ESP32C3.ino" "rfBiasaLoad();"
check_contains "Mobil status mengirim izin remote biasa" "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h" 'rfBiasaBebas'
for F in Sarama_SmartKey/motor_commands.h Sarama_SmartKey_ESP32C3/motor_commands.h Sarama_CarSmartKey_ESP32C3/car_actions.h; do
  check_contains "${F%%/*} remote Tanpa HP selalu" "firmware/$F" "fitur/rf_tanpa_hp/selalu"
  check_contains "${F%%/*} izin remote biasa sendiri" "firmware/$F" "fitur/rf_biasa_tanpa_hp/on"
  check_contains "${F%%/*} hapus remote satu per satu" "firmware/$F" '"rfclear/"'
done
check_contains "ESP8266 tombol 4 rolling bisa mematikan mesin" "firmware/Sarama_SmartKey/inputs_rf_serial.h" "if (rfTombol4BolehMatikan()) {"
for FW_DIR in Sarama_SmartKey Sarama_SmartKey_ESP32C3; do
  check_contains "${FW_DIR} Remote Fisik OFF tetap mati di Mode Hemat" "firmware/${FW_DIR}/inputs_rf_serial.h" "if (!cfg.remoteFisikOn) return;"
  check_contains "${FW_DIR} Wajib dengan HP mencabut izin remote biasa" "firmware/${FW_DIR}/motor_actions.h" "if (!allow) cabutIzinRemoteBiasa();"
done
check_contains "Mobil Wajib dengan HP mencabut izin remote biasa" "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h" "if (!boleh) cabutIzinRemoteBiasa();"
for FW_DIR in Sarama_SmartKey Sarama_SmartKey_ESP32C3 Sarama_CarSmartKey_ESP32C3; do
  check_contains "${FW_DIR} rekam remote butuh dua kali tekan" "firmware/${FW_DIR}/inputs_rf_serial.h" "if (tekan != RF_TEKAN_KEDUA) return;"
done
check_contains "ESP8266 remote wajib dengan HP" "firmware/Sarama_SmartKey/inputs_rf_serial.h" "rfTanpaHpBoleh(rfPacketRolling) || ownerPhoneNear()"
check_contains "ESP8266 remote rampasan tidak bisa membuka" "firmware/Sarama_SmartKey/inputs_rf_serial.h" "!rfLockedOut() &&"
check_contains "ESP8266 penyimpanan tahan putus daya" "firmware/Sarama_SmartKey/relay_storage.h" "vault.begin();"
check_contains "ESP8266 timer pemutus starter" "firmware/Sarama_SmartKey/relay_storage.h" "onStarterGuardTimer"
check_contains "ESP8266 kunci kontak membangunkan WiFi" "firmware/Sarama_SmartKey/inputs_rf_serial.h" "wakeRadioForOwner(now);"
if grep -nE 'EEPROM\.(put|write|commit)' "${ROOT_DIR}"/firmware/Sarama_SmartKey/*.h | grep -v '/vault.h:'; then
  echo "FAIL: ESP8266 menulis EEPROM langsung, harus lewat vault"
  FAIL=1
fi
if grep -nE 'setRelay\(PIN_RELAY_STARTER, true\)' "${ROOT_DIR}"/firmware/Sarama_SmartKey/*.h | grep -v '/relay_storage.h:'; then
  echo "FAIL: ESP8266 menyalakan starter tanpa timer pemutus (pakai engageStarter)"
  FAIL=1
fi
check_contains "Mobil menerima kunci asli bila pemilik sah" "firmware/Sarama_CarSmartKey_ESP32C3/inputs_rf_serial.h" "acceptOriginalKey(now);"
check_contains "Motor C3 tombol 4 rolling bisa mematikan mesin" "firmware/Sarama_SmartKey_ESP32C3/inputs_rf_serial.h" "if (rfTombol4BolehMatikan()) {"
check_contains "Mobil sensor getar menghitung pulsa" "firmware/Sarama_CarSmartKey_ESP32C3/inputs_rf_serial.h" "getarTerdeteksi(now, pantauGetar, getarAktif)"
check_contains "Mobil sakelar sensor getar" "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h" "fitur/getar/off"
for K in FINDER_BURST_GAP_MS FINDER_TOTAL_BURSTS; do
  check_eq "${K} (Mobil == Motor C3)" "$(extract_const_num "$CAR_CFG" "$K")" "$(extract_const_num "$MOTOR_CFG" "$K")"
  check_eq "${K} (ESP8266 == Motor C3)" "$(extract_const_num "$ESP8266_CFG" "$K")" "$(extract_const_num "$MOTOR_CFG" "$K")"
done
check_contains "Mobil Cari sama untuk aplikasi & remote" "firmware/Sarama_CarSmartKey_ESP32C3/inputs_rf_serial.h" "aksiCariMobil();"
check_contains "Mobil tombol 4 hanya saat diam" "firmware/Sarama_CarSmartKey_ESP32C3/inputs_rf_serial.h" "if (bolehMatikanDariLuar()) {"
check_absent() {
  local label="$1"
  local pattern="$2"
  local file="$3"
  if grep -qE "$pattern" "$file"; then
    echo "FAIL: ${label} masih ditemukan ('${pattern}' di ${file})"
    FAIL=1
  else
    echo "OK:   ${label} sudah dihapus"
  fi
}
check_absent "Motor C3 fitur/cutoff_begal dihapus" 'fitur/cutoff_begal' "firmware/Sarama_SmartKey_ESP32C3/motor_commands.h"
check_absent "Motor C3 fitur/pinjam dihapus" 'fitur/pinjam' "firmware/Sarama_SmartKey_ESP32C3/motor_commands.h"
check_absent "Motor C3 fitur/pin_tamu dihapus" 'fitur/pin_tamu' "firmware/Sarama_SmartKey_ESP32C3/motor_commands.h"
check_contains "Motor C3 fitur/keyless/buka tersedia" "firmware/Sarama_SmartKey_ESP32C3/motor_commands.h" "fitur/keyless/buka"
check_contains "Motor C3 fitur/keyless/penuh tersedia" "firmware/Sarama_SmartKey_ESP32C3/motor_commands.h" "fitur/keyless/penuh"
check_absent "Motor C3 fitur/rf_tanpa_hp/on/<jam> dihapus" 'fitur/rf_tanpa_hp/on/' "firmware/Sarama_SmartKey_ESP32C3/motor_commands.h"
check_absent "Motor C3 wifi/off dihapus" 'wifi/off' "firmware/Sarama_SmartKey_ESP32C3/motor_commands.h"
check_absent "Mobil fitur/cutoff_begal dihapus" 'fitur/cutoff_begal' "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h"
check_absent "Mobil fitur/pinjam dihapus" 'fitur/pinjam' "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h"
check_absent "Mobil fitur/pin_tamu dihapus" 'fitur/pin_tamu' "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h"
check_absent "Mobil fitur/rf_tanpa_hp/on/<jam> dihapus" 'fitur/rf_tanpa_hp/on/' "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h"
check_absent "access_pass.h validPassHours dihapus" 'validPassHours' "firmware/Sarama_SmartKey_ESP32C3/access_pass.h"
check_absent "Mobil fitur/batas_mesin/off dihapus" 'fitur/batas_mesin/off' "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h"
check_absent "Mobil servis/interval dihapus" 'servis/interval' "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h"
check_absent "Mobil wifi/off dihapus" 'wifi/off' "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h"
check_absent "Mobil HIJACK_CUT dihapus" 'HIJACK_CUT' "firmware/Sarama_CarSmartKey_ESP32C3/inputs_rf_serial.h"
check_absent "Motor C3 cutEngineForTheft dihapus" 'cutEngineForTheft' "firmware/Sarama_SmartKey_ESP32C3/theft_guard.h"
check_absent "ESP8266 cutEngineForTheft dihapus" 'cutEngineForTheft' "firmware/Sarama_SmartKey/theft_guard.h"
for F in motor_commands.h:Sarama_SmartKey_ESP32C3 car_actions.h:Sarama_CarSmartKey_ESP32C3; do
  check_contains "Rekam remote lewat semua jalur (${F##*:})" "firmware/${F##*:}/${F%%:*}" '"rflearn/"'
done
for J in ws_protocol.h web_ota_routes.h; do
  for FW_DIR in Sarama_SmartKey Sarama_SmartKey_ESP32C3; do
    check_contains "${FW_DIR} ${J} memakai daftar perintah bersama" "firmware/${FW_DIR}/${J}" "jalankanPerintahMotor("
  done
done
check_contains "Motor C3 ble_protocol.h memakai daftar perintah bersama" "firmware/Sarama_SmartKey_ESP32C3/ble_protocol.h" "jalankanPerintahMotor("
check_contains "Motor C3 remote rampasan tidak bisa membuka" "firmware/Sarama_SmartKey_ESP32C3/inputs_rf_serial.h" "!rfLockedOut() &&"
check_contains "Mobil remote rampasan tidak bisa membuka" "firmware/Sarama_CarSmartKey_ESP32C3/inputs_rf_serial.h" "!rfLockedOut() &&"
check_contains "Motor C3 remote wajib dengan HP" "firmware/Sarama_SmartKey_ESP32C3/inputs_rf_serial.h" "rfTanpaHpBoleh(rfPacketRolling) || ownerPhoneNear()"
check_contains "Mobil remote wajib dengan HP" "firmware/Sarama_CarSmartKey_ESP32C3/inputs_rf_serial.h" "rfTanpaHpBoleh(rfPacketRolling) || carOwnerNear()"
check_contains "Mobil start wajib HP pemilik/PIN" "firmware/Sarama_CarSmartKey_ESP32C3/inputs_rf_serial.h" "carStartAuthorized(now)"
for FW_DIR in Sarama_SmartKey Sarama_SmartKey_ESP32C3; do
  check_contains "${FW_DIR} keyless diputuskan di satu tempat" "firmware/${FW_DIR}/${FW_DIR}.ino" "updateKeyless(now);"
  check_contains "${FW_DIR} keylessStart aktif di keyless_motor.h" "firmware/${FW_DIR}/keyless_motor.h" "keylessStart"
  check_contains "${FW_DIR} status mengirim keylessStart" "firmware/${FW_DIR}/ws_protocol.h" "keylessStart"
  check_contains "${FW_DIR} status mengirim hasil uji standar" "firmware/${FW_DIR}/ws_protocol.h" "standTest"
done
check_contains "Mobil keyless diputuskan di satu tempat" "firmware/Sarama_CarSmartKey_ESP32C3/Sarama_CarSmartKey_ESP32C3.ino" "updateKeylessMobil(millis());"
check_contains "Mobil keyless pintu tetap wajib hpPergi & blokir robberyLock" "firmware/Sarama_CarSmartKey_ESP32C3/keyless_mobil.h" "if (!hpPergi || dekatTik < KEYLESS_DEKAT_TIK || robberyLock) return;"
if grep -q '"jok/buka"' "firmware/Sarama_SmartKey_ESP32C3/motor_commands.h"; then
  echo "FAIL: perintah jok/buka masih ada di motor_commands.h"
  FAIL=1
else
  echo "OK:   perintah jok/buka sudah dihapus dari motor_commands.h"
fi
for FW_DIR in Sarama_SmartKey Sarama_SmartKey_ESP32C3 Sarama_CarSmartKey_ESP32C3; do
  check_contains "${FW_DIR} upload OTA bertanda tangan" "firmware/${FW_DIR}/web_ota_routes.h" '"/cmd/ota", HTTP_POST'
done
check_contains "Kode Perangkat minimal 8 karakter (shared_utils.h bersama)" "firmware/Sarama_SmartKey_ESP32C3/shared_utils.h" "len < 8 || len > 20"
check_contains "Motor C3 serial change marks emergencyPinDirty" "firmware/Sarama_SmartKey_ESP32C3/web_ota_routes.h" "emergencyPinDirty = true;"

# 9. Kunci Ponsel Anti-Kloning (Ganti HP / HP Cadangan)
for FW_DIR in Sarama_SmartKey Sarama_SmartKey_ESP32C3 Sarama_CarSmartKey_ESP32C3; do
  check_contains "${FW_DIR} menolak ponsel tidak terdaftar (PHONE_LOCKED)" "firmware/${FW_DIR}/ws_protocol.h" "PHONE_LOCKED"
  check_contains "${FW_DIR} PIN Darurat membuka jendela ganti HP" "firmware/${FW_DIR}/inputs_rf_serial.h" "phoneOpenRecoveryWindow(now)"
  check_contains "${FW_DIR} reset menghapus kunci ponsel lama" "firmware/${FW_DIR}/web_ota_routes.h" "phoneClearAll();"
done
for F in Sarama_SmartKey/motor_commands.h Sarama_SmartKey_ESP32C3/motor_commands.h Sarama_CarSmartKey_ESP32C3/car_actions.h; do
  check_contains "${F%%/*} perintah hp/izinkan/ganti" "firmware/$F" "hp/izinkan/ganti"
  check_contains "${F%%/*} perintah hp/izinkan/cadangan" "firmware/$F" "hp/izinkan/cadangan"
  check_contains "${F%%/*} perintah hp/hapus/2" "firmware/$F" "hp/hapus/2"
done
for FW_DIR in Sarama_SmartKey Sarama_SmartKey_ESP32C3; do
  check_contains "${FW_DIR} failsafe Wi-Fi wajib sesi terverifikasi" "firmware/${FW_DIR}/wifi_manager.h" "wifiOwnerAuthed"
  check_contains "${FW_DIR} serial set memperbarui mask PIN tamu" "firmware/${FW_DIR}/serial_cli.h" "accessPassSave();"
  check_contains "${FW_DIR} serial set menghapus kunci ponsel lama" "firmware/${FW_DIR}/serial_cli.h" "phoneClearAll();"
done

# 10. Tanda tangan per perintah (cmdSig) & guard power-on ESP8266
check_contains "ESP8266 trip_restore menolak power_on" "firmware/Sarama_SmartKey/trip_restore.h" 'strcmp(lastResetReasonCode, "power_on") != 0'
check_contains "phone_keys.h memiliki sessionDeriveKey" "firmware/Sarama_SmartKey_ESP32C3/phone_keys.h" "sessionDeriveKey("
check_contains "phone_keys.h memiliki sessionVerifyAndUnwrapCmd" "firmware/Sarama_SmartKey_ESP32C3/phone_keys.h" "sessionVerifyAndUnwrapCmd("
for FW_DIR in Sarama_SmartKey Sarama_SmartKey_ESP32C3 Sarama_CarSmartKey_ESP32C3; do
  check_contains "${FW_DIR} WS challenge mengumumkan cmdSig" "firmware/${FW_DIR}/ws_protocol.h" 'cmdSig\\":true'
  check_contains "${FW_DIR} WS memverifikasi tanda tangan perintah" "firmware/${FW_DIR}/ws_protocol.h" "sessionVerifyAndUnwrapCmd("
done
for FW_DIR in Sarama_SmartKey_ESP32C3 Sarama_CarSmartKey_ESP32C3; do
  check_contains "${FW_DIR} BLE challenge mengumumkan cmdSig" "firmware/${FW_DIR}/ble_protocol.h" 'cmdSig\\":true'
  check_contains "${FW_DIR} BLE memverifikasi tanda tangan perintah" "firmware/${FW_DIR}/ble_protocol.h" "sessionVerifyAndUnwrapCmd("
done

# 11. Mode Panic (30 dtk) & Hazard Otomatis Saat Pintu Dibuka (Mobil)
for F in Sarama_SmartKey/motor_commands.h Sarama_SmartKey_ESP32C3/motor_commands.h Sarama_CarSmartKey_ESP32C3/car_actions.h; do
  check_contains "${F%%/*} perintah keamanan/panic" "firmware/$F" "keamanan/panic"
done
check_contains "Mobil perintah fitur/hazard_pintu/on" "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h" "fitur/hazard_pintu/on"
check_contains "Mobil perintah fitur/hazard_pintu/off" "firmware/Sarama_CarSmartKey_ESP32C3/car_actions.h" "fitur/hazard_pintu/off"

if [ "$FAIL" -ne 0 ]; then
  echo "ERROR: Ditemukan ketidaksinkronan konfigurasi/protokol firmware!"
  exit 1
fi

echo "ALL CHECKS PASSED."
