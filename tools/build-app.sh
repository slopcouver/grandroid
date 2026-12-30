#!/bin/bash
# Builds and signs one of our Android apps with the Android SDK: APP=<folder> tools/build-app.sh. home/ and messages/ call it.
# Key: ~/.config/hy300/apk-signing.p12 (created on first run, never committed).
set -euo pipefail
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}
BT=$SDK/build-tools/36.1.0
JAR=$SDK/platforms/android-36/android.jar
HERE=${APP:?folder of the app}
OUT=${OUT:-$HERE/out}
KEY=$HOME/.config/hy300/apk-signing.p12
PASS=$HOME/.config/hy300/apk-signing.pass
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex"

if [ ! -f "$KEY" ]; then
  umask 077
  openssl rand -hex 24 > "$PASS"
  keytool -genkeypair -keystore "$KEY" -storetype PKCS12 -alias hy300 \
    -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=GranDroid" \
    -storepass:file "$PASS" >/dev/null 2>&1
fi

"$BT/aapt2" link -o "$OUT/base.apk" --manifest "$HERE/AndroidManifest.xml" -I "$JAR" \
  --min-sdk-version 30 --target-sdk-version 30 $([ -d "$HERE/assets" ] && printf '%s' "-A $HERE/assets")
javac --release 11 -classpath "$JAR" -d "$OUT/classes" \
  $(find "$HERE/src" -name '*.java')
"$BT/d8" --release --min-api 30 --lib "$JAR" --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -X -j "$OUT/unsigned.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --ks "$KEY" --ks-pass "file:$PASS" --ks-key-alias hy300 \
  --out "$OUT/Hy300Home.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify "$OUT/Hy300Home.apk"
shasum -a 256 "$OUT/Hy300Home.apk"
