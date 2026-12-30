#!/bin/bash
# Live read-only eMMC dump of an HY300 over adb, in 256 MiB chunks streamed to a Linux computer (no copy on the Mac).
# Resumable: a chunk already there with the right size is kept. Each chunk is its own gzip stream, so
# its gunzip checks CRC32 + length (transfer integrity). Writes nothing on the projector.
# Usage: adb-dump.sh <ip:port> <label>
set -uo pipefail
DEV=$1; LABEL=$2
ADB=~/Library/Android/sdk/platform-tools/adb
BR=${BR:?ssh address of the computer that keeps the copy}
OUT=${OUT:?folder there}/$LABEL.chunks
CH=64   # 64 x 4 MiB = 256 MiB per chunk
$ADB connect "$DEV" >/dev/null 2>&1
SECTORS=$($ADB -s "$DEV" shell cat /sys/block/mmcblk0/size | tr -d '\r')
BYTES=$((SECTORS*512)); BS=4194304; NBLK=$(( (BYTES+BS-1)/BS )); NCH=$(( (NBLK+CH-1)/CH ))
echo "mmcblk0: $SECTORS sectors, $NCH chunks"
ssh $BR "mkdir -p $OUT && chmod 700 $(dirname $OUT) $OUT"
start=$(date +%s)
for ((i=0; i<NCH; i++)); do
  want=$(( i<NCH-1 ? CH*BS : BYTES-(NCH-1)*CH*BS ))
  f=$(printf "%s/%03d.bin" $OUT $i)
  for try in 1 2 3 4 5 6; do
    have=$(ssh $BR "stat -c %s $f 2>/dev/null || echo 0")
    [ "$have" = "$want" ] && break
    $ADB connect "$DEV" >/dev/null 2>&1
    $ADB -s "$DEV" exec-out "dd if=/dev/block/mmcblk0 bs=$BS skip=$((i*CH)) count=$CH 2>/dev/null | gzip -1" \
      | ssh $BR "gzip -dc > $f.part && [ \$(stat -c %s $f.part) = $want ] && mv $f.part $f || { rm -f $f.part; exit 1; }" \
      || { echo "chunk $i try $try failed"; sleep 5; }
  done
  have=$(ssh $BR "stat -c %s $f 2>/dev/null || echo 0")
  [ "$have" = "$want" ] || { echo "chunk $i FAILED after retries"; exit 1; }
  echo "chunk $i/$NCH ok  ($(( $(date +%s)-start )) s)"
done
ssh $BR "cat $OUT/[0-9][0-9][0-9].bin > $OUT/../$LABEL.img && sha256sum $OUT/../$LABEL.img | cut -d' ' -f1 > $OUT/../$LABEL.img.sha256 && stat -c %s $OUT/../$LABEL.img && cat $OUT/../$LABEL.img.sha256 | cut -c1-16"
echo "done in $(( $(date +%s)-start )) s, expected $BYTES bytes"
