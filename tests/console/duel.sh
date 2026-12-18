#!/bin/bash
# Exercise the installed board APK's real player selection and match logic without a camera.
set -euo pipefail
cd "$(dirname "$0")/../.."
. tests/console/board.sh
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"
sdk="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
apk=build/board/xeo-half-duel-board.apk
installed=$(board shell pm path com.xeo.games.halfduel.board | sed -n 's/^package://p')
[[ -n "$installed" && "$(board shell sha256sum "$installed" | cut -c1-64)" = "$(shasum -a 256 "$apk" | cut -c1-64)" ]] ||
    { echo "Install $apk first" >&2; exit 1; }
out=$(mktemp -d "$PWD/build/duel.XXXXXX")
remote="/data/local/tmp/${out##*/}.jar"
trap 'board shell rm -f "$remote"; rm -rf "$out"' EXIT
javac --release 11 -cp "$sdk/platforms/android-36.1/android.jar" -d "$out/classes" sdk/java/Motion.java shared/sport/{PositionGuide,StanceFrame}.java shared/tracked/half/{Api,DuelRecovery}.java tests/console/DuelCheck.java
"$sdk/build-tools/37.0.0/d8" --lib "$sdk/platforms/android-36.1/android.jar" --classpath "$out/classes" \
    --min-api 29 --output "$out/test.jar" "$out/classes/com/xeo/DuelCheck.class"
board push "$out/test.jar" "$remote"
board shell "CLASSPATH=$remote:$installed app_process /system/bin com.xeo.DuelCheck"
