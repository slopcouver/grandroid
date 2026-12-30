#!/bin/bash
# Checks and pictures for projector E's home screen, on the Mac, with no projector.
#   test/run.sh             checks, and pictures into ../screens
# Needs the Android SDK and Android Studio (for layoutlib, its screen drawing code).
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
AS="/Applications/Android Studio.app/Contents"
J="$AS/jbr/Contents/Home/bin"
LL="$AS/plugins/design-tools/resources/layoutlib/data"
CP=$(find "$AS/lib" "$AS/plugins/android/lib" -name '*.jar' | tr '\n' ':')
CP="$AS/plugins/design-tools/lib/layoutlib.jar:$CP"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT

"$J/javac" --release 17 -d "$T/logic" "$HERE"/../src/ca/grandroid/hy300/home/{Logic,Board,Mount,Scenes,Videos,Photos,Help,Frame,Fire,Fires,Fade,Family,ForYou,Steady,Devices}.java "$HERE/LogicTest.java"
"$J/java" -cp "$T/logic" ca.grandroid.hy300.home.LogicTest

"$J/javac" -nowarn -XDsuppressNotes -cp "$CP" -d "$T/ui" $(find "$HERE/../src" -name '*.java') "$HERE/Render.java" "$HERE/Pictures.java" "$HERE/JobService.java" "$HERE/HomeScreenTest.java"
mkdir -p "$HERE/../screens"
"$J/java" -cp "$T/ui:$CP" --add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.io=ALL-UNNAMED \
  -Duser.timezone=America/Los_Angeles -Dsdk.data="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platforms/android-36/data" \
  ca.grandroid.hy300.home.HomeScreenTest "$LL" "$HERE/../screens"
