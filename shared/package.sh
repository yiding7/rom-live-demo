#!/bin/bash
# Package the existing signed APKs. Keep the verified AAR separate for developers.
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"
./sdk/verify-game.sh
version=$(<VERSION)
info=$("$SDK/build-tools/37.0.0/aapt2" dump badging build/xeo-launcher.apk)
if [[ "$info" != *"versionName='$version'"* ]]; then
    echo "Expected Launcher $version. Rebuild with ./shared/build.sh launcher" >&2
    exit 1
fi
out=$(mktemp -d "$PWD/build/demo.XXXXXX")
trap 'rm -rf "$out"' EXIT
awk '/^## 开发与验证/{exit}{print}' docs/xeo.md > "$out/README.md"
echo '内部演示包。可用 `shasum -a 256 -c SHA256SUMS` 校验安装文件。构建、测试和授权信息见仓库 docs/xeo.md。' >> "$out/README.md"
for app in launcher prism-party strike-club hoop-rush x-dash; do
    apk="build/xeo-$app.apk"
    "$SDK/build-tools/37.0.0/apksigner" verify "$apk"
    cp "$apk" "$out/"
done
(cd "$out" && shasum -a 256 *.apk > SHA256SUMS && zip -q xeo-demo.zip *.apk README.md SHA256SUMS)
unzip -tq "$out/xeo-demo.zip"
mv "$out/xeo-demo.zip" build/xeo-demo.zip
