#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
version=$(<VERSION)
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
TOOLS="$SDK/build-tools/37.0.0"
JAR="$SDK/platforms/android-36.1/android.jar"
if [ ! -f "build/rom-motion-${version}.aar" ]; then
  ./sdk/build.sh
else
  ./prepare-pose.sh
fi
./prepare-face.sh
OUT="$(mktemp -d "$PWD/build/apk.XXXXXX")"
trap 'rm -rf "$OUT"' EXIT
unzip -q "build/rom-motion-${version}.aar" -d "$OUT/sdk"
"$TOOLS/aapt2" compile --dir app/res -o "$OUT/res.zip"
"$TOOLS/aapt2" link -I "$JAR" --manifest app/AndroidManifest.xml --version-name "$version" -o "$OUT/app.apk" "$OUT/res.zip"
mkdir -p "$OUT/classes"
printf 'package dev.romlive.debug; final class Release { static final String VERSION = "%s"; }\n' "$version" > "$OUT/Release.java"
javac --release 11 -encoding UTF-8 -classpath "$JAR:$OUT/sdk/classes.jar" -d "$OUT/classes" \
  "$OUT/Release.java" app/java/{MainActivity,PoseActivity,PoseOverlay}.java
jar cf "$OUT/classes.jar" -C "$OUT/classes" .
"$TOOLS/d8" --lib "$JAR" --min-api 29 --output "$OUT" "$OUT/classes.jar" "$OUT/sdk/classes.jar"
mv "$OUT/sdk/jni" "$OUT/lib"
mv "$OUT/sdk/assets" "$OUT/assets"
cp .local/pose/bus.jpg "$OUT/assets/"
(cd "$OUT" && zip -q -0 app.apk classes.dex lib/arm64-v8a/*.so assets/*)
"$TOOLS/zipalign" -P 16 -f 4 "$OUT/app.apk" "$OUT/aligned.apk"
KEY=.local/debug.keystore
if [ ! -f "$KEY" ]; then
  (umask 077; keytool -genkeypair -keystore "$KEY" -alias androiddebugkey -storepass android \
    -keypass android -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=ROM Live Local Debug")
fi
"$TOOLS/apksigner" sign --ks "$KEY" --ks-pass pass:android --out "$OUT/debug.apk" "$OUT/aligned.apk"
"$TOOLS/apksigner" verify --verbose "$OUT/debug.apk"
mv "$OUT/debug.apk" build/rom-live-debug.apk
echo "OK  build/rom-live-debug.apk"
