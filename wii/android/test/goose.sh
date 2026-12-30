#!/bin/bash
# Pictures of Follow the Goose, drawn on a Linux computer: test/goose.sh <out folder>, then test/front.sh <the same folder> for the words.
set -eo pipefail; LINUX=${LINUX:?ssh name of a Linux computer with node}; cd "$(dirname "$0")/.."; S=${1:?out folder}; G=games/src/ca/grandroid/lean; O=$S/goose; mkdir -p $O
T=$(mktemp -d); JAR=~/Library/Android/sdk/platforms/android-36/android.jar
javac -nowarn -cp $JAR -d $T $(find common games/src -name '*.java') test/{GooseDump,OwlsDump}.java 2>&1 | grep -v ^Note || true
java -cp $T ca.grandroid.lean.GooseDump > $O/d.json
R=$(ssh "$LINUX" 'mktemp -d /tmp/goose.XXXXXX'); scp -qC $O/d.json test/kites-check.cjs $LINUX:$R/; P=${PLAYWRIGHT:?folder of playwright there}
ssh "$LINUX" "cd $R && timeout 170 node kites-check.cjs $P d.json . glow 16"; scp -q "$LINUX:$R/k*.png" $O/; ssh "$LINUX" "rm -rf $R"
