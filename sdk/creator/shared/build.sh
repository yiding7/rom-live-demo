#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
TOOLS="${XEO_TOOLS:-$SDK/build-tools/37.0.0}"
JAR="${XEO_JAR:-$SDK/platforms/android-36.1/android.jar}"
app=${1:-all}
if [[ ! "$app" =~ ^[a-z][a-z0-9-]*$ ]] || ! python3 -B shared/catalog.py | grep -Fx "$app" >/dev/null; then
  echo "Choose a game ID from games/catalog.json, e.g. star-scoop" >&2
  exit 2
fi
mkdir -p build
out="$(mktemp -d "$PWD/build/xeo.XXXXXX")"
trap 'rm -rf "$out"' EXIT
mkdir -p "$out"/{assets,classes,lib/arm64-v8a}
cp -R shared/res "$out/"
cp shared/brand/*{ttf,txt} "$out/assets/"
python3 -B shared/manifest.py "$out" "$app"
python3 shared/audio/compose.py "$out/assets"
dir="games/$app"
cp shared/covers/"$app".jpg "$out/assets/cover.jpg"
extra=(shared/game/*.java shared/sport/*.java)
if [ -d "$dir/assets" ]; then cp -R "$dir/assets/." "$out/assets/"; fi
bash sdk/verify-game.sh
unzip -q build/rom-motion-0.2.0.aar -d "$out/motion"
cp -R "$out/motion/assets/." "$out/assets/"
cp "$out/motion/jni/arm64-v8a/"*.so "$out/lib/arm64-v8a/"
deps=("$out/motion/classes.jar")
cp shared/sport/*.{vert,frag} "$out/assets/"
"$TOOLS/aapt2" compile --dir "$out/res" -o "$out/res.zip"
"$TOOLS/aapt2" link -I "$JAR" --manifest "$out/AndroidManifest.xml" -o "$out/base.apk" "$out/res.zip"
javac --release 11 -encoding UTF-8 -classpath "$JAR:${deps[*]-}" -d "$out/classes" shared/java/*.java "$dir"/java/*.java ${extra[@]+"${extra[@]}"}
jar cf "$out/game.jar" -C "$out/classes" .
"$TOOLS/d8" --lib "$JAR" --min-api 29 --output "$out" "$out/game.jar" ${deps[@]+"${deps[@]}"}
(cd "$out" && zip -q -0 -r base.apk classes.dex assets lib)
"$TOOLS/zipalign" -P 16 -f 4 "$out/base.apk" "$out/aligned.apk"
if [ ! -f .local/debug.keystore ]; then
  umask 077
  mkdir -p .local
  keytool -genkeypair -keystore .local/debug.keystore -alias androiddebugkey -storepass android -keypass android -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=ROM Live Local Debug"
fi
"$TOOLS/apksigner" sign --ks .local/debug.keystore --ks-pass pass:android --out "$out/signed.apk" "$out/aligned.apk"
"$TOOLS/apksigner" verify "$out/signed.apk"
mv "$out/signed.apk" "build/xeo-$app.apk"
echo "OK build/xeo-$app.apk"
