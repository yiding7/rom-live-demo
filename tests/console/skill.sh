#!/bin/bash
# Build the sample and its two-category Launcher entry in an isolated copy.
set -euo pipefail
cd "$(dirname "$0")/../.."
version=$(<VERSION)
./sdk/verify-game.sh
out="$(mktemp -d "$PWD/build/skill.XXXXXX")"
trap 'rm -rf "$out"' EXIT
mkdir -p "$out"/{games,build,sdk}
cp -R VERSION shared launcher "$out/"
cp games/catalog.json "$out/games/"
cp sdk/verify-game.sh "sdk/rom-motion-${version}.sha256" "$out/sdk/"
cp "build/rom-motion-${version}.aar" "$out/build/"
tool="$PWD/sdk/skills/xeo-motion/scripts/create_game.py"
cd "$out"
python3 -B "$tool" echo-beat --name 'Echo Beat' --category Action --category Sports --cover shared/covers/x-dash.jpg
if python3 -B "$tool" echo-beat --name Duplicate --category Party --cover shared/covers/x-dash.jpg 2>/dev/null; then exit 1; fi
./shared/build.sh echo-beat
./shared/build.sh launcher
unzip -Z1 build/xeo-launcher.apk | grep -Fx assets/echo-beat.jpg
echo "PASS isolated skill game and launcher build"
