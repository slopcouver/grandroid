#!/bin/bash
# The real server on this Mac, only on 127.0.0.1, to try the page in a browser.
#   test/serve.sh [folder]
# Then open http://127.0.0.1:8020 and type the numbers it prints. Commands while it runs, one on each line:
#   fresh (new numbers)   see, thumb (the newest message)   off, on   room 5000000   end
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd); cd "$HERE/.."
J="/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
IN=${1:-$T/data}; mkdir -p "$IN" "$T/c"
S=src/ca/grandroid/sharing
"$J/javac" --release 17 -nowarn -d "$T/c" $S/{Json,Refused,Message,Words,Kinds,Safe,Phones,Store,Net,Server,Hands}.java test/MacServer.java
echo "http://127.0.0.1:8020"
{ echo code; cat; } | "$J/java" -Djava.awt.headless=true -Dpage=assets/page -cp "$T/c" ca.grandroid.sharing.MacServer "$IN" 8020 projector-maple.example.ts.net
