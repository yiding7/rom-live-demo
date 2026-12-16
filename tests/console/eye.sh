#!/bin/bash
# Check two fresh replies from the physical Eye via Launcher. XeoCube relay logs are insufficient.
set -euo pipefail
cd "$(dirname "$0")/../.."
. tests/console/board.sh
if ! board get-state | grep -qx device; then
    echo 'BLOCKED: Orange Pi unavailable over ADB' >&2
    exit 1
fi
devices=$(board shell 'for dev in /sys/bus/usb/devices/*; do
  if [ -r "$dev/idVendor" ] && [ -r "$dev/idProduct" ]; then
    echo "$(cat "$dev/idVendor"):$(cat "$dev/idProduct")"
  fi
done')
if [[ $(grep -cx '303a:1001' <<<"$devices" || true) != 1 ]]; then
    echo 'BLOCKED: expected exactly one 303a:1001 on the board USB Host port' >&2
    exit 1
fi
focus(){ board shell dumpsys window | grep 'mCurrentFocus='; }
initial=$(focus)
if [[ $initial == *com.android.launcher3/* ]]; then
    trap 'if [[ $(focus) == *com.xeo.launcher/* ]]; then board shell input keyevent HOME; fi' EXIT
    board shell am start -W -n com.xeo.launcher/com.xeo.Home
elif [[ $initial != *com.xeo.launcher/* ]]; then
    echo "BLOCKED: return to the system desktop or XEO Launcher before testing" >&2
    exit 1
fi
# Never approve a permission prompt automatically. Android may keep an existing USB grant.
echo 'If prompted, allow XEO Launcher to access XEO Eye on the board.'
since=$(board shell 'date "+%m-%d %H:%M:%S.000"')
pid=$(board shell pidof com.xeo.launcher)
for attempt in {1..12}; do
    sleep 1
    replies=$(board logcat -d --pid="$pid" -T "$since" -s XeoEye:D |
        awk '/PONG [0-9]+ [0-9]+ 13 -?[0-9]+ [0-9]+$/ {if (!seen[$NF]++) print $0}')
    if [[ $(grep -c PONG <<<"$replies" || true) -ge 2 ]]; then
        echo "$replies"
        echo 'PASS: XEO Eye reports BROWSE (13) over direct USB'
        exit 0
    fi
done
echo 'FAIL: no two distinct fresh BROWSE replies. Check USB permission and firmware.' >&2
exit 1
