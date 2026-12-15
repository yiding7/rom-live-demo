#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
mkdir -p build/tests
for name in pose_decode pose_yuv; do
  "${CXX:-clang++}" -std=c++17 -O2 -Wall -Wextra -Werror "tests/${name}_test.cpp" -o "build/tests/$name"
  "build/tests/$name"
done
"$JAVA_HOME/bin/javac" --release 11 -encoding UTF-8 -d build/tests app/java/{PoseMap,PlayerTracker,FaceSignals,HandContact,PitchAssist}.java sdk/java/{Motion,MotionProcessor,SportSignals}.java tests/{PoseMapTest,PlayerTrackerTest,MotionTest,FaceSignalsTest,InteractionTest,SportTest}.java
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.PoseMapTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.PlayerTrackerTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.MotionTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.FaceSignalsTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.InteractionTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.SportTest
