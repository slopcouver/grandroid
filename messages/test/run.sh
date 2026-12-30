#!/bin/bash
# All checks, on the Mac, with no projector and no phone. Pictures go to ../screens.
#   test/run.sh [server] [tv] [phone]        without words: all three, at the same time
# server: the real server on 127.0.0.1. tv: the real screens, drawn by Android Studio's own copy of
# Android's screen code. phone: the real page in headless Chrome, against the real server.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd); cd "$HERE/.."
export TZ=America/Los_Angeles
AS="/Applications/Android Studio.app/Contents"
J="$AS/jbr/Contents/Home/bin"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
WHAT="${*:-server tv phone}"
S=src/ca/grandroid/sharing
mkdir -p screens "$T/plain" "$T/ui" "$T/data"

"$J/javac" --release 17 -nowarn -d "$T/plain" $S/{Json,Refused,Message,Words,Kinds,Safe,Phones,Store,Net,Server,Hands}.java test/{Pictures,MakeFiles,MacServer,ServerTest}.java

one() { case $1 in
server)
  "$J/java" -Xmx64m -Djava.awt.headless=true -Dpage=assets/page -cp "$T/plain" ca.grandroid.sharing.ServerTest "$T/data" ;;
tv)
  LL="$AS/plugins/design-tools/resources/layoutlib/data"
  CP="$AS/plugins/design-tools/lib/layoutlib.jar:$(find "$AS/lib" "$AS/plugins/android/lib" -name '*.jar' | tr '\n' ':')"
  "$J/javac" -nowarn -XDsuppressNotes -cp "$CP" -d "$T/ui" $(find src -name '*.java') test/{Render,Pictures,MacServer,ServerTest,ScreenTest}.java &&
  "$J/java" -cp "$T/ui:$CP" --add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.io=ALL-UNNAMED \
    -Duser.timezone=America/Los_Angeles -Dpage=assets/page -Dsdk.data="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platforms/android-36/data" \
    ca.grandroid.sharing.ScreenTest "$LL" screens "$T/tv" ;;
phone)
  JAVA="$J/java" CLASSES="$T/plain" WORK="$T/phone" node test/phone.mjs screens ;;
*) echo "server, tv or phone" >&2; return 2 ;;
esac; }

# Each has its own folder and port, so they run side by side; what they say comes one after the other.
jobs=()
for w in $WHAT; do one "$w" > "$T/$w.log" 2>&1 & jobs+=("$w:$!"); done
bad=0
for j in "${jobs[@]}"; do wait "${j#*:}" || { bad=1; echo "FAILED: ${j%%:*}"; }; cat "$T/${j%%:*}.log"; done
exit $bad
