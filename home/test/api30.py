#!/usr/bin/env python3
"""Every Android and Java call in the built app must exist in Android 11 (API 30).

The app is compiled against a newer SDK, so the compiler does not notice.
Usage: api30.py SDK_DIR APK
"""
import re, subprocess, sys, xml.etree.ElementTree as ET

# In E's Android 11, but not offered to every app there. Read in E's own framework.jar.
# The build allows it for this app (hidden_api_apps in profile.json), and the app
# manages without it.
ALLOWED = {"android/os/SystemClock.currentNetworkTimeClock()Ljava/time/Clock;"}

sdk, apk = sys.argv[1:3]
api = {c.get("name"): c for c in ET.parse(f"{sdk}/platforms/android-36/data/api-versions.xml").getroot()}
dump = subprocess.run([f"{sdk}/build-tools/36.1.0/dexdump", "-d", apk], capture_output=True, text=True, errors="replace", check=True).stdout


def since(cls, member, kind, floor=1):
    """Lowest API level that has this member on the class or a parent, or None."""
    c = api.get(cls)
    if c is None:
        return None
    floor = max(floor, int(c.get("since") or 1))
    got = [max(floor, int(m.get("since") or 1)) for m in c.findall(kind) if m.get("name") == member]
    for p in c.findall("extends") + c.findall("implements"):
        s = since(p.get("name"), member, kind, max(floor, int(p.get("since") or 1)))
        if s:
            got.append(s)
    return min(got) if got else None


own = set(re.findall(r"Class descriptor  : 'L([^;]+);'", dump))
parent = dict(re.findall(r"Class descriptor  : 'L([^;]+);'.*?Superclass        : 'L([^;]+);'", dump, re.S))
uses = {(c, n + s, "method") for c, n, s in re.findall(r"invoke-\S+ \{[^}]*\}, L([^;]+);\.([^:]+):(\(\S*)", dump)}
uses |= {(c, n, "field") for c, n in re.findall(r"[si](?:get|put)\S* [^,]+(?:, v\d+)?, L([^;]+);\.([^:]+):", dump)}
bad, n = [], 0
for cls, member, kind in sorted(uses):
    inherited = cls in own
    while cls in own:
        cls = parent[cls]
    s = since(cls, member, kind)
    if s is None and inherited:
        continue  # the app's own member
    n += 1
    if (s is None or s > 30) and f"{cls}.{member}" not in ALLOWED:
        bad.append(f"{cls}.{member}: {s}")
print(f"api30: {n} calls checked, {len(bad)} not in Android 11, {len(ALLOWED)} allowed by the build")
sys.exit("\n".join(bad) if bad else 0)
