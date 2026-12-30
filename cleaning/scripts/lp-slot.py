#!/usr/bin/env python3
"""Turn what lp-dump.py prints into the small file build-clean.py wants: where each partition of one slot sits inside super.
Usage: python3 -I lp-dump.py IMAGE SUPER_FIRST_LBA | python3 -I lp-slot.py SLOT > lp-slotSLOT.json"""
import json, sys
slot = int(sys.argv[1]); s = next(m for m in map(json.loads, sys.stdin) if m.get("slot") == slot)
print(json.dumps({p["name"]: [[e["phys_sector"], e["sectors"]] for e in p["extents"]] for p in s["partitions"] if p["extents"]}))
