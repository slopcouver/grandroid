#!/usr/bin/env python3
"""Extract logical partitions from the super region of a raw eMMC image, following the LP extents of one metadata slot.
Usage: python3 -I lp-extract.py IMAGE SUPER_FIRST_LBA SLOT OUTDIR [name ...]"""
import json, os, subprocess, sys
img, lba, slot, out = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), sys.argv[4]
want = set(sys.argv[5:])
here = os.path.dirname(os.path.abspath(__file__))
meta = [json.loads(l) for l in subprocess.check_output([sys.executable, "-I", os.path.join(here, "lp-dump.py"), img, str(lba)]).splitlines()]
s = next(m for m in meta if m.get("slot") == slot)
os.makedirs(out, exist_ok=True)
src = open(img, "rb")
for p in s["partitions"]:
    if (want and p["name"] not in want) or not p["extents"]: continue
    with open(os.path.join(out, p["name"] + ".img"), "wb") as o:
        for e in p["extents"]:
            assert e["type"] == 0, "only linear extents"
            src.seek(lba * 512 + e["phys_sector"] * 512); left = e["sectors"] * 512
            while left:
                b = src.read(min(left, 8 << 20)); o.write(b); left -= len(b)
    print(p["name"], p["bytes"])
