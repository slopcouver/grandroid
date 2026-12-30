#!/bin/bash
# Builds one app with the Android SDK already on the Mac: ./build.sh wiitest  -> wiitest/out/wiitest.apk
# Any files in <app>/assets go in too. Works in a fresh temporary folder; deletes and installs nothing.
set -euo pipefail
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}; BT=$SDK/build-tools/36.1.0; JAR=$SDK/platforms/android-36/android.jar
cd "$(dirname "$0")"; A=${1:?app folder}; W=$(mktemp -d); mkdir -p "$W/classes" "$A/out"
if [ -x "$A/assets.sh" ]; then "$A/assets.sh"; fi
"$BT/aapt2" link -o "$W/base.apk" --manifest "$A/AndroidManifest.xml" -I "$JAR" --min-sdk-version 29 --target-sdk-version 30 $([ -d "$A/assets" ] && echo "-A $A/assets")
javac -nowarn --release 11 -classpath "$JAR" -d "$W/classes" $(find common "$A/src" -name '*.java')
"$BT/d8" --release --min-api 29 --lib "$JAR" --output "$W" $(find "$W/classes" -name '*.class')
(cd "$W" && zip -q -X base.apk classes.dex)
"$BT/zipalign" -f -p 4 "$W/base.apk" "$W/aligned.apk"
SIGN=(--ks "$HOME/.android/debug.keystore" --ks-pass pass:android)
if [ -f "$A/platform-signed" ]; then          # the projector's system key: the public Android test key, kept outside this folder
  K=$HOME/.config/hy300/aosp-platform
  [ "$(openssl x509 -in "$K/platform.x509.pem" -noout -fingerprint -sha256 | cut -d= -f2 | tr -d : | tr A-F a-f)" = c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8 ] || { echo "not the expected platform key" >&2; exit 1; }
  SIGN=(--key "$K/platform.pk8" --cert "$K/platform.x509.pem")
fi
"$BT/apksigner" sign "${SIGN[@]}" --out "$A/out/$A.apk" "$W/aligned.apk" 2>/dev/null
"$BT/apksigner" verify "$A/out/$A.apk" 2>/dev/null; ls -la "$A/out/$A.apk"; shasum -a 256 "$A/out/$A.apk"
