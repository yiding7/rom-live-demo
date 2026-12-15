#!/bin/bash
# Build just the instrumented tests, leaving the deployed ROM Live APK untouched.
set -euo pipefail
cd "$(dirname "$0")/../.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
TOOLS="$SDK/build-tools/37.0.0"
JAR="$SDK/platforms/android-36.1/android.jar"
./prepare-face.sh
mkdir -p build
OUT="$(mktemp -d "$PWD/build/test.XXXXXX")"
trap 'rm -rf "$OUT"' EXIT
"$TOOLS/aapt2" link -I "$JAR" --manifest tests/device/AndroidManifest.xml -o "$OUT/test.apk"
mkdir -p "$OUT/classes" "$OUT/target"
javac --release 11 -encoding UTF-8 -classpath "$JAR:.local/face/*" -d "$OUT/target" app/java/*.java sdk/java/*.java
javac --release 11 -encoding UTF-8 -classpath "$JAR:$OUT/target:.local/face/*" -d "$OUT/classes" tests/device/*.java tests/PlayerTrackerTest.java
jar cf "$OUT/test.jar" -C "$OUT/classes" .
"$TOOLS/d8" --lib "$JAR" --classpath "$OUT/target" --min-api 29 --output "$OUT" "$OUT/test.jar"
(cd "$OUT" && zip -q -0 test.apk classes.dex)
"$TOOLS/zipalign" -f 4 "$OUT/test.apk" "$OUT/aligned.apk"
"$TOOLS/apksigner" sign --ks .local/debug.keystore --ks-pass pass:android --out "$OUT/signed.apk" "$OUT/aligned.apk"
mv "$OUT/signed.apk" build/pose-check.apk
