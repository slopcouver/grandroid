#!/bin/bash
# Compress + encrypt a verified raw dump and store two copies on separate disks; verify both round-trip.
# Usage: A=<folder on one disk> B=<folder on another disk> seal-backup.sh read1.img NAME
set -euo pipefail
RAW=$1; NAME=$2
PASS=~/.config/hy300/backup.pass
A=${A:?folder on one disk}; B=${B:?folder on another disk}
mkdir -p $A $B; chmod 700 $A $B
want=$(cut -d' ' -f1 "$RAW.sha256")
zstd -T8 -12 -q -c "$RAW" | gpg --batch --yes --quiet --pinentry-mode loopback --passphrase-file $PASS \
    --symmetric --cipher-algo AES256 --compress-algo none -o $A/$NAME.img.zst.gpg
cp $A/$NAME.img.zst.gpg $B/$NAME.img.zst.gpg.part && mv $B/$NAME.img.zst.gpg.part $B/$NAME.img.zst.gpg
for c in $A $B; do
  got=$(gpg --batch --quiet --pinentry-mode loopback --passphrase-file $PASS -d $c/$NAME.img.zst.gpg | zstd -dc | sha256sum | cut -d' ' -f1)
  [ "$got" = "$want" ] && echo "OK  $c/$NAME.img.zst.gpg  round-trip sha256 $want" || { echo "BAD $c ($got)"; exit 1; }
  sha256sum $c/$NAME.img.zst.gpg > $c/$NAME.img.zst.gpg.sha256
done
cp "$RAW.sha256" "${RAW%.img}.parts.json" $A/ 2>/dev/null || true
cp "$RAW.sha256" "${RAW%.img}.parts.json" $B/ 2>/dev/null || true
ls -l $A $B
