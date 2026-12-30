#!/usr/bin/env python3
"""List every APK (path, package, SHA-256) in stock vs clean ext4 images, from the images themselves.

Usage (in hy300-tools): pkg-diff.py STOCK_DIR CLEAN_DIR OUT.json
Each dir holds system_b.img, vendor_b.img, product_b.img (HY300_SLOT=a for slot a).
Scratch files go in $HY300_WORK/out/tmp (default /w).
"""
import hashlib, json, os, re, subprocess, sys, tempfile

W = os.environ.get("HY300_WORK", "/w")
SLOT = os.environ.get("HY300_SLOT", "b")
ROOTS = {"system": ["/system/app", "/system/priv-app", "/system/framework"],
         "product": ["/app", "/priv-app", "/overlay"],
         "vendor": ["/app", "/overlay"]}


def inventory(d):
    res = {}
    for part, roots in ROOTS.items():
        img = f"{d}/{part}_{SLOT}.img"
        with tempfile.TemporaryDirectory(dir=f"{W}/out/tmp") as t:
            for r in roots:
                dst = f"{t}{os.path.dirname(r)}"
                os.makedirs(dst, exist_ok=True)
                subprocess.run(["/sbin/debugfs", "-R", f"rdump {r} {dst}", img], capture_output=True)
            for dp, _, fn in os.walk(t):
                for n in fn:
                    if not n.endswith(".apk"):
                        continue
                    p = os.path.join(dp, n)
                    b = subprocess.run(["aapt", "dump", "badging", p], capture_output=True, text=True).stdout
                    m = re.search(r"package: name='([^']+)'(?:.*versionName='([^']*)')?", b)
                    key = f"{part}:{os.path.relpath(p, t)}"
                    res[key] = {"package": m.group(1) if m else "?",
                                "version": (m.group(2) or "") if m else "",
                                "sha256": hashlib.sha256(open(p, "rb").read()).hexdigest()}
    return res


stock, clean = inventory(sys.argv[1]), inventory(sys.argv[2])
diff = {"removed": {k: v for k, v in stock.items() if k not in clean},
        "added": {k: v for k, v in clean.items() if k not in stock},
        "changed": {k: {"stock": stock[k], "clean": clean[k]} for k in stock
                    if k in clean and stock[k]["sha256"] != clean[k]["sha256"]},
        "unchanged_count": sum(1 for k in stock if k in clean and stock[k] == clean[k]),
        "stock_count": len(stock), "clean_count": len(clean)}
json.dump({"diff": diff, "stock": stock, "clean": clean}, open(sys.argv[3], "w"), indent=1)
print(json.dumps({k: (len(v) if isinstance(v, dict) else v) for k, v in diff.items()}))
for k in ("removed", "added", "changed"):
    for p, v in sorted(diff[k].items()):
        print(k, p, v["package"] if "package" in v else v["clean"]["package"] + " " + v["stock"]["version"] + " -> " + v["clean"]["version"])
