#!/usr/bin/env python3
"""Build the cleaned, Google-free HY300 Android image from the unit's own dump.

Runs inside the hy300-tools container (debugfs, aapt) with the work
tree mounted at /w. Pure offline: nothing here talks to the projector.

Inputs (all pinned by SHA-256 in PINS below):
  /w/stock/slot_b/{system,vendor,product}_b.img  ext4 images taken from super (slot b, live)
  /w/stock/super_stock.img                       the stock super partition (2 GiB)
  /w/stock/boot/vendor_boot_b.img, vbmeta_b.img
  /w/webview/1776907/chrome-android/apks/SystemWebView.apk
  /w/inputs/Hy300Home.apk (or the profile's home_apk)

Outputs: /w/out/<variant>/  (raw partition images, super image, write plan, manifest)
"""
import hashlib, json, os, re, shutil, struct, subprocess, sys, tempfile, xml.dom.minidom

W = os.environ.get("HY300_WORK", "/w")  # another unit: its own tree, e.g. /w/unitB
OUT = f"{W}/out"
DEBUGFS = "/sbin/debugfs"
FIXED_TIME = "20261217000000"  # all new/changed inodes get this mtime/ctime/atime
# debugfs takes "now" from this for crtime, parent dirs and the superblock,
# which makes the images byte-reproducible.
os.environ["E2FSPROGS_FAKE_TIME"] = "1797465600"  # 2026-12-17 00:00 UTC

# Per-device profile. Defaults are unit A (HY300 Pro) exactly, so A's build
# stays byte-identical. Another unit passes HY300_PROFILE=/w/profile.json
# (see cleaning/profiles).
PROFILE = {
    "stock_incremental": "eng.projector.20241211.154238",
    "build_incremental": "grandroid.20261217.2",
    "incremental_refs": 4,       # times the incremental appears in /system/build.prop
    "slot": "b",                 # slot the stock images were taken from (the live one)
    "lp_json": "lp-slot1.json",  # extents of that slot's partitions in super
    "label_like_apk": "/app/HotackSettingsT08_QZ/HotackSettingsT08_QZ.apk",  # product-image APK whose SELinux label the WebView copies
    "extra_remove": [],          # [image, path, reason] added to REMOVE for this unit
    # Everything below is off for unit A. A new unit should set them all.
    "keep": [],                  # [image, path, reason]: on A's REMOVE list, but this unit needs it
    "strict_remove": False,      # true: stop if a path to remove is not in the image
    "expected_absent": [],       # [image, path, reason]: checked, and known not to exist on this unit
    "stock_sha256": {},          # {part: sha256} of the stock images; stop if they differ
    "extra_hosts": [],           # more names for the block list
    "extra_ueventd": {},         # {node: [mode, user, group]}, on top of UEVENTD_FIX
    "ueventd_absent": [],        # UEVENTD_FIX nodes this unit's ueventd.rc has no line for (checked, not skipped)
    "sysfs_system_only": [],     # sysfs files to hand to system:system 0664 after boot
    "text_remove": [],           # {image, path, pattern (regex, must match once), why}
    "keylayout_edits": [],       # {image, paths, comment_out: [key names], rename: {old: new}, why}
    "home_apk": "Hy300Home.apk", # home app, a file in inputs/
    "default_permissions": {},   # {package: [permissions]} Android gives system apps by itself at first start
    "hidden_api_apps": [],       # system apps that may call parts of Android that are not public yet in Android 11
    "clock_floor": 0,            # seconds since 1970: a start clock older than this is moved forward (hy300-clock.sh). 0: no such step
    "build_prop_set": {},        # {property: value} set in /system/build.prop (defaults Android uses until /data says otherwise)
    "webview_at": "",            # "": new WebView replaces product /app/webview in place. A system folder (e.g.
                                 # "/system/app/webview"): product /app/webview goes and the WebView goes there,
                                 # for a unit whose product image is too small for it
    "extra_apps": [],            # [[name, file in inputs/]]: more apps in /system/app/<name>/<name>.apk (no native libraries)
    "oem_dir": "",               # folder holding the unit's /oem files, copied from its dump's media_data
                                 # ("" = stock/oem). Read only when the stock init loads /oem/*.prop
    "oem_accepted": {},          # {property: why}: changed by us, set back by /oem, and that is acceptable
}
if os.environ.get("HY300_PROFILE"):
    PROFILE.update(json.load(open(os.environ["HY300_PROFILE"])))
STOCK_INCREMENTAL = PROFILE["stock_incremental"]
BUILD_INCREMENTAL = PROFILE["build_incremental"]
S = PROFILE["slot"]
HOME_APK = f"{W}/inputs/{PROFILE['home_apk']}"

PINS = {
    f"{W}/webview/1776907/chrome-android/apks/SystemWebView.apk":
        "3767511273c6891392508f9a6d2c7d3498fda9251560ec905ac92f6c08a4a9fc",
}

# ---------------------------------------------------------------- removals
# (image, path, reason). Paths are inside each ext4 image.
REMOVE = [
    # Our list: OEM telemetry, OEM network OTA, store, Baidu launcher, Google.
    # Kept on purpose: the Softwinner "Update" app and the Rockchip-derived
    # UpdateService. Together they are the USB-stick install path (Settings >
    # System update > USB upgrade -> AbUpdate -> update_engine), i.e. the way
    # back to stock. Their servers are blocked in /system/etc/hosts.
    ("system", "/system/app/EventUploadService-V1", "OEM telemetry (event-api.aodintech.com, Baidu stats)"),
    ("system", "/system/app/HtcOtaUpdate_QZ-V1", "OEM OTA updater (ota.triplesai.com, raw IP 139.199.190.220)"),
    ("system", "/system/app/StoreOS", "OEM app store (store-api.aodintech.com, can pm install)"),
    ("system", "/system/app/HTCLauncherEN_QZ", "OEM launcher with Baidu Mobile Stats + Umeng"),
    ("system", "/system/priv-app/PrebuiltGmsCore", "Google Play services"),
    ("system", "/system/priv-app/PlayStoreTv", "Google Play Store"),
    ("system", "/system/priv-app/GoogleServicesFramework", "Google Services Framework"),
    ("product", "/overlay/GoogleSearchGoOverlay.apk", "overlay for a Google app that is not installed"),
    ("system", "/system/etc/permissions/privapp-permissions-google.xml", "grants for removed Google apps"),
    ("system", "/system/etc/sysconfig/google.xml", "Google sysconfig"),
    ("system", "/system/etc/sysconfig/google_build.xml", "Google sysconfig"),
    ("system", "/system/etc/sysconfig/google_exclusives_enable.xml", "Google sysconfig"),
    ("system", "/system/etc/sysconfig/google-hiddenapi-package-whitelist.xml", "Google sysconfig"),
    ("system", "/system/bin/gmsopt", "boot script that disables Google receivers"),
    ("system", "/system/etc/init/gmsopt.rc", "starts gmsopt"),
    ("system", "/system/bin/appsdisable", "boot script that disables Google receivers"),
    ("system", "/system/etc/init/appsdisable.rc", "starts appsdisable"),
    # Security findings from the dump review
    ("system", "/system/bin/qw", "renamed Koush superuser su daemon, runs as root from boot"),
    ("system", "/system/etc/init/qw.rc", "starts the su daemon (class core)"),
    ("vendor", "/bin/dbgserver", "root debug server: listens on a socket, reads/writes i2c registers"),
    ("vendor", "/etc/init/dbgserver.rc", "starts dbgserver"),
    ("system", "/system/bin/replace_file.sh", "root script: mounts bootloader_a, copies files and APKs from any USB stick"),
    ("system", "/system/bin/preinstall", "root-started script that installs any APK found in /*/preinstall"),
    ("system", "/system/etc/init/preinstall.rc", "starts preinstall"),
    ("system", "/system/bin/logcatshell.sh", "copies logcat + kernel log to /sdcard every boot"),
    ("system", "/system/etc/init/logcatshell.rc", "starts logcatshell"),
    ("system", "/system/bin/eshare.sh", "leftover eShare script, app not installed"),
    ("system", "/system/bin/iosimu", "leftover eShare/AirPlay binary, app not installed"),
    ("system", "/system/app/DragonBox", "factory test, auto-starts when a USB stick is mounted"),
    ("system", "/system/app/DragonAgingTV", "factory burn-in test"),
    ("system", "/system/app/DragonAtt", "factory test"),
    ("product", "/app/HYK_TEST_T08-V2", "factory test app (system uid)"),
    ("product", "/app/HtcOfficeSuite", "MobiSystems OfficeSuite bloat, 169 MB"),
    ("system", "/system/app/RKMusic", "old music player with Baidu/QQ music endpoints"),
    ("system", "/system/app/NFXAccessibility", "Netflix accessibility hook, Netflix not installed"),
] + [tuple(x) for x in PROFILE["extra_remove"]]
KEEP = {(i, p) for i, p, _ in PROFILE["keep"]}
assert KEEP <= {(i, p) for i, p, _ in REMOVE}, "a keep entry is not on the removal list"
REMOVE = [r for r in REMOVE if (r[0], r[1]) not in KEEP]
EXPECTED_ABSENT = {(i, p): why for i, p, why in PROFILE["expected_absent"]}

# Hosts blocked in /system/etc/hosts. HotackSettings (keystone/focus, must stay)
# embeds Baidu Mobile Stats + Umeng and runs as the system uid, so it cannot be
# denied network by permission. Blocking by name is the firmware-level fence.
BLOCK_HOSTS = sorted(set("""
hmma.baidu.com dxp.baidu.com mtjsocket.baidu.com mtj.baidu.com hm.baidu.com
box.zhangmen.baidu.com
alog.umeng.com ulogs.umeng.com ulogs.umengcloud.com plbslog.umeng.com
utoken.umeng.com ucc.umeng.com cnlogs.umeng.com errlog.umeng.com pslog.umeng.com
ccs.umeng.com aspect-upush.umeng.com msg.umeng.com oc.umeng.com
event-api.aodintech.com store-api.aodintech.com api.aodintech.com
ota.triplesai.com otaapi.triplesai.com
api.bigbigcloud.cn ws.bigbigcloud.cn
api.ipdatacloud.com forum.alliwava.com
""".split()) | set(PROFILE["extra_hosts"]))

# ueventd: device nodes that stock leaves world-writable. mmcblk0 = the whole
# eMMC (bootloader, keys); input = every key press on the remote.
UEVENTD_FIX = {
    "/dev/block/mmcblk0": ("0660", "system", "system"),
    "/dev/input/*": ("0660", "system", "input"),
    "/dev/hidraw*": ("0660", "system", "audio"),
    "/dev/i2c-2": ("0660", "system", "system"),
    "/dev/mcu_comm": ("0660", "system", "system"),
    "/dev/sunxi_smc": ("0660", "system", "system"),
    "/dev/sr0": ("0660", "system", "system"),
}
UEVENTD_FIX.update({k: tuple(v) for k, v in PROFILE["extra_ueventd"].items()})


# Enforcing variant only: accesses the stock unit needs, taken from the live
# unit's own SELinux denial log (17 Dec, full boot, permissive=1). Denials from
# things we remove (qw, Google apps) and from the adb shell are left out.
ENFORCING_ALLOW = [
    ("bootanim", "vfat", "dir", "search"),
    ("hal_audio_default", "hal_audio_default", "tcp_socket", "accept bind create listen setopt"),
    ("hal_audio_default", "system_prop", "file", "getattr map open read"),
    ("hal_audio_default", "vendor_tv_prop", "property_service", "set"),
    ("hal_bootctl_default", "gsi_metadata_file", "dir", "search"),
    ("hal_graphics_composer_default", "default_prop", "property_service", "set"),
    ("hal_graphics_composer_default", "hal_configstore_ISurfaceFlingerConfigs", "hwservice_manager", "find"),
    ("hal_graphics_composer_default", "system_prop", "file", "getattr map open read"),
    ("hal_graphics_composer_default", "system_prop", "property_service", "set"),
    ("init", "oemfs", "dir", "setattr"),
    ("init", "proc", "dir", "add_name"),
    ("init", "proc", "file", "create"),
    ("init", "sysfs", "dir", "add_name"),
    ("init", "sysfs", "file", "open write"),
    ("init", "sysfs_zram", "dir", "add_name"),
    ("kernel", "oemfs", "dir", "add_name search write"),
    ("kernel", "oemfs", "file", "create open read write"),
    ("migrate_legacy_obb_data", "shell_data_file", "dir", "getattr search write"),
    ("multi_ir", "oemfs", "dir", "search"),
    ("netd", "proc_net", "dir", "add_name"),
    ("netd", "proc_net", "file", "create"),
    ("storaged", "debugfs_mmc", "file", "read"),
    ("system_app", "root_block_device", "blk_file", "open read write"),
    ("system_app", "serialno_prop", "file", "getattr open read"),
    ("system_app", "sysfs", "file", "getattr open read"),
    ("system_server", "default_prop", "property_service", "set"),
    ("system_server", "sysfs", "file", "getattr open read write"),
    ("tvserver", "config_prop", "file", "getattr map open read"),
    ("tvserver", "sysfs", "dir", "add_name"),
    ("tvserver", "sysfs", "file", "create"),
    ("vendor_init", "audio_rw_data_file", "dir", "getattr"),
    ("vendor_init", "sysfs", "dir", "add_name"),
    ("vendor_init", "sysfs", "file", "create"),
    ("vendor_init", "sysfs_zram", "dir", "add_name"),
    ("vendor_init", "sysfs_zram", "file", "create"),
]


def sh(*a, **k):
    return subprocess.run(a, check=True, capture_output=True, text=True, **k).stdout


def sha256(p):
    h = hashlib.sha256()
    with open(p, "rb") as f:
        for b in iter(lambda: f.read(1 << 20), b""):
            h.update(b)
    return h.hexdigest()


class Img:
    def __init__(self, path):
        self.path = path
        self.cmds = []

    def q(self, req):
        return subprocess.run([DEBUGFS, "-R", req, self.path], capture_output=True,
                              text=True).stdout

    def ls(self, d):
        out = []
        for line in self.q(f"ls -p {d}").splitlines():
            parts = line.strip().split("/")
            if len(parts) < 7 or parts[5] in (".", ".."):
                continue
            out.append((parts[5], int(parts[2], 8)))
        return out

    def exists(self, p):
        return "File not found" not in subprocess.run(
            [DEBUGFS, "-R", f"stat {p}", self.path], capture_output=True, text=True).stderr

    def is_dir(self, p):
        return "Type: directory" in self.q(f"stat {p}")

    def rm_tree(self, p):
        if self.is_dir(p):
            for name, mode in self.ls(p):
                self.rm_tree(f"{p}/{name}")
            self.cmds.append(f"rmdir {p}")
        else:
            self.cmds.append(f"rm {p}")

    def selinux_of(self, p):
        with tempfile.NamedTemporaryFile(delete=False) as t:
            pass
        subprocess.run([DEBUGFS, "-R", f"ea_get -f {t.name} {p} security.selinux", self.path],
                       capture_output=True)
        v = open(t.name, "rb").read()
        os.unlink(t.name)
        return v

    def put(self, local, dest, like, mode="0100644"):
        """Write local file to dest, owner root:root, SELinux label copied from `like`."""
        ctx = self.selinux_of(like)
        assert ctx.startswith(b"u:object_r:"), (like, ctx)
        cf = tempfile.NamedTemporaryFile(delete=False, dir=f"{W}/out/tmp")
        cf.write(ctx); cf.close()
        if self.exists(dest):
            self.cmds.append(f"rm {dest}")
        self.cmds += [f"write {local} {dest}", f"sif {dest} uid 0", f"sif {dest} gid 0",
                      f"sif {dest} mode {mode}", f"ea_set -f {cf.name} {dest} security.selinux"]
        self.cmds += [f"sif {dest} {t} {FIXED_TIME}" for t in ("mtime", "ctime", "atime")]

    def mkdir(self, d, like):
        ctx = self.selinux_of(like)
        cf = tempfile.NamedTemporaryFile(delete=False, dir=f"{W}/out/tmp")
        cf.write(ctx); cf.close()
        self.cmds += [f"mkdir {d}", f"sif {d} uid 0", f"sif {d} gid 0", f"sif {d} mode 040755",
                      f"ea_set -f {cf.name} {d} security.selinux"]
        self.cmds += [f"sif {d} {t} {FIXED_TIME}" for t in ("mtime", "ctime", "atime")]

    def flush(self):
        if not self.cmds:
            return
        f = tempfile.NamedTemporaryFile("w", delete=False, dir=f"{W}/out/tmp", suffix=".cmds")
        f.write("\n".join(self.cmds) + "\n"); f.close()
        r = subprocess.run([DEBUGFS, "-w", "-f", f.name, self.path], capture_output=True, text=True)
        bad = [l for l in r.stderr.splitlines() if l and not l.startswith("debugfs ")]
        if bad:
            sys.exit(f"debugfs errors on {self.path}:\n" + "\n".join(bad[:20]))
        self.cmds = []


def packages(img_dir_list):
    """Map APK path -> package name for every APK in an extracted tree."""
    res = {}
    for root in img_dir_list:
        for dp, dn, fn in os.walk(root):
            for n in fn:
                if n.endswith(".apk"):
                    p = os.path.join(dp, n)
                    m = re.search(r"package: name='([^']+)'", sh("aapt", "dump", "badging", p))
                    res[os.path.relpath(p, root)] = m.group(1) if m else "?"
    return res


def build(variant):
    out = f"{OUT}/{variant}"
    shutil.rmtree(out, ignore_errors=True)
    os.makedirs(f"{out}", exist_ok=True)
    os.makedirs(f"{W}/out/tmp", exist_ok=True)
    for p, want in PINS.items():
        got = sha256(p)
        assert got == want, f"pin mismatch {p}: {got}"
    for part, want in PROFILE["stock_sha256"].items():
        got = sha256(f"{W}/stock/slot_{S}/{part}_{S}.img")
        assert got == want, f"stock {part} is not the dump this profile was written for: {got}"

    imgs = {}
    for part in ("system", "vendor", "product"):
        dst = f"{out}/{part}_{S}.img"
        shutil.copyfile(f"{W}/stock/slot_{S}/{part}_{S}.img", dst)
        imgs[part] = Img(dst)

    removed = []
    if PROFILE["strict_remove"]:
        # Check every path before changing anything. A path that is missing or
        # has another name on this unit must be looked at, never skipped.
        found = {(i, p): imgs[i].exists(p) for i, p, _ in REMOVE}
        bad = [f"{i}:{p}" for (i, p), here in found.items() if here == ((i, p) in EXPECTED_ABSENT)]
        bad += [f"{i}:{p} (not on the list)" for i, p in EXPECTED_ABSENT if (i, p) not in found]
        if bad:
            sys.exit("removal list does not match this unit:\n  " + "\n  ".join(bad))
    for part, path, why in REMOVE:
        im = imgs[part]
        if not im.exists(path):
            removed.append({"image": part, "path": path, "why": why, "status": "absent"})
            continue
        im.rm_tree(path)
        removed.append({"image": part, "path": path, "why": why, "status": "removed"})
    for im in imgs.values():
        im.flush()

    # WebView: pinned Chromium build replaces the stock Chromium 83 provider in place.
    pr = imgs["product"]
    wv_old = "/app/webview/webview.apk"
    like = PROFILE["label_like_apk"]
    wv_new = f"{W}/webview/1776907/chrome-android/apks/SystemWebView.apk"
    if not PROFILE["webview_at"]:
        if pr.exists("/app/webview/oat"):
            pr.rm_tree("/app/webview/oat")
        pr.put(wv_new, wv_old, like)
    else:
        assert pr.exists(wv_old), "stock WebView not where expected"
        pr.rm_tree("/app/webview")
        removed.append({"image": "product", "path": "/app/webview", "status": "removed",
                        "why": f"stock WebView 83; the new one goes to system {PROFILE['webview_at']}"})
        wsy = imgs["system"]
        wsy.mkdir(PROFILE["webview_at"], "/system/app/Bluetooth")
        wsy.put(wv_new, f"{PROFILE['webview_at']}/webview.apk", "/system/app/Bluetooth/Bluetooth.apk")
        wsy.flush()
    if PROFILE["default_permissions"]:
        # Android reads this folder when the build ID is new (DefaultPermissionGrantPolicy).
        df = f"{W}/out/tmp/home-permissions.xml"
        with open(df, "w") as f:
            f.write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<exceptions>\n")
            for pkg, names in PROFILE["default_permissions"].items():
                f.write(f'  <exception package="{pkg}">\n')
                for n in names:
                    f.write(f'    <permission name="{n}" fixed="false" whitelisted="true"/>\n')
                f.write("  </exception>\n")
            f.write("</exceptions>\n")
        pr.put(df, "/etc/default-permissions/grandroid-home.xml", "/etc/default-permissions/default-permissions.xml")
    pr.flush()

    sy = imgs["system"]
    like_apk = "/system/app/Bluetooth/Bluetooth.apk"
    like_dir = "/system/app/Bluetooth"
    for name, src in (("Hy300Home", HOME_APK),
                      *[(n, f"{W}/inputs/{f}") for n, f in PROFILE["extra_apps"]]):
        sy.mkdir(f"/system/app/{name}", like_dir)
        sy.put(src, f"/system/app/{name}/{name}.apk", like_apk)
    # hosts
    hosts = f"{W}/out/tmp/hosts"
    with open(hosts, "w") as f:
        f.write("127.0.0.1       localhost\n::1             ip6-localhost\n")
        f.write("# HY300 clean image: OEM analytics, store and updater endpoints\n")
        for h in BLOCK_HOSTS:
            f.write(f"0.0.0.0 {h}\n")
    sy.put(hosts, "/system/etc/hosts", "/system/etc/hosts")
    # Keep adb reachable over Wi-Fi after reboot (stock: only until reboot).
    # adb stays key-authenticated (ro.adb.secure=1 on this user build).
    rc = f"{W}/out/tmp/hy300-adb-wifi.rc"
    with open(rc, "w") as f:
        f.write("# HY300 clean image: adb over Wi-Fi on port 5555, key auth only\n"
                "on early-boot\n    setprop service.adb.tcp.port 5555\n")
    sy.put(rc, "/system/etc/init/hy300-adb-wifi.rc", "/system/etc/init/wifi.rc")
    if PROFILE["hidden_api_apps"]:
        hf = f"{W}/out/tmp/hy300-hidden-api.xml"
        with open(hf, "w") as f:
            f.write('<?xml version="1.0" encoding="utf-8"?>\n<config>\n')
            for pkg in PROFILE["hidden_api_apps"]:
                f.write(f'  <hidden-api-whitelisted-app package="{pkg}" />\n')
            f.write("</config>\n")
        sy.put(hf, "/system/etc/sysconfig/hy300-hidden-api.xml", "/system/etc/sysconfig/hiddenapi-package-whitelist.xml")
    if PROFILE["clock_floor"]:
        # After the maker's own post-fs-data steps, so /data is ready, and before
        # Android (zygote-start). exec waits for it, so it must stay short.
        floor = PROFILE["clock_floor"]
        assert 1797465600 <= floor < 2000000000, floor
        sy.put(f"{os.path.dirname(os.path.abspath(__file__))}/hy300-clock.sh",
               "/system/bin/hy300-clock.sh", "/system/bin/sh", mode="0100755")
        cf = f"{W}/out/tmp/hy300-clock.rc"
        with open(cf, "w") as f:
            f.write("# HY300 clean image: a sensible date before there is internet, see hy300-clock.sh\n"
                    "on post-fs-data\n"
                    "    mkdir /data/misc/hy300-clock 0700 root root\n"
                    f"    exec u:r:shell:s0 root root -- /system/bin/hy300-clock.sh set {floor}\n\n"
                    "on property:sys.boot_completed=1\n"
                    "    start hy300_clock\n\n"
                    f"service hy300_clock /system/bin/hy300-clock.sh keep {floor}\n"
                    "    disabled\n    user root\n    group root\n    seclabel u:r:shell:s0\n")
        sy.put(cf, "/system/etc/init/hy300-clock.rc", "/system/etc/init/wifi.rc")
    # New build ID. Android derives ro.build.fingerprint from the incremental,
    # and a changed fingerprint makes PackageManager rescan every system app.
    # Without it the unit kept its cached parse of the replaced WebView
    # (still reported 83), because the reproducible mtime is older than the
    # cache (found on the unit, 17 Dec).
    bp = f"{W}/out/tmp/build.prop"
    txt = sy.q("cat /system/build.prop")
    n = txt.count(STOCK_INCREMENTAL)
    assert n == PROFILE["incremental_refs"], f"expected {PROFILE['incremental_refs']} incremental refs in build.prop, got {n}"
    txt = txt.replace(STOCK_INCREMENTAL, BUILD_INCREMENTAL)
    for k, v in PROFILE["build_prop_set"].items():
        n = len(re.findall(rf"^{re.escape(k)}=.*$", txt, flags=re.M))
        assert n <= 1, f"{k} is set {n} times in build.prop"
        if n:
            txt = re.sub(rf"^{re.escape(k)}=.*$", f"{k}={v}", txt, flags=re.M)
        else:
            txt = txt.rstrip("\n") + f"\n# HY300 clean image\n{k}={v}\n"
    fp = PROFILE["build_prop_set"].get("ro.build.fingerprint")
    if fp is not None:
        assert BUILD_INCREMENTAL in fp and STOCK_INCREMENTAL not in fp, \
            "ro.build.fingerprint in build_prop_set must name the new build id"
    oem = oem_check(sy.q("cat /system/build.prop"), txt)
    open(bp, "w").write(txt)
    sy.put(bp, "/system/build.prop", "/system/build.prop")
    sy.flush()

    if variant == "enforcing":
        manifest_sepolicy = sepolicy_enforcing(imgs)
    # ueventd
    ve = imgs["vendor"]
    src = ve.q("cat /ueventd.rc")
    lines, changed = [], []
    for line in src.splitlines():
        parts = line.split()
        if parts and parts[0] in UEVENTD_FIX and len(parts) == 4:
            m, u, g = UEVENTD_FIX[parts[0]]
            new = f"{parts[0]:<27} {m}    {u}      {g}"
            changed.append({"node": parts[0], "stock": " ".join(parts[1:]), "clean": f"{m} {u} {g}"})
            line = new
        lines.append(line)
    uf = f"{W}/out/tmp/ueventd.rc"
    open(uf, "w").write("\n".join(lines) + "\n")
    ve.put(uf, "/ueventd.rc", "/ueventd.rc")
    if PROFILE["extra_ueventd"]:
        gone = set(UEVENTD_FIX) - {c["node"] for c in changed}
        assert gone == set(PROFILE["ueventd_absent"]), \
            f"ueventd rules not found on this unit: {sorted(gone)}, profile says {sorted(PROFILE['ueventd_absent'])}"
    if PROFILE["sysfs_system_only"]:
        # init reads /vendor/etc/init last and in name order, so this runs after
        # the maker's own boot_completed block (init.input.rc), which loads the
        # focus motor module and opens its control to every app.
        pf = f"{W}/out/tmp/zz-grandroid-perms.rc"
        with open(pf, "w") as f:
            f.write("# HY300 clean image: only the system may move the focus motor, switch the\n"
                    "# lamp, fan or lights, or change the tilt sensor. Stock lets any app do it.\n"
                    "on property:sys.boot_completed=1\n")
            for n in PROFILE["sysfs_system_only"]:
                f.write(f"    chown system system {n}\n    chmod 0664 {n}\n")
        ve.put(pf, "/etc/init/zz-grandroid-perms.rc", "/etc/init/init.input.rc")
    ve.flush()
    text_removed = remove_text(imgs)
    keylayouts = edit_keylayouts(imgs)

    # fsck: every image must be clean and keep its exact size
    fsck = {}
    for part, im in imgs.items():
        r = subprocess.run(["/sbin/e2fsck", "-fn", im.path], capture_output=True, text=True)
        fsck[part] = r.stdout.strip().splitlines()[-1]
        if r.returncode != 0:
            sys.exit(f"e2fsck failed on {part}:\n{r.stdout}\n{r.stderr}")
        assert os.path.getsize(im.path) == os.path.getsize(f"{W}/stock/slot_{S}/{part}_{S}.img")

    manifest = {"variant": variant, "profile": PROFILE, "removed": removed, "ueventd": changed,
                "kept": PROFILE["keep"], "keylayouts": keylayouts,
                "text_removed": text_removed, "oem_props": oem,
                "hosts_blocked": BLOCK_HOSTS, "fsck": fsck,
                "inputs": {os.path.basename(p): sha256(p) for p in
                           [*PINS, HOME_APK,
                            *[f"{W}/inputs/{f}" for _, f in PROFILE["extra_apps"]]]}}

    if variant == "enforcing":
        manifest["vendor_boot"] = enforcing_vendor_boot(out)
        manifest["sepolicy"] = manifest_sepolicy

    manifest["super"] = build_super(out, imgs)
    manifest["outputs"] = {n: sha256(f"{out}/{n}") for n in sorted(os.listdir(out))
                           if n.endswith(".img")}
    json.dump(manifest, open(f"{out}/manifest.json", "w"), indent=1)
    print(json.dumps({k: manifest[k] for k in ("variant", "fsck", "outputs")}, indent=1))


def props(txt):
    d = {}
    for line in txt.splitlines():
        line = line.strip()
        if line and not line.startswith("#") and "=" in line:
            k, v = line.split("=", 1)
            d[k.strip()] = v.strip()
    return d


def oem_check(stock_txt, new_txt):
    """Some units' init loads /oem/*.prop (the media_data partition, never written)
    after /system/build.prop into the same table, so the last value wins
    (AOSP 11 init/property_service.cpp, load_properties_from_file). On B it set
    ro.build.version.incremental back to stock, so the derived fingerprint stayed
    stock and PackageManager kept its old parse of the moved WebView (27 Dec).
    Stop if /oem sets back anything this build changes, unless the profile says
    why that is fine. Which files init loads is read from the stock init itself."""
    t = tempfile.mkdtemp(dir=f"{W}/out/tmp")
    subprocess.run([DEBUGFS, "-R", f"dump /system/bin/init {t}/init",
                    f"{W}/stock/slot_{S}/system_{S}.img"], capture_output=True, check=True)
    loaded = sorted({m.decode() for m in
                     re.findall(rb"/oem/[A-Za-z0-9_.-]+\.prop(?=\x00)", open(f"{t}/init", "rb").read())})
    shutil.rmtree(t)
    res = {"init_loads": loaded, "files": {}, "overrides_ours": {}, "overrides_stock": {}}
    if not loaded:
        return res
    d = PROFILE["oem_dir"] or f"{W}/stock/oem"
    assert os.path.isfile(f"{d}/SOURCE"), \
        f"init loads {loaded}: copy the unit's /oem files from its dump into {d} (with a SOURCE note)"
    stock, new = props(stock_txt), props(new_txt)
    ours = {k for k in new if stock.get(k) != new[k]}
    for f in loaded:
        p = f"{d}/{os.path.basename(f)}"
        if not os.path.exists(p):
            res["files"][f] = "absent"
            continue
        res["files"][f] = sha256(p)
        for k, v in props(open(p, errors="replace").read()).items():
            if k in ours and v != new[k]:
                res["overrides_ours"][k] = {"ours": new[k], "oem": v}
            elif k in stock and v != stock[k]:
                res["overrides_stock"][k] = {"stock": stock[k], "oem": v}
    bad = sorted(set(res["overrides_ours"]) - set(PROFILE["oem_accepted"]))
    assert not bad, f"/oem sets back what this build changes: {bad}"
    return res


def remove_text(imgs):
    """Cut one block out of a text file (for example a service from the vendor manifest)."""
    log = []
    for k, e in enumerate(PROFILE["text_remove"]):
        im = imgs[e["image"]]
        new, n = re.subn(e["pattern"], "", im.q(f"cat {e['path']}"), flags=re.S)
        assert n == 1, f"{e['path']}: pattern matched {n} times, expected 1"
        if e["path"].endswith(".xml"):
            xml.dom.minidom.parseString(new)  # must still be well formed
        f = f"{W}/out/tmp/text-{k}"
        open(f, "w").write(new)
        im.put(f, e["path"], e["path"])
        im.flush()
        log.append({"image": e["image"], "path": e["path"], "why": e["why"]})
    return log


def edit_keylayouts(imgs):
    """Comment out or rename key names in remote-control key maps."""
    log = []
    for k, e in enumerate(PROFILE["keylayout_edits"]):
        im = imgs[e["image"]]
        for j, path in enumerate(e["paths"]):
            assert im.exists(path), path
            out, hits = [], []
            for line in im.q(f"cat {path}").split("\n"):
                w = line.split()
                if len(w) >= 3 and w[0] == "key" and w[2] in e.get("comment_out", []):
                    hits.append(line.strip()); line = "#" + line
                elif len(w) >= 3 and w[0] == "key" and w[2] in e.get("rename", {}):
                    hits.append(line.strip())
                    line = line.replace(w[2], e["rename"][w[2]])
                out.append(line)
            assert hits, f"nothing to edit in {path}"
            f = f"{W}/out/tmp/keylayout-{k}-{j}.kl"
            open(f, "w").write("\n".join(out))
            im.put(f, path, path)
            log.append({"image": e["image"], "path": path, "stock_lines": hits, "why": e["why"]})
        im.flush()
    return log


def sepolicy_enforcing(imgs):
    """Append ENFORCING_ALLOW to plat_sepolicy.cil and prove the whole policy
    compiles the way init compiles it at boot (the precompiled policy no longer
    matches, so init falls back to secilc on the device)."""
    t = tempfile.mkdtemp(dir=f"{W}/out/tmp")
    files = {"plat": ("system", "/system/etc/selinux/plat_sepolicy.cil"),
             "map": ("system", "/system/etc/selinux/mapping/30.0.cil"),
             "prod": ("product", "/etc/selinux/product_sepolicy.cil"),
             "prodmap": ("product", "/etc/selinux/mapping/30.0.cil"),
             "pub": ("vendor", "/etc/selinux/plat_pub_versioned.cil"),
             "vendor": ("vendor", "/etc/selinux/vendor_sepolicy.cil")}
    for k, (part, p) in files.items():
        subprocess.run([DEBUGFS, "-R", f"dump {p} {t}/{k}.cil", imgs[part].path], capture_output=True)
        assert os.path.getsize(f"{t}/{k}.cil") > 0, p
    order = ["plat", "map", "prod", "prodmap", "pub", "vendor"]

    def compile_(tag):
        args = ["secilc", f"{t}/plat.cil", "-m", "-M", "true", "-G", "-N", "-c", "30",
                *[f"{t}/{k}.cil" for k in order[1:]], "-o", f"{t}/{tag}.bin", "-f", "/dev/null"]
        r = subprocess.run(args, capture_output=True, text=True)
        if r.returncode:
            sys.exit(f"secilc failed ({tag}):\n{r.stderr[-2000:]}")
        return sha256(f"{t}/{tag}.bin")

    stock_sha = compile_("stock")
    with open(f"{t}/plat.cil", "a") as f:
        f.write("\n; HY300 clean image (enforcing trial): accesses seen on the live unit\n")
        for src, tgt, cls, perms in ENFORCING_ALLOW:
            f.write(f"(allow {src} {tgt} ({cls} ({perms})))\n")
    clean_sha = compile_("clean")
    imgs["system"].put(f"{t}/plat.cil", "/system/etc/selinux/plat_sepolicy.cil",
                       "/system/etc/selinux/plat_sepolicy.cil")
    imgs["system"].flush()
    return {"rules_added": len(ENFORCING_ALLOW), "stock_policy_compiles": stock_sha,
            "clean_policy_compiles": clean_sha,
            "note": "plat_sepolicy.cil changed, so init compiles policy from CIL at boot "
                    "instead of using vendor precompiled_sepolicy"}


def enforcing_vendor_boot(out):
    b = bytearray(open(f"{W}/stock/boot/vendor_boot_{S}.img", "rb").read())
    assert b[:8] == b"VNDRBOOT"
    cmd = bytes(b[28:28 + 2048]).split(b"\0")[0]
    new = cmd.replace(b"androidboot.selinux=permissive", b"androidboot.selinux=enforcing")
    assert new != cmd
    b[28:28 + 2048] = new.ljust(2048, b"\0")
    open(f"{out}/vendor_boot_{S}.img", "wb").write(b)
    # Fallback only: vbmeta with verification disabled (flags=2), same
    # descriptors, signed with the public AOSP test key. Written only if the
    # stock vbmeta refuses the edited vendor_boot.
    avb = f"{W}/tools/aosp-avb"
    vb = f"{out}/vbmeta_{S}-verification-off.img"
    sh("python3", f"{avb}/avbtool.py", "make_vbmeta_image", "--flags", "2",
       "--algorithm", "SHA256_RSA2048", "--key", f"{avb}/testkey_rsa2048.pem",
       "--include_descriptors_from_image", f"{W}/stock/boot/vbmeta_{S}.img", "--output", vb)
    size = 256 * 512
    assert os.path.getsize(vb) <= size
    with open(vb, "r+b") as f:
        f.truncate(size)
    return {"stock_cmdline": cmd.decode(), "clean_cmdline": new.decode(),
            "note": "vendor_boot hash in stock vbmeta no longer matches. Try stock vbmeta "
                    "first; vbmeta_b-verification-off.img is the fallback."}


def build_super(out, imgs):
    """Copy the stock super and overwrite slot-b extents with the edited images.

    LP metadata is untouched, so partition layout, sizes and slot state stay
    exactly as on the unit. Extents come from the stock metadata (lp-dump.py).
    """
    extents = json.load(open(f"{W}/stock/{PROFILE['lp_json']}"))
    sup = f"{out}/super.img"
    shutil.copyfile(f"{W}/stock/super_stock.img", sup)
    plan = {}
    with open(sup, "r+b") as s:
        for part, im in imgs.items():
            name = f"{part}_{S}"
            data = open(im.path, "rb")
            off = 0
            for start, count in extents[name]:
                s.seek(start * 512)
                s.write(data.read(count * 512))
                off += count * 512
            assert off == os.path.getsize(im.path), (name, off)
            plan[name] = extents[name]
    return {"extents_512B": plan, "sha256": sha256(sup)}


if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else "permissive")
