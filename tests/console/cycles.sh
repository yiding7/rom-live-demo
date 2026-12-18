#!/bin/bash
# Exercise the 1920x1080 USB board. Use --menus to skip cameras and runtime permissions.
set -euo pipefail
. "$(dirname "$0")/board.sh"
cycles=${2:-23}
mode=${3:-}
[[ -z $mode || $mode == --menus ]] || exit 2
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
sleep 4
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
    # These games start capture automatically. Exit during the splash for --menus.
    sleep .8
    window=$(focus)
    auto=false
    case "$window" in
        *com.xeo.games.angryme*/*|*com.xeo.games.superme*/*) auto=true ;;
    esac
    if [[ $mode != --menus || $auto == false ]]; then
        sleep 3.5
        window=$(focus)
    fi
    case "$window" in
        *com.xeo.games.prismparty/*) game=prismparty; next=strikeclub ;;
        *com.xeo.games.strikeclub/*) game=strikeclub; next=hooprush ;;
        *com.xeo.games.hooprush/*) game=hooprush; next=skydash ;;
        *com.xeo.games.skydash/*) game=skydash; next=everythingdrums ;;
        *com.xeo.games.everythingdrums/*|*com.xeo.games.everythingdrums.tracked/*) game=everythingdrums; next=radiofit ;;
        *com.xeo.games.radiofit/*|*com.xeo.games.radiofit.tracked/*) game=radiofit; next=floatfriends ;;
        *com.xeo.games.floatfriends/*|*com.xeo.games.floatfriends.tracked/*) game=floatfriends; next=halfduel ;;
        *com.xeo.games.halfduel*/*) game=halfduel; next=jugglepop ;;
        *com.xeo.games.jugglepop/*|*com.xeo.games.jugglepop.tracked/*) game=jugglepop; next=fruitrush ;;
        *com.xeo.games.fruitrush/*|*com.xeo.games.fruitrush.tracked/*) game=fruitrush; next=coastrally ;;
        *com.xeo.games.coastrally/*|*com.xeo.games.coastrally.tracked/*) game=coastrally; next=pulsepunch ;;
        *com.xeo.games.pulsepunch/*|*com.xeo.games.pulsepunch.tracked/*) game=pulsepunch; next=angryme ;;
        *com.xeo.games.angryme*/*) game=angryme; next=bagdodge ;;
        *com.xeo.games.bagdodge*/*) game=bagdodge; next=windwhisper ;;
        *com.xeo.games.windwhisper/*) game=windwhisper; next=romblocks ;;
        *com.xeo.games.romblocks/*) game=romblocks; next=fishgates ;;
        *com.xeo.games.fishgates*/*) game=fishgates; next=superme ;;
        *com.xeo.games.superme*/*) game=superme; next=beat ;;
        *com.xeo.games.beat*/*) game=beat; next=drift ;;
        *com.xeo.games.drift*/*) game=drift; next=freeze ;;
        *com.xeo.games.freeze*/*) game=freeze; next=mochi ;;
        *com.xeo.games.mochi*/*) game=mochi; next=skygull ;;
        *com.xeo.games.skygull*/*) game=skygull; next=prismparty ;;
        *) echo "Unexpected game window $window"; exit 1 ;;
    esac
    [[ -z $last || $last == "$game" ]] || { echo "Expected $last, got $game"; exit 1; }
    last=$next
    if [[ $mode != --menus ]]; then
        if [[ $auto == false ]]; then board shell input keyevent 23; fi
        sleep 1.8
        owner=$(client)
        [[ $owner == *"com.xeo.games.$game"* ]] || { echo "$i $game: camera unavailable ($owner)"; exit 1; }
        if (( i<=23 )); then sleep 7; fi
    fi
    board shell input keyevent 4
    sleep 1
    if [[ $mode != --menus && $auto == false ]]; then
        # The first Back must end the round without finishing the activity.
        require_focus "com.xeo.games.$game"
        owner=$(client)
        [[ -z $owner ]] || { echo "$i $game: camera still active on menu ($owner)"; exit 1; }
        board shell input keyevent 4
        sleep 1
    fi
    require_focus "$home"
    owner=$(client)
    [[ -z $owner ]] || { echo "$i $game: camera not released"; exit 1; }
    if [[ $mode == --menus ]]; then
        echo "$i PASS $window Back, Home, camera idle"
    elif [[ $auto == true ]]; then
        echo "$i PASS $game direct entry, Back to lobby, camera idle"
    else
        echo "$i PASS $game round, Back to menu, camera idle, Back to lobby"
    fi
done
