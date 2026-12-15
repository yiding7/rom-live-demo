#!/bin/bash
# On a Mac with the verified toolchain, check the archive in isolation without a board.
set -euo pipefail
cd "$(dirname "$0")/../.."
python3 -B sdk/creator/package.py
run=$(mktemp -d "$PWD/build/创作包 test.XXXXXX")
trap 'rm -rf "$run"' EXIT
python3 - "$run" <<'PY'
import sys, zipfile
from pathlib import Path
with zipfile.ZipFile("build/xeo-creator-kit-0.2.0.zip") as kit:
    assert kit.testzip() is None
    for name in kit.namelist():
        p = Path(name)
        assert p.parts[0]=="XEO-Creator-Kit" and ".." not in p.parts and ".local" not in p.parts
        assert p.suffix not in (".keystore",".apk",".jks")
    kit.extractall(sys.argv[1])
PY
cd "$run/XEO-Creator-Kit"
bash tools/xeo.sh check
bash tools/xeo.sh run bash tools/test.sh
bash tools/xeo.sh deliver star-scoop
bash tools/xeo.sh new wave-park --name "Wave Park" --cover shared/covers/star-scoop.jpg --category Action
bash tools/xeo.sh deliver wave-park
if bash tools/xeo.sh run python3 -B tools/verify.py wave-park-bad 2>/dev/null; then exit 1; fi

# No local SDK. A missing license must block network activity, corrupt archives must fail closed.
export HOME="$run/blank" ANDROID_SDK_ROOT="" ANDROID_HOME=""
mkdir -p "$HOME"
if bash tools/xeo.sh prepare; then exit 1; else [[ $? == 4 ]]; fi
[[ ! -d .local/toolchain ]]
cache="$PWD/.local/toolchain"
mkdir -p "$cache/downloads"
echo invalid > "$cache/downloads/platform-36.1_r01.zip"
# Exercise the installer offline. These dummy variables bypass dependency discovery only in this test.
py=local jdk=local tools=local platform=local
source tools/download.sh
if install_archive invalid://test/platform-36.1_r01.zip 0000000000000000000000000000000000000000 bad android.jar; then exit 1; fi
[[ ! -e "$cache/bad" ]]
mkdir -p "$run/fixture/bin"
echo dummy > "$run/fixture/bin/sample"
(cd "$run" && zip -qr "$cache/downloads/fixture.zip" fixture && tar -czf "$cache/downloads/fixture.tar.gz" fixture)
for ext in zip tar.gz; do
    sum=$(shasum -a 256 < "$cache/downloads/fixture.$ext" | awk '{print $1}')
    install_archive invalid://test/fixture.$ext "$sum" "$ext" bin/sample
    cmp "$run/fixture/bin/sample" "$cache/$ext/bin/sample"
done
echo 'PASS · isolated build, packaging, license gate, integrity checks and local extraction'
