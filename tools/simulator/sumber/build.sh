#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
FW=../../../firmware
for x in "motor Sarama_SmartKey_ESP32C3 MOTOR motor" "car Sarama_CarSmartKey_ESP32C3 MOBIL mobil"; do
  set -- $x
  python3 -m ziglang c++ -target wasm32-wasi -std=gnu++17 -Oz -w -fno-exceptions -fno-rtti -Iinc -I. -I"$FW/$2" "$1.cpp" -o "$1.wasm" -mexec-model=reactor -s
  { echo "// Firmware $4 asli Autora, dikompilasi ke WebAssembly lalu disandikan base64."
    echo "const FIRMWARE_$3 = '$(base64 < "$1.wasm" | tr -d '\n')';"; } > "../firmware-$4.js"
done
node test.js
node papan-uji.js          # papan PCB: rumus, jaringan, dan relay
node fungsi-mobil.js        # setiap fungsi mobil: aplikasi, remote, sensor
node fungsi-motor.js        # setiap fungsi motor: aplikasi, remote, kunci, stang, sensor
node sinkron.js 400 14      # status di HP = kondisi nyata, urutan perintah acak
node sinkron.js 100 10 23   # sama, dengan potongan Bluetooth yang hilang
rm -f motor.wasm car.wasm
