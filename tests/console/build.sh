#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
TOOLS="$SDK/build-tools/37.0.0"
JAR="$SDK/platforms/android-36.1/android.jar"
OUT="$(mktemp -d "$PWD/build/console.XXXXXX")"
trap 'rm -rf "$OUT"' EXIT
unzip -p build/rom-motion-0.3.0.aar classes.jar > "$OUT/sdk.jar"
mkdir "$OUT/target" "$OUT/classes"
javac --release 11 -classpath "$JAR:$OUT/sdk.jar" -d "$OUT/target" shared/{java,game,sport}/*.java
javac --release 11 -classpath "$JAR:$OUT/sdk.jar:$OUT/target" -d "$OUT/classes" tests/console/{Check,DetailCheck}.java
jar cf "$OUT/test.jar" -C "$OUT/classes" .
"$TOOLS/d8" --lib "$JAR" --classpath "$OUT/target" --classpath "$OUT/sdk.jar" --min-api 29 --output "$OUT" "$OUT/test.jar"
for game in strikeclub hooprush skydash jugglepop.tracked radiofit.tracked superme.board; do
entry=com.xeo.Check
if [ "$game" = superme.board ]; then entry=dev.romlive.debug.DetailCheck; fi
cat > "$OUT/AndroidManifest.xml" <<EOF
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.xeo.check.$game">
 <uses-sdk android:minSdkVersion="29" android:targetSdkVersion="36"/>
 <application android:testOnly="true" android:label="XEO Simulator Test"/>
 <instrumentation android:name="$entry" android:targetPackage="com.xeo.games.$game"/>
</manifest>
EOF
"$TOOLS/aapt2" link -I "$JAR" --manifest "$OUT/AndroidManifest.xml" -o "$OUT/$game.apk"
(cd "$OUT" && zip -q -0 "$game.apk" classes.dex)
"$TOOLS/apksigner" sign --ks .local/debug.keystore --ks-pass pass:android --out "$OUT/signed-$game.apk" "$OUT/$game.apk"
mv "$OUT/signed-$game.apk" "build/test-$game.apk"
done
