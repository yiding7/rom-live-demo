#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export XEO_TOOLS="${XEO_TOOLS:-$SDK/build-tools/37.0.0}"
export XEO_JAR="${XEO_JAR:-$SDK/platforms/android-36.1/android.jar}"
exec python3 -B shared/build.py "$@"
