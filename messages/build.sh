#!/bin/bash
# Build and sign Messages, with the same tools and the same key as the home app: out/Messages.apk
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
APP=$HERE "$HERE/../tools/build-app.sh"
mv "$HERE/out/Hy300Home.apk" "$HERE/out/Messages.apk"
rm -f "$HERE"/out/{base,unsigned,aligned}.apk "$HERE"/out/*.idsig
python3 "$HERE/test/api30.py" "${ANDROID_HOME:-$HOME/Library/Android/sdk}" "$HERE/out/Messages.apk"
shasum -a 256 "$HERE/out/Messages.apk"
