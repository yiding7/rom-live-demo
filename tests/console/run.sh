#!/bin/bash
# The five signed applications must already be installed. No images or camera frames saved.
set -euo pipefail
cd "$(dirname "$0")/../.."
. tests/console/board.sh
temporary=""
cleanup() {
  if [ -n "$temporary" ]; then board uninstall "$temporary" || true; fi
  board shell am start -W -n com.xeo.launcher/com.xeo.Home
}
trap cleanup EXIT
./tests/console/build.sh
for game in Bowling Hoops Dash; do
  case "$game" in
    Bowling) id=strikeclub ;;
    Hoops) id=hooprush ;;
    Dash) id=skydash ;;
  esac
  if board shell pm path "com.xeo.check.$id" | grep -q package:; then
    echo "Existing test package com.xeo.check.$id" >&2
    exit 1
  fi
  board install --no-incremental -t "build/test-$id.apk"
  temporary="com.xeo.check.$id"
  board shell am instrument -w -e game "$game" "$temporary/com.xeo.Check" | tee "build/$id.sim.log"
  grep -q 'summary=PASS' "build/$id.sim.log"
  board uninstall "$temporary"
  temporary=""
done
