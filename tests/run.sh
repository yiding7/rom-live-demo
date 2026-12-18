#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
mkdir -p build/tests
for name in pose_decode pose_yuv eye; do
  "${CXX:-clang++}" -std=c++17 -O2 -Wall -Wextra -Werror "tests/${name}_test.cpp" -o "build/tests/$name"
  "build/tests/$name"
done
"$JAVA_HOME/bin/javac" --release 11 -encoding UTF-8 -d build/tests app/java/{RecoveryStats,PoseMap,PlayerTracker,FaceSignals,HandContact,PitchAssist}.java sdk/java/{Motion,PlayerRecovery,MotionProcessor,SportSignals,HeadCrop,UpperBodyCrop,DisplayFrame,FramingSampler}.java tests/{RecoveryStatsTest,PoseMapTest,PlayerTrackerTest,MotionTest,PlayerRecoveryTest,FaceSignalsTest,InteractionTest,SportTest,PortraitTest,FramingTest}.java launcher/java/LibraryFocus.java tests/LibraryFocusTest.java shared/sport/{GuestRound,PlayerSession,PositionGuide,PortraitState}.java tests/{PositionGuideTest,GuestRoundTest,PlayerSessionTest,PortraitStateTest}.java
"$JAVA_HOME/bin/javac" --release 11 -cp build/tests -d build/tests shared/java/{EyeState,CueMixer}.java tests/{EyeStateTest,CueMixerTest}.java
"$JAVA_HOME/bin/java" -cp build/tests com.xeo.EyeStateTest
python3 -B tests/eye_bridge_test.py
mkdir -p build/tests/cues
python3 -B shared/audio/compose.py build/tests/cues
python3 -B shared/audio/lobby.py build/tests/cues
"$JAVA_HOME/bin/java" -cp build/tests com.xeo.CueMixerTest build/tests/cues games/{hoop-rush,strike-club}/assets
"$JAVA_HOME/bin/java" -cp build/tests com.xeo.PortraitStateTest
"$JAVA_HOME/bin/java" -cp build/tests com.xeo.PositionGuideTest
"$JAVA_HOME/bin/java" -cp build/tests com.xeo.PlayerSessionTest
"$JAVA_HOME/bin/java" -cp build/tests com.xeo.GuestRoundTest
"$JAVA_HOME/bin/java" -cp build/tests com.xeo.LibraryFocusTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.FramingTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.PortraitTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.PoseMapTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.PlayerTrackerTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.RecoveryStatsTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.MotionTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.motion.PlayerRecoveryTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.FaceSignalsTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.InteractionTest
"$JAVA_HOME/bin/java" -cp build/tests dev.romlive.debug.SportTest
"$JAVA_HOME/bin/javac" --release 11 -d build/tests games/strike-club/java/TenPin.java tests/TenPinTest.java
"$JAVA_HOME/bin/java" -cp build/tests com.xeo.TenPinTest
if [ -f .local/xeo/bullet/src/btBulletDynamicsCommon.h ]; then
  CMAKE="${ANDROID_HOME:-$HOME/Library/Android/sdk}/cmake/3.31.6/bin"
  "$CMAKE/cmake" -S shared/physics -B build/host-physics -G Ninja -DCMAKE_MAKE_PROGRAM="$CMAKE/ninja" -DCMAKE_CXX_STANDARD=17 -DCMAKE_BUILD_TYPE=Release >build/host-physics.log 2>&1
  "$CMAKE/cmake" --build build/host-physics -j8 >>build/host-physics.log 2>&1
  ./build/host-physics/xeophysics
fi
"$JAVA_HOME/bin/javac" --release 11 -d build/tests games/x-dash/java/Run.java tests/RunTest.java
"$JAVA_HOME/bin/java" -cp build/tests com.xeo.RunTest
python3 -B tests/catalog_test.py
"$JAVA_HOME/bin/javac" --release 11 -cp build/tests -d build/tests games/wind-whisper/java/{Archery,BowHands}.java tests/ArcheryTest.java
"$JAVA_HOME/bin/java" -cp build/tests com.xeo.ArcheryTest
"$JAVA_HOME/bin/javac" --release 11 -d build/tests games/rom-blocks/java/{ArmGesture,BeatMark,Field,LaneStep,RomPlay,RomSession,Shapes}.java tests/RomBlocksTest.java
"$JAVA_HOME/bin/java" -cp build/tests com.xeo.RomBlocksTest
"$JAVA_HOME/bin/javac" --release 11 -cp build/tests -d build/tests games/fish-gates/java/River.java tests/FishGatesTest.java
"$JAVA_HOME/bin/java" -cp build/tests com.xeo.FishGatesTest
"$JAVA_HOME/bin/javac" --release 11 -cp build/tests -d build/tests games/sky-gull/java/Flight.java tests/SkyGullTest.java
"$JAVA_HOME/bin/java" -cp build/tests com.xeo.SkyGullTest
