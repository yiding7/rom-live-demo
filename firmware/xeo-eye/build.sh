#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
home="$PWD/.local/xeo-eye"
venv="$PWD/.local/xeo-eye-venv"
out="$PWD/build/xeo-eye"
commit=2fe02fa63a3a9709b8da858d5d77ff2a733129ae
vendor="$home/ESP32-C3-LCD-0.71-$commit/Arduino"
export PATH="$venv/bin:$home:$PATH"
export ARDUINO_DIRECTORIES_DATA="$home/data" ARDUINO_DIRECTORIES_USER="$home/user"
export ARDUINO_BOARD_MANAGER_ADDITIONAL_URLS=https://espressif.github.io/arduino-esp32/package_esp32_index.json
export ARDUINO_NETWORK_CONNECTION_TIMEOUT=300s
core="$home/data/packages/esp32/hardware/esp32/2.0.17"
mkdir -p "$home" "$out"
fetch() {
    if [ ! -f "$1" ]; then
        curl -fsSL --retry 3 "$2" -o "$1.part"
        mv "$1.part" "$1"
    fi
    echo "$3  $1" | shasum -a 256 -c -
}
if [ "${1:-}" = prepare ]; then
    test "$(uname -sm)" = "Darwin arm64"
    [ -x "$venv/bin/python" ] || python3 -m venv "$venv"
    "$venv/bin/python" -m pip install esptool==5.7.0 pyserial==3.5
    fetch "$home/cli.tar.gz" https://downloads.arduino.cc/arduino-cli/arduino-cli_1.3.1_macOS_ARM64.tar.gz 723f8ddaf4875e87a20380c88c15ff9d55916c3c80cb432f1f980ea32cec2341
    tar -xzf "$home/cli.tar.gz" -C "$home" arduino-cli
    fetch "$home/pinned.zip" "https://codeload.github.com/waveshareteam/ESP32-C3-LCD-0.71/zip/$commit" 8c3dbfa555e19598ab2fa66dc9b5f17345c182f3c4595ac9aea64f1769d312d6
    unzip -oq "$home/pinned.zip" '*/Arduino/libraries/TFT_eSPI/*' '*/Arduino/examples/01*/*' '*/Arduino/examples/03*/*' -d "$home"
    if [ ! -d "$core" ]; then
        arduino-cli core update-index
        arduino-cli core install esp32:esp32@2.0.17
    fi
    exit
fi
# Core 2's bundled esptool is Intel-only on macOS. Use the native Python package.
compile() {
    "$home/arduino-cli" compile --fqbn esp32:esp32:esp32c3:CDCOnBoot=cdc,PartitionScheme=huge_app,FlashMode=qio,FlashFreq=80 \
        --build-property "tools.esptool_py.path=$venv/bin" --libraries "$vendor/libraries" \
        --build-path "$out/$(basename "$1")" "$1"
}
if [ "${1:-}" = samples ]; then
    for sketch in "$vendor"/examples/{01*,03*}; do compile "$sketch"; done
    exit
fi
compile firmware/xeo-eye
sed -n 's/^static const char version\[\] = "\([^"]*\)";$/\1/p' firmware/xeo-eye/Eye.h > "$out/VERSION.txt"
test -s "$out/VERSION.txt"
cd "$out"
base=xeo-eye/xeo-eye.ino
esptool --chip esp32c3 merge-bin -o xeo-eye-merged.bin 0 "$base.bootloader.bin" \
    0x8000 "$base.partitions.bin" 0xe000 "$core/tools/partitions/boot_app0.bin" 0x10000 "$base.bin"
shasum -a 256 xeo-eye-merged.bin > xeo-eye-merged.bin.sha256
cat xeo-eye-merged.bin.sha256
