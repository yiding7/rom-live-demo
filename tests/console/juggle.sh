#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
out=$(mktemp -d "$PWD/build/juggle.XXXXXX")
trap 'rm -rf "$out"' EXIT
python3 -B shared/tracked/juggle.py "$out/board"
for src in .local/xeo/juggle-9e4b87d "$out/board"; do
    "$JAVA_HOME/bin/javac" --release 11 -d "$out/classes" sdk/java/{Motion,PlayerRecovery}.java "$src"/{Show,Cascade,Performer}.java tests/JuggleRecoveryTest.java
    if [[ $src == .local/* ]]; then
        "$JAVA_HOME/bin/java" -cp "$out/classes" com.xeo.JuggleRecoveryTest upstream
    else
        "$JAVA_HOME/bin/java" -cp "$out/classes" com.xeo.JuggleRecoveryTest
    fi
done
