#!/usr/bin/env python3
"""Read Android dynamic-partition (LP) metadata from a raw eMMC image's super region. Prints partitions and extents.
Usage: python3 -I lp-dump.py IMAGE SUPER_FIRST_LBA"""
import struct, sys, json
img, lba = sys.argv[1], int(sys.argv[2])
f = open(img, "rb"); base = lba * 512
f.seek(base + 4096); g = f.read(52)
magic, gsize, = struct.unpack_from("<II", g, 0)
assert magic == 0x616c4467, hex(magic)
mmax, slots, lbs = struct.unpack_from("<III", g, 40)
print(json.dumps({"geometry": {"metadata_max_size": mmax, "slot_count": slots, "logical_block_size": lbs}}))
for slot in range(slots):
    off = base + 4096 + 4096 * 2 + slot * mmax   # primary metadata copies follow the two geometry copies
    f.seek(off); h = f.read(256)
    hm, maj, mnr, hsz = struct.unpack_from("<IHHI", h, 0)
    if hm != 0x414c5030: print("slot", slot, "no header", hex(hm)); continue
    tsz = struct.unpack_from("<I", h, 44)[0]
    def tdesc(i): return struct.unpack_from("<III", h, 80 + 12 * i)   # offset, num_entries, entry_size
    t = f.read(0); f.seek(off + hsz); tables = f.read(tsz)
    po, pn, pe = tdesc(0); eo, en, ee = tdesc(1); go, gn, ge = tdesc(2)
    groups = [tables[go + i*ge: go + i*ge + 36].split(b"\0")[0].decode() for i in range(gn)]
    ext = [struct.unpack_from("<QIQI", tables, eo + i*ee) for i in range(en)]
    out = []
    for i in range(pn):
        p = tables[po + i*pe: po + (i+1)*pe]
        name = p[:36].split(b"\0")[0].decode(); attrs, fi, ne, gi = struct.unpack_from("<IIII", p, 36)
        exts = [{"sectors": e[0], "type": e[1], "phys_sector": e[2]} for e in ext[fi:fi+ne]]
        out.append({"name": name, "attrs": attrs, "group": groups[gi], "extents": exts,
                    "bytes": sum(e["sectors"] for e in exts) * 512})
    print(json.dumps({"slot": slot, "version": f"{maj}.{mnr}", "groups": groups, "partitions": out}))
