#!/bin/bash
# The demo videos, from the real games and screens, on this Mac: no projector, no network, nothing downloaded.
#   demos/make.sh                 all of them
#   demos/make.sh goose           one: goose ducks dance owls kites lean fire home message all (all is the reel)
#   demos/make.sh sound goose     the sound again, on the pictures already made
#   demos/make.sh scan goose      only prints what happens when in a game, to choose another piece
# Needs Android Studio and the SDK (as test/front.sh does), Google Chrome, node, ffmpeg, cwebp, and playwright-core in some project's node_modules (or PLAYWRIGHT=/path/to/it).
# Unfinished pieces go to DEMOS_WORK, or a folder of its own in the system's temporary place.
set -euo pipefail
D=$(cd "$(dirname "$0")" && pwd); R=$(dirname "$D"); W=${DEMOS_WORK:-${TMPDIR:-/tmp}/grandroid-demos}; mkdir -p "$W" "$D/full" "$D/web"
AS="/Applications/Android Studio.app/Contents"; J="$AS/jbr/Contents/Home/bin"; L="$AS/plugins/design-tools/resources/layoutlib/data"
CP="$AS/plugins/design-tools/lib/layoutlib.jar:$(find "$AS/lib" "$AS/plugins/android/lib" -name '*.jar' | tr '\n' ':')"
O=(--add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.io=ALL-UNNAMED -Duser.timezone=America/Los_Angeles -Dsdk.data="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platforms/android-36/data")
if [ -z "${PLAYWRIGHT:-}" ]; then for p in "$R"/../*/node_modules/playwright-core; do [ -d "$p" ] && PLAYWRIGHT=$(cd "$p" && pwd) && break; done; fi; export PLAYWRIGHT
GAMES="goose ducks dance owls kites"

compile() { mkdir -p "$W/c-$1"; "$J/javac" -nowarn -XDsuppressNotes -cp "$CP" -d "$W/c-$1" "${@:2}"; }
play() { "$J/java" "${O[@]}" -cp "$W/c-games:$CP" ca.grandroid.lean.Demo "$L" "$@"; }
games() { [ -n "${built:-}" ] && return; built=1; cd "$R/wii/android"; local g=games/src/ca/grandroid/lean
  compile games $(ls $g/*.java | grep -v -e Activity -e /Stage -e /Screen) common/ca/grandroid/wii/*.java test/{Render,FrontTest,OwlsDump,TogetherDump,RemotesTest,DanceDump,RideTest,RideDump,GooseDump,GooseSound,SwingTest,OwlsTest,Replay}.java "$D"/src/games/*.java; cd "$D"; }

# ---- each makes $W/<name>.mkv, 1280x720, 30 a second, nothing lost ----
game() { games; mkdir -p "$W/$1"; play "$1" "$W/$1"; node "$D/src/draw.mjs" "$W/$1" "$W/$1.mkv"; }
stills() {      # name, then seconds and picture, seconds and picture ...
  local n=$1 k=0; shift; : > "$W/$n.txt"
  while [ $# -gt 0 ]; do echo "file '$2'" >> "$W/$n.txt"; echo "duration $1" >> "$W/$n.txt"; k=$(echo "$k + $1" | bc); last=$2; shift 2; done; echo "file '$last'" >> "$W/$n.txt"
  ffmpeg -v error -y -f concat -safe 0 -i "$W/$n.txt" -vf "fps=30,format=gbrp" -t "$k" -c:v libx264rgb -qp 0 -preset veryfast -threads 3 "$W/$n.mkv"; }
homes() { [ -n "${housed:-}" ] && return; housed=1; mkdir -p "$W/home/screens"; ln -sfn "$R/home/assets" "$W/home/assets"
  compile home $(find "$R/home/src" -name '*.java') "$R"/home/test/{Render,Pictures,JobService,HomeScreenTest}.java "$D"/src/home/*.java
  "$J/java" "${O[@]}" -cp "$W/c-home:$CP" ca.grandroid.hy300.home.DemoHome "$L" "$W/home/screens"; }
home() { homes; local s=$W/home/screens
  stills home 0.9 $s/youtube.png 0.7 $s/games.png 0.7 $s/fireplace.png 0.7 $s/more.png 0.9 $s/airplay.png 3.2 $s/airplay-page.png 0.9 $s/airplay-again.png 0.7 $s/back-1.png 0.7 $s/back-2.png 0.8 $s/back-3.png; }
message() { homes; cd "$R/messages"; compile messages $(find src -name '*.java') test/{Render,Pictures,MacServer,ServerTest,ScreenTest}.java "$D"/src/messages/*.java
  "$J/java" "${O[@]}" -cp "$W/c-messages:$CP" -Dpage=assets/page ca.grandroid.sharing.DemoMessage "$L" "$W/message" "$(mktemp -d)"; cd "$D"
  local h=$W/home/screens m=$W/message; stills message 1.2 $h/m-none.png 1.5 $h/m-new.png 1.0 $h/m-new-chosen.png 4.3 $m/tv-note.png 2.6 $m/tv-sent.png; }
lean() { node "$D/src/lean.mjs" "$W/lean" "$W/lean.mkv"; }
fire() { node "$D/src/fire.mjs" "$W/fire" "$W/fire.mkv"; }
make1() { case $1 in home|message|lean|fire) $1 ;; all) reel ;; *) game "$1" ;; esac; }
# The best of each, plain cuts: name, from, seconds
reel() { local cuts="kites:1.5:4.5 owls:4.0:4.6 goose:4.0:4.8 ducks:2.5:4.2 salmon:0:4.4 dance:6:4.5 home:0.4:2.6 message:5.4:5.0" in=() f="" i=0 c n a t
  for c in $cuts; do IFS=: read -r n a t <<< "$c"; [ -f "$W/$n.mkv" ] || make1 "$n"; in+=(-ss "$a" -t "$t" -i "$W/$n.mkv"); f+="[$i:v]setpts=PTS-STARTPTS,fps=30[v$i];"; i=$((i + 1)); done
  for ((c = 0; c < i; c++)); do f+="[v$c]"; done
  ffmpeg -v error -y "${in[@]}" -filter_complex "${f}concat=n=$i:v=1:a=0" -c:v libx264rgb -qp 0 -preset veryfast -threads 3 "$W/all.mkv"; }

# ---- what is kept ----
TO709="out_color_matrix=bt709:out_range=tv:flags=lanczos+accurate_rnd+full_chroma_int" TAGS=(-color_primaries bt709 -color_trc bt709 -colorspace bt709 -color_range tv)
small() {       # raises the squeeze until it fits
  local n=$1 most=1000000 q; case $n in all|fire) most=2200000 ;; esac
  for q in 23 25 27 29 31 33 35 37; do ffmpeg -v error -y -i "$W/$n.mkv" -an -vf "scale=960:540:$TO709,format=yuv420p" -c:v libx264 -profile:v high -preset slow -crf $q -threads 4 "${TAGS[@]}" -movflags +faststart "$D/web/$n.mp4"; [ "$(stat -f %z "$D/web/$n.mp4")" -le $most ] && break; done
  for q in 30 33 36 39 42 45 48; do ffmpeg -v error -y -i "$W/$n.mkv" -an -vf "scale=960:540:$TO709,format=yuv420p" -c:v libvpx-vp9 -b:v 0 -crf $q -deadline good -cpu-used 2 -row-mt 1 -threads 4 "${TAGS[@]}" "$D/web/$n.webm"; [ "$(stat -f %z "$D/web/$n.webm")" -le $most ] && break; done; }
keep() { local n=$1 at; ffmpeg -v error -y -i "$W/$n.mkv" -an -vf "scale=$TO709,format=yuv420p" -c:v libx264 -profile:v high -preset slow -crf 20 -threads 4 "${TAGS[@]}" -movflags +faststart "$D/full/$n.mp4"
  small "$n"
  case $n in goose) at=0.1 ;; ducks) at=5.4 ;; dance) at=7.1 ;; owls) at=5.4 ;; kites) at=3 ;; message) at=5 ;; lean) at=4.6 ;; fire) at=12.5 ;; all) at=2 ;; *) at=0 ;; esac      # the picture shown before it plays
  ffmpeg -v error -y -ss $at -i "$W/$n.mkv" -frames:v 1 "$W/$n-poster.png"; cwebp -quiet -q 84 -m 6 "$W/$n-poster.png" -o "$D/web/$n.webp"
  hear "$n"; echo "$n: done"; }
# The game's own sound, only made louder or softer as a whole so that the videos match. full/<name>-sound.mp4 beside the silent one; the small ones get it inside.
hear() { local n=$1 w=$W/$1/sound.wav gain f t; [ -f "$w" ] || return 0
  gain=$(ffmpeg -hide_banner -i "$w" -af ebur128=peak=true -f null - 2>&1 | awk '/^ *I:/{i=$2} /^ *Peak:/{p=$2} END{g=-20-i; if (g > -1.5-p) g=-1.5-p; printf "%.1f", g}')
  f="volume=${gain}dB,afade=t=in:d=0.01,areverse,afade=t=in:d=0.25,areverse,aresample=48000"; t=$W/$n-heard
  ffmpeg -v error -y -i "$D/full/$n.mp4" -i "$w" -map 0:v -map 1:a -c:v copy -af "$f" -c:a aac -b:a 128k -shortest -movflags +faststart "$D/full/$n-sound.mp4"
  ffmpeg -v error -y -i "$D/web/$n.mp4" -i "$w" -map 0:v -map 1:a -c:v copy -af "$f" -c:a aac -b:a 96k -shortest -movflags +faststart "$t.mp4"; mv "$t.mp4" "$D/web/$n.mp4"
  ffmpeg -v error -y -i "$D/web/$n.webm" -i "$w" -map 0:v -map 1:a -c:v copy -af "$f" -c:a libopus -b:a 80k -shortest "$t.webm"; mv "$t.webm" "$D/web/$n.webm"; echo "$n: sound, $gain dB"; }


if [ "${1:-}" = scan ]; then games; "$J/java" ${SCAN:-} -cp "$W/c-games:$CP" ca.grandroid.lean.Demo - "$2" scan; exit; fi
if [ "${1:-}" = sound ]; then shift; games; for n in ${*:-$GAMES}; do mkdir -p "$W/$n"; play "$n" "$W/$n"; hear "$n"; done; exit; fi
for n in ${*:-$GAMES lean fire home message all}; do case " $GAMES lean fire home message all " in *" $n "*) [ -n "${DRAWN:-}" ] || make1 "$n"; keep "$n" ;; *) echo "not one of: $GAMES lean fire home message all" >&2; exit 2 ;; esac; done
