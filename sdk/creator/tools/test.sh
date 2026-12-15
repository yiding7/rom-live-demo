#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
mkdir -p build/check
"$JAVA_HOME/bin/javac" --release 11 -d build/check games/star-scoop/java/Round.java tools/RoundTest.java
"$JAVA_HOME/bin/java" -cp build/check com.xeo.RoundTest
