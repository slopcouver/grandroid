#!/bin/bash
# Build our AirPlay receiver from nothing: upstream commit + own-airplay.patch, compiled in a
# container on a Linux computer, signed on the Mac with the key of our home app. See README.md.
# Run on the Mac: LINUX=<ssh name of a Linux computer with podman> ./build.sh [folder there]
set -euo pipefail

UPSTREAM=https://github.com/jqssun/android-airplay-server
COMMIT=a46cca0a6a1274e9e33c0e750f0f1c1eb1d881ea   # 0.0.36
IMAGE=docker.io/library/openjdk@sha256:1d9b13dd0c702224935a761b2c320c5a23203fb1b1ed18102c9f9172554041bc   # 22-jdk-bookworm
FDROID_SHA=b8c7c595ed93f91562feedce92c27800f08f9c84df424f6ac2045e82324cf2a4   # F-Droid apk of the same commit

if [ "${1:-}" = on-linux ]; then
  W=$(cd "$(dirname "$0")" && pwd)
  trap 'echo $? > "$W/rc"' EXIT
  [ "$(df --output=avail -BG "$W" | tail -1 | tr -dc 0-9)" -ge 20 ] || { echo "less than 20 GB free, stopped"; exit 1; }
  export TMPDIR=$W/tmp
  mkdir -p "$W"/{tmp,home,sdk,gradle,out,podman}
  # Explicit --root: CONTAINERS_STORAGE_CONF alone is ignored here and the image lands on the root disk.
  POD=(podman --root "$W/podman/graph" --runroot "$W/podman/run" --storage-driver overlay)
  "${POD[@]}" image exists "$IMAGE" || "${POD[@]}" pull -q "$IMAGE"
  rm -rf "$W/src"
  git clone -q "$UPSTREAM" "$W/src"
  cd "$W/src"
  git config user.name hy300-e; git config user.email hy300-e@localhost
  git checkout -q -b hy300-e "$COMMIT"
  git am -q --committer-date-is-author-date "$W/own-airplay.patch"
  mkdir -p app/src/main/jniLibs/armeabi-v7a
  cp "$W"/native/*.so app/src/main/jniLibs/armeabi-v7a/
  "${POD[@]}" run --rm --cpus 8 --memory 12g --userns=keep-id --cap-drop all --security-opt no-new-privileges \
    -v "$W:/work" -w /work/src -e HOME=/work/home -e GRADLE_USER_HOME=/work/gradle -e ANDROID_HOME=/work/sdk \
    "$IMAGE" sh -ec '
      T=/work/tmp/test; P=java/io/github/jqssun/airplay
      javac -d $T app/src/main/$P/*.java app/src/test/$P/*.java
      java -cp $T io.github.jqssun.airplay.ReturnHomeTest
      java -cp $T io.github.jqssun.airplay.PageRulesTest
      ./gradlew --no-daemon --max-workers=8 :app:assembleRelease'
  cp app/build/outputs/apk/release/app-release-unsigned.apk "$W/out/unsigned.apk"
  exit 0
fi

HERE=$(cd "$(dirname "$0")" && pwd)
LINUX=${LINUX:?ssh name of a Linux computer with podman}; W=${1:-/var/tmp/grandroid-airplay}
FDROID=${FDROID:-$HOME/Downloads/grandroid/airplay.apk}
OUT=${OUT:-$HOME/Downloads/grandroid/own-airplay.apk}
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}
BT=$SDK/build-tools/36.1.0
KEY=$HOME/.config/hy300/apk-signing.p12
PASS=$HOME/.config/hy300/apk-signing.pass
[ -f "$KEY" ] || { echo "signing key missing: $KEY"; exit 1; }
echo "$FDROID_SHA  $FDROID" | shasum -a 256 -c -

T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
mkdir "$T/native"
unzip -qj "$FDROID" 'lib/armeabi-v7a/*.so' -d "$T/native"
ssh "$LINUX" "mkdir -p '$W/sdk/licenses' '$W/native'; rm -f '$W/rc' '$W/out/unsigned.apk'"
scp -q "$T"/native/*.so "$LINUX:$W/native/"
scp -q "$HERE/build.sh" "$HERE/own-airplay.patch" "$LINUX:$W/"
scp -q "$SDK/licenses/android-sdk-license" "$LINUX:$W/sdk/licenses/"   # the licence as accepted on this Mac
ssh "$LINUX" "setsid nohup bash '$W/build.sh' on-linux > '$W/build.log' 2>&1 < /dev/null &"
echo "building, log: $LINUX:$W/build.log"
until RC=$(ssh "$LINUX" "cat '$W/rc' 2>/dev/null"); do sleep 15; done
[ "$RC" = 0 ] || { ssh "$LINUX" "tail -30 '$W/build.log'"; exit 1; }
ssh "$LINUX" "grep 'checks passed' '$W/build.log'"

scp -q "$LINUX:$W/out/unsigned.apk" "$T/unsigned.apk"
"$BT/zipalign" -c -p 4 "$T/unsigned.apk"
"$BT/apksigner" sign --ks "$KEY" --ks-pass "file:$PASS" --ks-key-alias hy300 --out "$T/signed.apk" "$T/unsigned.apk"
"$BT/apksigner" verify "$T/signed.apk"
mv "$T/signed.apk" "$OUT"
shasum -a 256 "$OUT"
