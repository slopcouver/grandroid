#!/bin/bash
# Build and platform-sign the read-only dump helper.
set -euo pipefail
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}
BT=$SDK/build-tools/36.1.0
JAR=$SDK/platforms/android-36/android.jar
HERE=$(cd "$(dirname "$0")" && pwd)
OUT=${OUT:-$HERE/out}
KEYDIR=$HOME/.config/hy300/aosp-platform
PLATFORM_SHA256=c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8
got=$(openssl x509 -in "$KEYDIR/platform.x509.pem" -noout -fingerprint -sha256 | cut -d= -f2 | tr -d : | tr A-F a-f)
[ "$got" = "$PLATFORM_SHA256" ] || { echo "platform cert mismatch: $got" >&2; exit 1; }
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex"
"$BT/aapt2" link -o "$OUT/base.apk" --manifest "$HERE/AndroidManifest.xml" -I "$JAR" \
  --min-sdk-version 30 --target-sdk-version 30
javac --release 11 -Xlint:-options -classpath "$JAR" -d "$OUT/classes" $(find "$HERE/src" -name '*.java')
"$BT/d8" --release --min-api 30 --lib "$JAR" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -X -j "$OUT/unsigned.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --key "$KEYDIR/platform.pk8" --cert "$KEYDIR/platform.x509.pem" \
  --out "$OUT/Hy300Dump.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify --print-certs "$OUT/Hy300Dump.apk" 2>/dev/null | grep -i "SHA-256"
shasum -a 256 "$OUT/Hy300Dump.apk"
