#!/usr/bin/env python3
"""Per-partition SHA-256 of a raw eMMC image, from its primary GPT. Prints JSON lines.
Usage: python3 -I part-hashes.py IMAGE > IMAGE.parts.json
Regions outside partitions (LBA 0..first, boot0 area, gaps, tail) are hashed too, so every byte is covered."""
import hashlib, json, struct, sys
img = sys.argv[1]
f = open(img, "rb")
f.seek(512); hdr = f.read(92)
assert hdr[:8] == b"EFI PART", "no GPT"
ent_lba, n, esz = struct.unpack_from("<QII", hdr, 72)
f.seek(ent_lba * 512); raw = f.read(n * esz)
parts = []
for i in range(n):
    e = raw[i*esz:(i+1)*esz]
    if e[:16] == b"\0"*16: continue
    first, last = struct.unpack_from("<QQ", e, 32)
    name = e[56:128].decode("utf-16le").rstrip("\0")
    parts.append((first, last, name))
parts.sort()
f.seek(0, 2); total = f.tell() // 512
regions, pos = [], 0
for first, last, name in parts:
    if first > pos and pos == 0:
        # raw Allwinner areas before the first GPT partition (upstream h713/dump.py, facts.py)
        cuts = [(0, "mbr+gpt"), (16, "boot0@16"), (256, "boot0@256"), (12288, "secure-storage"),
                (14336, "raw-14336"), (24576, "boot-package@24576"), (32800, "boot-package@32800")]
        cuts = [c for c in cuts if c[0] < first]
        for k, (a, nm) in enumerate(cuts):
            b = cuts[k+1][0] - 1 if k + 1 < len(cuts) else first - 1
            regions.append((a, b, nm))
    elif first > pos: regions.append((pos, first - 1, f"(gap {pos}-{first-1})"))
    regions.append((first, last, name)); pos = last + 1
if pos < total: regions.append((pos, total - 1, f"(tail {pos}-{total-1})"))
for first, last, name in regions:
    h = hashlib.sha256(); f.seek(first * 512); left = (last - first + 1) * 512
    while left:
        b = f.read(min(left, 8 << 20))
        if not b: sys.exit(f'short image at {name}')
        h.update(b); left -= len(b)
    print(json.dumps({"name": name, "first": first, "last": last, "sectors": last-first+1, "sha256": h.hexdigest()}))
