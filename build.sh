#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
TOOLS="$SDK/build-tools/37.0.0"
JAR="$SDK/platforms/android-36.1/android.jar"
if [ ! -f build/rom-motion-0.1.0.aar ]; then
  ./sdk/build.sh
else
  ./prepare-pose.sh
fi
./prepare-face.sh
OUT="$(mktemp -d "$PWD/build/apk.XXXXXX")"
trap 'rm -rf "$OUT"' EXIT
unzip -q build/rom-motion-0.1.0.aar -d "$OUT/sdk"
"$TOOLS/aapt2" compile --dir app/res -o "$OUT/res.zip"
"$TOOLS/aapt2" link -I "$JAR" --manifest app/AndroidManifest.xml -o "$OUT/app.apk" "$OUT/res.zip"
mkdir -p "$OUT/classes"
javac --release 11 -encoding UTF-8 -classpath "$JAR:$OUT/sdk/classes.jar:.local/face/*" -d "$OUT/classes" \
  app/java/{MainActivity,PoseActivity,PoseOverlay,HandContact,PitchAssist}.java app/java/Face*.java
jar cf "$OUT/classes.jar" -C "$OUT/classes" .
"$TOOLS/d8" --lib "$JAR" --min-api 29 --output "$OUT" "$OUT/classes.jar" "$OUT/sdk/classes.jar" .local/face/tensorflow-lite{,-api}.jar
mv "$OUT/sdk/jni" "$OUT/lib"
mv "$OUT/sdk/assets" "$OUT/assets"
unzip -p .local/face/tensorflow-lite.aar jni/arm64-v8a/libtensorflowlite_jni.so > "$OUT/lib/arm64-v8a/libtensorflowlite_jni.so"
unzip -p .local/face/tensorflow-lite.aar LICENSE > "$OUT/assets/LICENSE-tflite"
cp .local/face/face_landmark.tflite .local/pose/bus.jpg "$OUT/assets/"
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
