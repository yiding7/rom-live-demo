#!/bin/bash
# Exercise Free Play with the actual USB camera. Only collect numeric GL diagnostics.
set -euo pipefail
. "$(dirname "$0")/board.sh"
in_game(){ board shell dumpsys window | grep 'mCurrentFocus=.*com.xeo.games.prismparty/' >/dev/null; }
back(){
    if in_game; then board shell input keyevent 4; sleep 1; fi
    if in_game; then board shell input keyevent 4; fi
}
sample(){
    local line
    line=$(board logcat -d --pid="$pid" -s XeoParty | awk '/frames=120/{last=$0}END{print last}')
    echo "$line"
    [[ -n "$line" && "$line" != "$last" && "$line" == *"GL=0 mode=$1" ]]
    last=$line
}
board shell dumpsys window | grep 'mCurrentFocus=.*com.xeo.launcher/com.xeo.Home'
board shell input tap 797 86
sleep .4
board shell input keyevent 23
sleep 4.3
# Party remembers the previous selection. Advance at most ten times to reach Prism Party.
for attempt in {1..10}; do
    if in_game; then break; fi
    board shell dumpsys window | grep -E 'mCurrentFocus=.*com.xeo.games.(everythingdrums|floatfriends|halfduel|jugglepop|angryme|superme(ink)?|beat|drift|freeze|mochi)(\.(tracked|board))?/' >/dev/null
    board shell input keyevent 4
    sleep 1
    board shell dumpsys window | grep 'mCurrentFocus=.*com.xeo.launcher/com.xeo.Home'
    board shell input keyevent 22
    sleep .4
    board shell input keyevent 23
    sleep 4.3
done
in_game
trap back EXIT
pid=$(board shell pidof com.xeo.games.prismparty)
last=""
board shell input keyevent 23
sleep 4
sample 0
for ((i=1;i<=11;i++)); do
    in_game
    board shell input keyevent 22
    sleep 3
    sample "$i"
done
# Stay past the automatic interval, then enable the toggle and expect exactly one step.
sleep 16
sample 11
board shell input keyevent 23
sleep 19
sample 0
echo 'PASS 12 effects, manual default, Auto Shuffle'
