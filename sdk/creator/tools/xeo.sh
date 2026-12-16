#!/bin/bash
# Entry point for the agent. Nothing is installed outside the unzipped kit.
set -euo pipefail
cd "$(dirname "$0")/.."
[[ $(uname -s) == Darwin ]] || { echo "Windows 请使用 tools/xeo.cmd"; exit 2; }
for cmd in curl tar unzip zip shasum; do
    command -v "$cmd" >/dev/null || { echo "缺少 macOS 工具 $cmd"; exit 2; }
done
bash sdk/verify-game.sh
cache="$PWD/.local/toolchain"
action=${1:-check}
case "$action" in
    check|prepare|new|deliver|run|test) shift || true ;;
    *) echo "Usage: bash tools/xeo.sh check | prepare [--android-license-agreed] | new ... | test | deliver GAME_ID | run COMMAND ..."; exit 2 ;;
esac

# Use the full JDK and avoid invoking macOS's placeholder executables on a fresh Mac.
find_tools() {
    py="" jdk="" tools="" platform=""
    for bin in "$cache/python/bin" "$(dirname "$(command -v python3 || echo /none/python3)")" "$HOME/.cache/codex-runtimes/codex-primary-runtime/dependencies/python/bin" /opt/homebrew/bin /usr/local/bin /Library/Frameworks/Python.framework/Versions/Current/bin /usr/bin; do
        [[ -x "$bin/python3" ]] || continue
        if [[ "$bin" == /usr/bin ]] && ! /usr/bin/xcode-select -p >/dev/null 2>&1; then continue; fi
        if "$bin/python3" -c 'import sys; sys.exit(sys.version_info < (3,9))' >/dev/null 2>&1; then py=$bin; break; fi
    done
    for home in "${JAVA_HOME:-}" "$cache/jdk/Contents/Home" "/Applications/Android Studio.app/Contents/jbr/Contents/Home" "$HOME/Applications/Android Studio.app/Contents/jbr/Contents/Home" /Library/Java/JavaVirtualMachines/*/Contents/Home "$HOME"/Library/Java/JavaVirtualMachines/*/Contents/Home; do
        [[ -n "$home" && -x "$home/bin/javac" && -x "$home/bin/keytool" && -x "$home/bin/jar" ]] || continue
        if "$home/bin/javac" -version 2>&1 | grep -Eq '^javac 21([.]|$)'; then jdk=$home; break; fi
    done
    for sdk in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" "$HOME/Library/Android/sdk" "$cache"; do
        [[ -n "$sdk" ]] || continue
        t="$sdk/build-tools/37.0.0"
        if [[ -z "$tools" && -x "$t/aapt2" && -x "$t/d8" && -x "$t/zipalign" && -x "$t/apksigner" ]]; then tools=$t; fi
        if [[ -z "$platform" && -f "$sdk/platforms/android-36.1/android.jar" ]]; then platform="$sdk/platforms/android-36.1"; fi
    done
}
find_tools
missing=()
[[ -n "$py" ]] || missing+=("Python 3.12")
[[ -n "$jdk" ]] || missing+=("JDK 21")
[[ -n "$platform" ]] || missing+=("Android Platform 36.1")
[[ -n "$tools" ]] || missing+=("Android Build Tools 37")
if (( ${#missing[@]} )); then
    printf '缺少 %s\n' "${missing[@]}"
    if [[ -z "$platform" || -z "$tools" ]]; then
        if [[ "$action" != prepare || "${1:-}" != --android-license-agreed ]]; then
            echo "ANDROID_LICENSE_REQUIRED 请先让使用者本人阅读并确认 Android SDK 许可 https://developer.android.com/studio/terms"
            exit 4
        fi
    fi
    if [[ "$action" != prepare ]]; then echo "NEEDS_SETUP"; exit 3; fi
    source tools/download.sh
    find_tools
fi
[[ -n "$py" && -n "$jdk" && -n "$platform" && -n "$tools" ]] || { echo "工具不可用，请检查 .local/toolchain"; exit 1; }
export JAVA_HOME="$jdk" XEO_TOOLS="$tools" XEO_JAR="$platform/android.jar"
export PATH="$py:$jdk/bin:$PATH" PYTHONDONTWRITEBYTECODE=1
python3 -B shared/catalog.py >/dev/null
"$tools/aapt2" version >/dev/null
"$tools/apksigner" version >/dev/null
echo "READY · 可以本地打包"
case "$action" in
    test) bash tools/test.sh ;;
    new) python3 -B sdk/skills/xeo-motion/scripts/create_game.py "$@" ;;
    run) "$@" ;;
    deliver)
        id=${1:?Missing game ID}
        [[ "$id" =~ ^[a-z][a-z0-9-]*$ ]] || exit 2
        bash shared/build.sh "$id"
        python3 -B tools/handoff.py "$id"
        python3 -B tools/verify.py "$id" ;;
esac
