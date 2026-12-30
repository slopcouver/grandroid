# Cleaning a projector's system

These are the scripts we used to take a projector's own software, remove what we didn't want, and put it back as a normal update. We did it on four projectors with the Allwinner H713 chip. All four still run.

**This can break your projector for good.** If you only want the worst apps gone, [switch them off](../findings/cleaning.md) instead. That's easy to undo.

Four rules we kept:

1. **No copy, no changes.** Without a checked copy of the whole disk there's no way back.
2. **Only the projector's own software goes back on it.** Never use another one's, even if they look the same.
3. **Leave the start-up code (the bootloader) alone.** None of these scripts change it.
4. **Test the update path with an update that changes nothing** before you send a real one.

## What you need

- The projector on your network, with [adb](https://developer.android.com/tools/adb) allowed.
- A Linux computer with about 60 GB free. The scripts expect a work folder at `/w`; ours is a Debian 13 container. Another folder: set `HY300_WORK`. The tools folder must be at `/w/tools`.
- These Debian packages:

  ```
  apt-get install aapt android-sdk-libsparse-utils e2fsprogs python3 python3-cryptography python3-protobuf python3-six protobuf-compiler openssl zip unzip xxd file curl mtools lz4 cpio secilc xz-utils bzip2 zstd gnupg
  ```

- From Android's source code (AOSP), in `/w/tools`:
  - `aosp-testkey/`: `testkey.pk8` and `testkey.x509.pem`, plus the same keys as `testkey.pem` and `testkey.pub.pem`. These are [public test keys](https://android.googlesource.com/platform/build/+/refs/heads/android11-release/target/product/security/), and the ones the maker used.
  - `update_engine/`: `update_metadata.proto` from Android 11, with the Python file `protoc` makes from it in `gen/`.
  - `update_engine_android12-release/scripts/`: the checker `paycheck`. Android 12's version runs on Python 3.

## 1. Copy everything

If your projector lets adb read the disk:

```
BR=user@linux-computer OUT=/folder/there scripts/adb-dump.sh PROJECTOR_IP:5555 mine
```

If it says "Permission denied", build and install [`dump-helper`](dump-helper). It's a small app that can only read the disk, and only answers adb. Uninstall it afterwards. It works because the maker signed the system with Android's public test key.

Then check the copy against the projector itself, piece by piece:

```
python3 -I scripts/part-hashes.py mine.img > mine.parts.json
```

Compare those with `sha256sum` run on the projector. The parts Android writes to while running (`UDISK`, `metadata`, `misc`) will differ. Everything else must match.

Last, `scripts/seal-backup.sh` packs and encrypts the copy onto two disks, and opens both again to be sure.

**Keep this file private.** It holds your projector's own keys, addresses and serial number.

## 2. Take it apart

`part-hashes.py` lists where each partition starts. With the start of `super`:

```
python3 -I scripts/lp-dump.py mine.img SUPER_START | python3 -I scripts/lp-slot.py 0 > /w/stock/lp-slot0.json
python3 -I scripts/lp-extract.py mine.img SUPER_START 0 /w/stock/slot_a
```

`0` is slot a and `1` is slot b. Use the one that's running: `adb shell getprop ro.boot.slot_suffix`. Copy the other partitions you need (`boot`, `vendor_boot`, `dtbo`, `vbmeta` and so on) out of the image with `dd`, into `/w/stock/boot`, and the whole of `super` to `/w/stock/super_stock.img`.

## 3. Write a profile

A profile says what's special about your projector: its build number, the SHA-256 of each stock image, and what to remove. Start from the closest one in [`profiles/`](profiles). The build stops if an image doesn't match its SHA-256, or if something on the removal list isn't where it should be. That's on purpose.

Read the reasons next to each entry in [`build-clean.py`](scripts/build-clean.py) before you change the list. **Don't remove:**

- `HotackSettings`. It does focus and keystone. We block its tracking addresses instead.
- The two updater apps. They're how you get back.
- The home screen, unless another one goes in. Ours is [`home/`](../home).

## 4. Build

```
HY300_PROFILE=/w/profile.json python3 -I scripts/build-clean.py clean
```

It takes the apps out, adds the home screen and a newer web engine, blocks the tracking addresses, closes the open device files and checks the result. `pkg-diff.py` then lists every app before and after.

The web engine is a [Chromium](https://www.chromium.org/Home/chromium-security/) build we picked by number, with its SHA-256 at the top of the script. **Use a newer one**, and change both.

## 5. Make three updates, and check them

| Update | Why |
|---|---|
| Stock to stock | Changes nothing. Proves the update path works |
| Stock to clean | The real one |
| Clean to stock | The way back. Make it before you need it |

[`updates/`](updates) has the settings files for ours. Then, for each:

```
python3 scripts/make-ota.py NAME.json NAME.zip
scripts/verify-ota.sh NAME
```

The check uses Android's own tool to install the update onto a copy, and compares every byte. It must end with **VERIFIED**. An update made for one projector refuses to install on another, because it first checks what's there.

## 6. Install

Use mains power, and pick a time when nobody needs it. Copy all three updates onto the projector **first**, and check them there with `sha256sum`.

```
adb shell am start -n com.softwinner.update/.ui.AbUpdate --es update_path /sdcard/hy300/stock-to-stock.zip
adb logcat | grep update_engine
```

- On ours it said "failed" at the very end, at a step called `CustomInstallRunnerAction`, and the update was fine. Everything before that must say success.
- Wait 15 seconds, then `adb shell sync` and `adb reboot`.
- It should come back in about two minutes on the **other** slot. If it doesn't, stop there.
- Leave it on for ten minutes, until the log says `MergeCompleted`.

Then do the same with stock-to-clean. After that merge the old system is gone, and the way back is the third update.

## 7. Check it on the wall

Picture, focus, keystone, every key on the remote, sound, Bluetooth, HDMI, Wi-Fi, the fan, standby, a USB stick. Then unplug it, plug it in, and see that the home screen comes up.

From the computer, only adb should be listening:

```
adb shell netstat -ltn
```

## If it won't start

The H713 chip has a USB recovery mode called FEL, in the chip itself, so a bad update can't remove it. **We haven't had to use it.** What we know:

- You need a USB **A-to-A** data cable and a computer that acts as the USB host. A USB-C to A cable into a Mac didn't work.
- Cover the power pin on one plug, or the computer keeps the projector powered.
- Hold the reset pinhole while plugging in the power, if yours has one. A dark picture is right.
- [shift/sun50iw12p1-research](https://github.com/shift/sun50iw12p1-research) has more about this chip.

## One thing that went wrong

On one projector the build number inside the clean system stayed the same as the maker's. Android trusted its old list of apps, couldn't find the new web engine, and apps that needed it failed. The build now changes that number by itself. [`tools/package-cache`](../tools/package-cache) is the small app that repaired it.

## Also here

`hy300-clock.sh` gives the projector a sensible date before it has internet. These have no clock battery, and with a date in the past every secure website is refused. `test-clock.sh` checks it.
