#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
TOOLS="$SDK/build-tools/37.0.0"
JAR="$SDK/platforms/android-36.1/android.jar"
app=${1:-all}
mode=${2:-}
[[ -z "$mode" || "$mode" = --tracked || "$mode" = --board || "$mode" = --from-source ]] || exit 2
if [ "$mode" = --from-source ]; then
  [[ "$app" =~ ^[a-z][a-z0-9-]*$ && -d "games/$app/java" && -f "games/$app/xeo-$app.apk" ]] ||
    { echo "Expected a game with both source and a signed APK" >&2; exit 2; }
fi
if [ "$app" = all ]; then
  if [ "$mode" = --board ]; then
    games=$(python3 -B shared/catalog.py --board)
    for item in $games; do ./shared/build.sh "$item" --board; done
    exit
  fi
  if [ "$mode" = --tracked ]; then
    games=$(python3 -B shared/catalog.py --tracked)
    for item in $games; do ./shared/build.sh "$item" --tracked; done
    exit
  fi
  games=$(python3 -B shared/catalog.py)
  for item in launcher $games; do ./shared/build.sh "$item"; done
  exit
fi
mkdir -p build
out="$(mktemp -d "$PWD/build/xeo.XXXXXX")"
trap 'rm -rf "$out"' EXIT
original="games/$app/xeo-$app.apk"
target="build/xeo-$app.apk"
if [ "$mode" = --from-source ]; then
  # Keep the local signature out of the release and preserve the author's APK.
  mkdir -p build/from-source
  target="build/from-source/xeo-$app.apk"
elif [ "$mode" = --tracked ]; then
  activity=$(python3 -B shared/catalog.py "$app" "$TOOLS" --tracked)
  mkdir -p build/tracked
  target="build/tracked/xeo-$app-tracked.apk"
elif [ "$mode" = --board ]; then
  activity=$(python3 -B shared/catalog.py "$app" "$TOOLS" --board)
  mkdir -p build/board
  target="build/board/xeo-$app-board.apk"
elif [ -f "$original" ]; then
  python3 -B shared/catalog.py "$app" "$TOOLS"
  cp "games/$app/xeo-$app.apk" "$out/signed.apk"
  mv "$out/signed.apk" "build/xeo-$app.apk"
  echo "OK build/xeo-$app.apk (original signature)"
  exit
fi
mkdir -p "$out"/{assets,classes,lib/arm64-v8a}
cp -R shared/res "$out/"
cp shared/brand/*{ttf,txt} "$out/assets/"
python3 -B shared/manifest.py "$out" "$app" "$mode"
if [ "$mode" = --tracked ] || [ "$mode" = --board ]; then
  studio="${ANDROID_STUDIO_HOME:-/Applications/Android Studio.app/Contents}"
  libs=("$studio"/plugins/android/lib/smali-dexlib2-*.jar)
  classpath="${libs[0]}:$studio/lib/module-intellij.libraries.guava.jar"
fi
extra=()
deps=()
dir="games/$app"
if [ "$mode" = --board ] && [ "$app" = half-duel ]; then
  unzip -oq "$original" 'assets/*' 'lib/*' classes.dex -d "$out"
  python3 -B shared/tracked/half_mount.py "$out/classes.dex"
  dir=shared/tracked/half
  mkdir -p "$out/adapter"
  javac -proc:none -cp "$classpath" -d "$out/tool" "$dir/LinkDuel.java"
  javac --release 11 -cp "$JAR" -d "$out/classes" sdk/java/Motion.java shared/sport/{PositionGuide,StanceFrame}.java "$dir/Api.java" "$dir/DuelRecovery.java"
  "$TOOLS/d8" --lib "$JAR" --classpath "$out/classes" --min-api 29 --output "$out/adapter" "$out/classes/com/xeo/"{DuelRecovery,StanceFrame,HalfDuelGame}.class
  java -cp "$out/tool:$classpath" LinkDuel "$out/classes.dex" "$out/adapter/classes.dex" "$out/linked.dex"
  mv "$out/linked.dex" "$out/classes.dex"
elif [ "$app" = launcher ]; then
  dir=launcher
  python3 shared/audio/lobby.py "$out/assets"
  extra+=("$out/Catalog.java")
else
  cp shared/covers/"$app".jpg "$out/assets/cover.jpg"
  extra+=(shared/game/*.java)
  if [ -d "$dir/assets" ]; then cp "$dir/assets/"* "$out/assets/"; fi
  # Stage games already implement Sport recovery. Keep them on the native board path.
  if [[ "$mode" = --tracked || ( "$mode" = --board && ! -d "$dir/java" ) ]]; then
    unzip -oq "$original" 'assets/*' -d "$out"
    if [ "$app" = juggle-pop ]; then
      python3 -B shared/tracked/juggle.py "$out/juggle"
      extra+=("$out"/juggle/*.java)
    else
      input="$original"
      adapter=()
      if [ "$app" = super-me ] || [ "$app" = radio-fit ]; then
        stub=InkBack
        classes=("$out/stubs/com/xeo/$activity.class")
        if [ "$app" = radio-fit ]; then
          stub=RadioRecovery
          classes+=("$out/stubs/com/xeo/Session.class")
        fi
        ./sdk/verify-game.sh
        mkdir -p "$out/adapter"
        unzip -p build/rom-motion-0.3.0.aar classes.jar > "$out/sdk.jar"
        javac --release 11 -cp "$JAR:$out/sdk.jar" -d "$out/stubs" "shared/tracked/$stub.java"
        "$TOOLS/d8" --lib "$JAR" --classpath "$out/stubs" --classpath "$out/sdk.jar" --min-api 29 \
          --output "$out/adapter" "${classes[@]}"
        adapter=("$out/adapter/classes.dex")
      fi
      if [ "$app" = super-me ]; then
        extra+=(shared/tracked/InkMirror.java)
        ndk="$SDK/ndk/27.3.13750724/toolchains/llvm/prebuilt"
        compiler=("$ndk"/*/bin/aarch64-linux-android29-clang++)
        "${compiler[0]}" -std=c++17 -O2 -Wall -Wextra -Werror -shared -fPIC -nostdlib++ \
          -Wl,-z,max-page-size=16384 shared/tracked/ink_mirror.cpp -landroid -o "$out/lib/arm64-v8a/libinkmirror.so"
        input="$out/super-me.dex"
        python3 -B shared/tracked/super_mount.py "$original" "$input"
      fi
      javac -proc:none -cp "$classpath" -d "$out/tool" shared/tracked/GameDex.java
      java -cp "$out/tool:$classpath" GameDex "$input" "$activity" "$out/tool/guest.dex" ${adapter[@]+"${adapter[@]}"}
    fi
  fi
  ./sdk/verify-game.sh
  unzip -q build/rom-motion-0.3.0.aar -d "$out/motion"
  cp -R "$out/motion/assets/." "$out/assets/"
  cp "$out/motion/jni/arm64-v8a/"*.so "$out/lib/arm64-v8a/"
  deps+=("$out/motion/classes.jar")
  if [ "$app" = prism-party ]; then
    extra+=(shared/sport/{PlayerBadge,GuestRound,PlayerSession,PositionGuide,StanceFrame,FramingView,PortraitState}.java sdk/preview/PreviewTracking.java)
  else
    extra+=(shared/sport/*.java)
    cp shared/sport/*.{vert,frag} "$out/assets/"
    if [ "$app" = strike-club ] || [ "$app" = hoop-rush ]; then
      ./shared/physics/build.sh
      cp build/physics/libxeophysics.so "$out/lib/arm64-v8a/"
      cp .local/xeo/bullet/LICENSE.txt "$out/assets/LICENSE-bullet"
    fi
  fi
fi
# Install shared cues after extracting Creator Kit assets, keeping Bag Dodge's authored sounds.
if [[ "$mode" = --tracked && "$app" = bag-dodge ]]; then
  python3 shared/audio/compose.py "$out/assets" --navigation
else
  python3 shared/audio/compose.py "$out/assets"
fi
"$TOOLS/aapt2" compile --dir "$out/res" -o "$out/res.zip"
"$TOOLS/aapt2" link -I "$JAR" --manifest "$out/AndroidManifest.xml" -o "$out/base.apk" "$out/res.zip"
if [ ! -f "$out/classes.dex" ]; then
  if [[ "$mode" != --tracked && ! -f "$out/tool/guest.dex" ]]; then extra+=("$dir"/java/*.java); fi
  javac --release 11 -encoding UTF-8 -classpath "$JAR:${deps[*]-}" -d "$out/classes" shared/java/*.java ${extra[@]+"${extra[@]}"}
  jar cf "$out/game.jar" -C "$out/classes" .
  "$TOOLS/d8" --lib "$JAR" --min-api 29 --output "$out" "$out/game.jar" ${deps[@]+"${deps[@]}"}
  if [ -f "$out/tool/guest.dex" ]; then
    # D8 removes previous classes*.dex files in its output directory on every invocation.
    test ! -e "$out/classes2.dex"
    mv "$out/tool/guest.dex" "$out/classes2.dex"
  fi
fi
(cd "$out" && zip -q -0 -r base.apk classes*.dex assets lib)
"$TOOLS/zipalign" -P 16 -f 4 "$out/base.apk" "$out/aligned.apk"
if [ ! -f .local/debug.keystore ]; then
  mkdir -p .local
  keytool -genkeypair -keystore .local/debug.keystore -alias androiddebugkey -storepass android -keypass android -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=ROM Live Local Debug"
fi
"$TOOLS/apksigner" sign --ks .local/debug.keystore --ks-pass pass:android --out "$out/signed.apk" "$out/aligned.apk"
"$TOOLS/apksigner" verify "$out/signed.apk"
"$TOOLS/zipalign" -c -P 16 4 "$out/signed.apk"
mv "$out/signed.apk" "$target"
echo "OK $target"
