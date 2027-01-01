#!/usr/bin/env bash
set -euo pipefail

# Idempotent environment setup for AUTORA (Android, Firmware ESP8266/ESP32-C3,
# WASM Simulator, Hardware KiCad 7, and Firebase Website).

# 1. Prepare ~/.bashrc for non-interactive shells and persist exports
mkdir -p "$HOME/.local/bin"
if [ -f "$HOME/.bashrc" ]; then
  sed -i '/case \$- in/,/esac/d' "$HOME/.bashrc" 2>/dev/null || true
else
  touch "$HOME/.bashrc"
fi

for line in \
  'export PATH="$HOME/.local/bin:$PATH"' \
  'export ANDROID_HOME=/opt/android-sdk' \
  'export ANDROID_SDK_ROOT=/opt/android-sdk' \
  'export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64' \
  'export FREEROUTING_JAR="$HOME/.local/share/freerouting/freerouting.jar"'; do
  grep -qxF "$line" "$HOME/.bashrc" || echo "$line" >> "$HOME/.bashrc"
done

export PATH="$HOME/.local/bin:$PATH"
export ANDROID_HOME=/opt/android-sdk
export ANDROID_SDK_ROOT=/opt/android-sdk
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export FREEROUTING_JAR="$HOME/.local/share/freerouting/freerouting.jar"

# 2. Hardware PCB & PDF/SVG system packages (KiCad 7, rsvg-convert, poppler, pyserial)
if ! dpkg -s kicad librsvg2-bin poppler-utils python3-serial >/dev/null 2>&1; then
  sudo DEBIAN_FRONTEND=noninteractive apt-get update
  sudo DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    kicad librsvg2-bin poppler-utils python3-serial
fi

# Expose system KiCad pcbnew to pyenv python3 without shadowing pyenv packages
SITE_DIR="$(python3 -c 'import site; print(site.getsitepackages()[0])' 2>/dev/null || true)"
if [ -n "$SITE_DIR" ] && [ -d "$SITE_DIR" ] && [ -w "$SITE_DIR" ] && [ -d "/usr/lib/python3/dist-packages" ]; then
  PTH_FILE="$SITE_DIR/kicad-dist-packages.pth"
  if [ ! -f "$PTH_FILE" ] || ! grep -qxF "/usr/lib/python3/dist-packages" "$PTH_FILE"; then
    echo "/usr/lib/python3/dist-packages" > "$PTH_FILE"
  fi
fi

# 2b. Freerouting 1.9.0 (PCB autorouter) + headless-safe wrapper
FREEROUTING_DIR="$HOME/.local/share/freerouting"
FREEROUTING_URL="https://github.com/freerouting/freerouting/releases/download/v1.9.0/freerouting-1.9.0.jar"
mkdir -p "$FREEROUTING_DIR"
if [ ! -s "$FREEROUTING_JAR" ]; then
  TMP_JAR="$(mktemp "$FREEROUTING_DIR/freerouting.jar.XXXXXX")"
  if curl -fsSL "$FREEROUTING_URL" -o "$TMP_JAR"; then
    mv -f "$TMP_JAR" "$FREEROUTING_JAR"
  else
    rm -f "$TMP_JAR"
    echo "ERROR: Failed to download Freerouting 1.9.0" >&2
    exit 1
  fi
fi

FREEROUTING_BIN="$HOME/.local/bin/freerouting"
cat > "$FREEROUTING_BIN" <<'EOF'
#!/usr/bin/env bash
set -euo pipefail
JAR="${FREEROUTING_JAR:-$HOME/.local/share/freerouting/freerouting.jar}"
if [ -z "${DISPLAY:-}" ] && command -v xvfb-run >/dev/null 2>&1; then
  exec xvfb-run -a java -jar "$JAR" "$@"
fi
exec java -jar "$JAR" "$@"
EOF
chmod +x "$FREEROUTING_BIN"

# 3. Arduino CLI
if ! command -v arduino-cli >/dev/null 2>&1; then
  curl -fsSL https://raw.githubusercontent.com/arduino/arduino-cli/master/install.sh | BINDIR="$HOME/.local/bin" sh
fi

# 4. Ensure both ESP8266 & ESP32 board manager URLs are configured
ARDUINO_CFG="$HOME/.arduino15/arduino-cli.yaml"
if [ ! -f "$ARDUINO_CFG" ]; then
  arduino-cli config init --overwrite
fi

ESP8266_URL="https://arduino.esp8266.com/stable/package_esp8266com_index.json"
ESP32_URL="https://espressif.github.io/arduino-esp32/package_esp32_index.json"
for url in "$ESP8266_URL" "$ESP32_URL"; do
  if ! grep -qF "$url" "$ARDUINO_CFG" 2>/dev/null; then
    arduino-cli config add board_manager.additional_urls "$url"
  fi
done

# 5. Install exact CI firmware cores if missing
CORE_LIST="$(arduino-cli core list 2>/dev/null || true)"
MISSING_CORES=()
if ! printf '%s\n' "$CORE_LIST" | grep -qE '^esp8266:esp8266[[:space:]]+3\.1\.2([[:space:]]|$)'; then
  MISSING_CORES+=("esp8266:esp8266@3.1.2")
fi
if ! printf '%s\n' "$CORE_LIST" | grep -qE '^esp32:esp32[[:space:]]+3\.1\.1([[:space:]]|$)'; then
  MISSING_CORES+=("esp32:esp32@3.1.1")
fi

if [ "${#MISSING_CORES[@]}" -gt 0 ]; then
  arduino-cli core update-index
  for core in "${MISSING_CORES[@]}"; do
    CORE_OK=0
    for attempt in 1 2 3; do
      if arduino-cli core install "$core"; then
        CORE_OK=1
        break
      fi
      echo "Retry $attempt installing $core..."
      sleep 5
    done
    if [ "$CORE_OK" -ne 1 ]; then
      echo "ERROR: Failed to install $core after 3 attempts" >&2
      exit 1
    fi
  done
fi

# 6. Install exact CI Arduino libraries if missing
LIB_LIST="$(arduino-cli lib list 2>/dev/null || true)"
install_lib() {
  local spec="$1"
  local pattern="$2"
  if ! printf '%s\n' "$LIB_LIST" | grep -qE "$pattern"; then
    arduino-cli lib install "$spec"
  fi
}

install_lib "WebSockets@2.7.2" '^WebSockets[[:space:]]+2\.7\.2([[:space:]]|$)'
install_lib "rc-switch@2.6.4" '^rc-switch[[:space:]]+2\.6\.4([[:space:]]|$)'
install_lib "NimBLE-Arduino@2.2.3" '^NimBLE-Arduino[[:space:]]+2\.2\.3([[:space:]]|$)'

# 7. Python tools (simulator ziglang & pyserial)
ZIG_VER="$(python3 -m ziglang version 2>/dev/null || true)"
if [ "$ZIG_VER" != "0.17.1" ]; then
  python3 -m pip install --quiet ziglang==0.17.1
fi
if ! python3 -c "import serial" >/dev/null 2>&1; then
  python3 -m pip install --quiet pyserial
fi

# 8. Website CLI (firebase-tools)
if ! command -v firebase >/dev/null 2>&1; then
  npm install -g firebase-tools
fi

# 9. Android SDK components (API 36.1 & Build-Tools 36.0.0)
if command -v sdkmanager >/dev/null 2>&1; then
  if [ ! -d "/opt/android-sdk/platforms/android-36.1" ] || [ ! -d "/opt/android-sdk/build-tools/36.0.0" ]; then
    yes | sdkmanager --licenses >/dev/null 2>&1 || true
    sdkmanager "platforms;android-36.1" "build-tools;36.0.0"
  fi
fi

echo "AUTORA environment setup complete."
