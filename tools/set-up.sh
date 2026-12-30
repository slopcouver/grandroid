#!/bin/bash
# Put GranDroid apps on a projector that already runs one of our clean versions.
#   ./set-up.sh IP "Projector Alpha" on-99 [check]
# "check" only looks. It stops by itself when something other than the home screen is in front, or a key was pressed in the last
# minute: somebody is using it. Sends the 20 video scenes; the paintings in the library are left out. Leaves out Tailscale and Messages (a projector at home doesn't need them), family photos, and the
# picture settings (judge those on the wall). Never touches Party: if it opens at power-on, it still does.
set -uo pipefail
IP=${1:?address}; NAME=${2:?name}; WEATHER=${3:?weather code, for a Canadian town, from weather.gc.ca}; MODE=${4:-go}
ADB=$HOME/Library/Android/sdk/platform-tools/adb; F=${APPS:?folder with the apps}; L=${SCENES:?folder with fireplace and scene videos}
P=ca.grandroid.hy300.airplay
sh_() { perl -e 'alarm 40; exec @ARGV' "$ADB" -s "$IP:5555" shell "$1" 2>/dev/null; }
stop() { echo "STOPPED: $1"; exit 1; }
"$ADB" connect "$IP:5555" >/dev/null 2>&1
sh_ 'echo up' | grep -q up || stop "$IP does not answer"
BUILD=$(sh_ 'getprop ro.build.version.incremental'); case $BUILD in grandroid*) ;; *) stop "$BUILD is the maker's software. Clean version first." ;; esac
FRONT=$(sh_ 'dumpsys activity activities | grep -m1 mResumed'); QUIET=$(sh_ 'dumpsys power | grep mLastUserActivityTime=' | sed 's/.*(\([0-9]*\) ms ago.*/\1/')
FREE=$(sh_ 'df -k /data | tail -1' | awk '{print int($4/1024)}')
FILES=("$F/home-2.20.apk" "$F/wiipair-2.1.apk" "$F/games-4.5.4.apk" "$F/smarttube.apk" "$F/own-airplay.apk")
for f in "${FILES[@]}"; do [ -s "$f" ] || stop "missing $f"; done
echo "$IP $BUILD, ${FREE:-?} MB free, last key ${QUIET:-?} ms ago"; echo "in front:$FRONT"
[ "$MODE" = check ] && exit 0
[ "${FREE:-0}" -ge 2200 ] || stop "less than 2200 MB free"
# Our first home screen (1.x) opens Party at once, so there Party in front is the home screen.
OLD=$(sh_ 'dumpsys package ca.grandroid.hy300.home | grep -m1 versionName=1\.')
{ [ -n "$OLD" ] && echo "$FRONT" | grep -q "party.tv/"; } || echo "$FRONT" | grep -q "hy300.home/" || stop "something else is in front. Press Home on it first."
[ "${QUIET:-0}" -ge 60000 ] || stop "somebody pressed a key in the last minute"
for f in "${FILES[@]}"; do echo "$(basename "$f"): $(perl -e 'alarm 90; exec @ARGV' "$ADB" -s "$IP:5555" install -r "$f" 2>&1 | tail -1)" | tee /dev/stderr | grep -qi "failure\|error" && stop "$(basename "$f") was refused"; done 2>&1
sh_ "settings put global device_name '$NAME'; settings put global home_weather $WEATHER; settings put system time_12_24 12; pm grant ca.grandroid.hy300.home android.permission.READ_EXTERNAL_STORAGE; pm grant ca.grandroid.lean android.permission.ACCESS_FINE_LOCATION; appops set $P SYSTEM_ALERT_WINDOW allow; dumpsys deviceidle whitelist +$P >/dev/null; mkdir -p /sdcard/Movies/Scenes; am start -n $P/io.github.jqssun.airplay.MainActivity >/dev/null; sleep 4; am broadcast -n $P/io.github.jqssun.airplay.SettingsReceiver -a io.github.jqssun.airplay.SET_SETTING --es key server_name --es value '$NAME' >/dev/null; input keyevent 3"
# Builds from before 24 Dec refuse the one call the home screen reads internet time with, and then it shows no clock. Allow only that.
# Undo: settings delete global hidden_api_blacklist_exemptions
sh_ 'grep -qs hy300.home /system/etc/sysconfig/hy300-hidden-api.xml || { settings put global hidden_api_blacklist_exemptions "Landroid/os/SystemClock;->currentNetworkTimeClock"; am force-stop ca.grandroid.hy300.home; input keyevent 3; }'
"$ADB" -s "$IP:5555" push "$L"/Fireplace\ [1-4].mp4 /sdcard/Movies/ | tail -1
find "$L/scenes" -path '*/ready/*' -type f -name '*.mp4' -print0 | xargs -0 -I{} "$ADB" -s "$IP:5555" push "{}" /sdcard/Movies/Scenes/ >/dev/null
sh_ "for p in ca.grandroid.hy300.home ca.grandroid.wiipair ca.grandroid.lean app.smarttube.fdroid $P; do echo \$p \$(dumpsys package \$p | grep -m1 versionName); done; settings get global device_name; ls /sdcard/Movies/Scenes | wc -l; netstat -ltn | grep LISTEN; dumpsys activity activities | grep -m1 mResumed; df -h /data | tail -1"
echo "DONE. Look at it on the wall, then try YouTube, AirPlay and Relax."
