#!/bin/bash
# Exercise the 1920x1080 USB board with all seven games installed and CAMERA allowed.
set -euo pipefail
. "$(dirname "$0")/board.sh"
cycles=${2:-20}
[[ $cycles =~ ^[1-9][0-9]*$ ]] || exit 2
focus(){ board shell dumpsys window | awk '/mCurrentFocus=/{print}'; }
client(){ board shell dumpsys media.camera | awk '/Client Package Name:/{print}'; }
require_focus(){
    local window
    window=$(focus)
    [[ $window == *"$1"* ]] || { echo "Unexpected window $window" >&2; exit 1; }
}
home=com.xeo.launcher/com.xeo.Home
board shell am start -W -n "$home"
sleep 3
require_focus "$home"
owner=$(client)
[[ -z $owner ]] || { echo "Camera already in use"; exit 1; }
board shell input tap 581 86
sleep .5
last=""
for ((i=1;i<=cycles;i++)); do
    require_focus "$home"
    board shell input keyevent 22
    sleep .4
    board shell input keyevent 23
    sleep 3.1
    window=$(focus)
    case "$window" in
        *com.xeo.games.prismparty/*) game=prismparty; next=strikeclub ;;
        *com.xeo.games.strikeclub/*) game=strikeclub; next=hooprush ;;
        *com.xeo.games.hooprush/*) game=hooprush; next=skydash ;;
        *com.xeo.games.skydash/*) game=skydash; next=everythingdrums ;;
        *com.xeo.games.everythingdrums/*) game=everythingdrums; next=radiofit ;;
        *com.xeo.games.radiofit/*) game=radiofit; next=fruitrush ;;
        *com.xeo.games.fruitrush/*) game=fruitrush; next=prismparty ;;
        *) echo "Unexpected game window $window"; exit 1 ;;
    esac
    [[ -z $last || $last == "$game" ]] || { echo "Expected $last, got $game"; exit 1; }
    last=$next
    board shell input keyevent 23
    sleep 1.8
    owner=$(client)
    [[ $owner == *"com.xeo.games.$game"* ]] || { echo "$i $game: camera unavailable ($owner)"; exit 1; }
    if (( i<=7 )); then sleep 7; fi
    board shell input keyevent 4
    sleep 1
    require_focus "$home"
    owner=$(client)
    [[ -z $owner ]] || { echo "$i $game: camera not released"; exit 1; }
    echo "$i PASS $game camera acquired, Back, Home, released"
done
