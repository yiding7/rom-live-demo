#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
TOOLS="$SDK/build-tools/37.0.0"
JAR="$SDK/platforms/android-36.1/android.jar"
NDK="$SDK/ndk/27.3.13750724"
CMAKE="$SDK/cmake/3.31.6/bin"
for f in "$JAR" "$TOOLS/d8" "$NDK/build/cmake/android.toolchain.cmake" "$CMAKE/cmake" "$CMAKE/ninja" "$JAVA_HOME/bin/javac"; do
  [ -f "$f" ] || { echo "Missing $f" >&2; exit 1; }
done
mkdir -p build .local
./prepare-pose.sh
OUT="$(mktemp -d "$PWD/build/apk.XXXXXX")"
trap 'rm -rf "$OUT"' EXIT
"$CMAKE/cmake" -S app/cpp -B build/native -G Ninja \
  -DCMAKE_MAKE_PROGRAM="$CMAKE/ninja" -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-29 -DCMAKE_BUILD_TYPE=Debug
"$CMAKE/cmake" --build build/native
"$TOOLS/aapt2" compile --dir app/res -o "$OUT/res.zip"
"$TOOLS/aapt2" link -I "$JAR" --manifest app/AndroidManifest.xml -o "$OUT/app.apk" "$OUT/res.zip"
mkdir -p "$OUT/classes" "$OUT/lib/arm64-v8a"
javac --release 11 -encoding UTF-8 -classpath "$JAR" -d "$OUT/classes" app/java/*.java
jar cf "$OUT/classes.jar" -C "$OUT/classes" .
"$TOOLS/d8" --lib "$JAR" --min-api 29 --output "$OUT" "$OUT/classes.jar"
cp build/native/libromprobe.so build/native/librompose.so .local/pose/librknnrt.so "$OUT/lib/arm64-v8a/"
mkdir -p "$OUT/assets"
cp .local/pose/{bus.jpg,pose.rknn,LICENSE-runtime,LICENSE-model-repo} "$OUT/assets/"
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
