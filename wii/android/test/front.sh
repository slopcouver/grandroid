#!/bin/bash
# Pictures of the games front page and Woolly Owls' words, on the Mac, with no projector: test/front.sh <out folder>. Needs Android Studio.
set -euo pipefail
cd "$(dirname "$0")/.."; O=${1:?out folder}
AS="/Applications/Android Studio.app/Contents"; J="$AS/jbr/Contents/Home/bin"
CP="$AS/plugins/design-tools/lib/layoutlib.jar:$(find "$AS/lib" "$AS/plugins/android/lib" -name '*.jar' | tr '\n' ':')"
T=$(mktemp -d)
"$J/javac" -nowarn -XDsuppressNotes -cp "$CP" -d "$T" games/src/ca/grandroid/lean/{Front,Grade,Hold,Board,Owls,Shapes,OwlArt,Together,Wire,Connect,ConnectView,Steps,Dance,Flock,DanceArt,Words,DanceView,Feel,Balance,Ride,Tide,Coast,SurfArt,RideView,BalanceView,Hands,Tune,Song,Mix,Clock,Band,Goose,GooseArt,GooseView}.java common/ca/grandroid/wii/{Remotes,Names,Nodes}.java test/{Render,FrontTest,OwlsDump,TogetherDump,RemotesTest,DanceDump,RideTest,RideDump,GooseDump}.java
"$J/java" -cp "$T:$CP" --add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.io=ALL-UNNAMED \
  -Dsdk.data="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platforms/android-36/data" \
  ca.grandroid.lean.FrontTest "$AS/plugins/design-tools/resources/layoutlib/data" ../games "$O"
