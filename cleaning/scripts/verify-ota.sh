#!/bin/bash
# Independent check of an OTA zip made by make-ota.py, using AOSP's own
# update_payload/paycheck (android12-release, Python 3). Runs in hy300-tools.
#   verify-ota.sh NAME     (reads $W/ota/NAME.json and $W/ota/NAME.zip)
# W is /w for unit A, or HY300_WORK for another unit (e.g. /w/unitE).
# Checks: zip layout and payload_properties hashes, payload + metadata
# signatures against the AOSP test key (the cert in the unit's otacerts.zip),
# full structural check, then applies the payload onto the source images and
# compares every output partition byte-for-byte with the intended target.
set -euo pipefail
N=$1
W=${HY300_WORK:-/w}
O=${HY300_OTA:-$W/ota}  # another folder of updates, e.g. /w/unitE/ota-home
CFG=$O/$N.json
ZIP=$O/$N.zip
T=$(mktemp -d "$W"/out/tmp/verify-$N.XXXX)
PC=/w/tools/update_engine_android12-release/scripts
KEY=/w/tools/aosp-testkey/testkey.pub.pem
export PYTHONPATH=$PC/update_payload

python3 - "$ZIP" "$T" <<'EOF'
import base64, hashlib, struct, sys, zipfile
zp, t = sys.argv[1], sys.argv[2]
z = zipfile.ZipFile(zp)
z.extract("payload.bin", t)
meta = z.read("META-INF/com/android/metadata").decode()
props = dict(l.split("=", 1) for l in z.read("payload_properties.txt").decode().split())
p = open(f"{t}/payload.bin", "rb").read()
assert base64.b64encode(hashlib.sha256(p).digest()).decode() == props["FILE_HASH"]
assert int(props["FILE_SIZE"]) == len(p)
magic, major, msize, sigsize = struct.unpack(">4sQQI", p[:24])
assert magic == b"CrAU" and major == 2
msz = 24 + msize
assert int(props["METADATA_SIZE"]) == msz
assert base64.b64encode(hashlib.sha256(p[:msz]).digest()).decode() == props["METADATA_HASH"]
sys.path.insert(0, "/w/tools/update_engine/gen")
import update_metadata_pb2 as um
sg = um.Signatures(); sg.ParseFromString(p[msz:msz + sigsize])
assert len(sg.signatures) == 1 and len(sg.signatures[0].data) == 256
open(f"{t}/meta.sig", "wb").write(base64.b64encode(sg.signatures[0].data))
# the stock Update app reads payload.bin:OFFSET:SIZE from this line
line = [l for l in meta.splitlines() if "payload.bin" in l][0]
part = [x for x in line.split(",") if "payload.bin" in x][0].split(":")
off, size = int(part[1]), int(part[2])
raw = open(zp, "rb"); raw.seek(off)
assert raw.read(size) == p, "ota-property-files offset/size do not point at payload.bin"
open(f"{t}/msize", "w").write(str(msz))
print("zip layout, properties and offsets: OK")
EOF

python3 $PC/paycheck.py -c -k $KEY -m $T/meta.sig -s "$(cat $T/msize)" -t delta \
  -r $T/report.txt $T/payload.bin && echo "paycheck signatures + structure: OK"

J='import json,sys; c=json.load(open(sys.argv[1])); k=sys.argv[2]; print((" " if k=="name" else ",").join(p[k] for p in c["partitions"]))'
NAMES=$(python3 -c "$J" "$CFG" name)
SRC=$(python3 -c "$J" "$CFG" old)
DST=$(python3 -c "$J" "$CFG" new)
OUTS=""; for n in $NAMES; do OUTS="$OUTS $T/out-$n.img"; done
python3 $PC/paycheck.py $T/payload.bin -k $KEY -s "$(cat $T/msize)" --part_names $NAMES \
  --src_part_paths ${SRC//,/ } --out_dst_part_paths $OUTS
i=0; IFS=, read -ra D <<< "$DST"
ok=1
for n in $NAMES; do
  a=$(sha256sum < "$T/out-$n.img" | cut -c1-64); b=$(sha256sum < "${D[$i]}" | cut -c1-64)
  if [ "$a" = "$b" ]; then echo "apply $n: OK ${a:0:16}"; else echo "apply $n: MISMATCH"; ok=0; fi
  i=$((i+1))
done
rm -rf "$T"
[ $ok = 1 ] && echo "VERIFIED $N"
