#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
version=$(<VERSION)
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
./prepare-face.sh
OUT="$(mktemp -d "$PWD/build/aar.XXXXXX")"
trap 'rm -rf "$OUT"' EXIT
"$CMAKE/cmake" -S app/cpp -B build/native -G Ninja \
  -DCMAKE_MAKE_PROGRAM="$CMAKE/ninja" -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-29 -DCMAKE_BUILD_TYPE=Debug
"$CMAKE/cmake" --build build/native
mkdir -p "$OUT/classes" "$OUT/jni/arm64-v8a" "$OUT/assets"
javac --release 11 -encoding UTF-8 -classpath "$JAR:.local/face/*" -d "$OUT/classes" \
  app/java/{Alignment,Capture,LivePose,PlayerTracker,PoseEngine,PoseMap,HandContact,PitchAssist}.java app/java/Face*.java sdk/java/*.java
for lib in .local/face/tensorflow-lite{,-api}.jar; do
  unzip -qo "$lib" 'org/*' -d "$OUT/classes"
done
jar --create --file "$OUT/classes.jar" --date=2026-12-15T00:00:00Z -C "$OUT/classes" .
unzip -p .local/face/tensorflow-lite.aar jni/arm64-v8a/libtensorflowlite_jni.so > "$OUT/jni/arm64-v8a/libtensorflowlite_jni.so"
cp .local/face/face_landmark.tflite "$OUT/assets/"
unzip -p .local/face/tensorflow-lite.aar LICENSE > "$OUT/assets/LICENSE-tflite"
cp build/native/libromprobe.so build/native/librompose.so .local/pose/librknnrt.so "$OUT/jni/arm64-v8a/"
cp .local/pose/{pose.rknn,LICENSE-runtime,LICENSE-model-repo} "$OUT/assets/"
cp sdk/{AndroidManifest.xml,proguard.txt} "$OUT/"
(cd "$OUT" && export TZ=UTC && find AndroidManifest.xml proguard.txt classes.jar jni assets -type f -exec touch -t 202612150000 {} + && find AndroidManifest.xml proguard.txt classes.jar jni assets -type f | LC_ALL=C sort | zip -Xq motion.aar -@)
mv "$OUT/motion.aar" "build/rom-motion-${version}.aar"
echo "OK  build/rom-motion-${version}.aar"
