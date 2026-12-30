# Cleaning one up

There are two levels. The first is easy to undo. The second can break the projector.

## Level 1: switch the worst apps off

You need a computer with [adb](https://developer.android.com/tools/adb) and the projector on the same network. The projector asks you to allow the computer the first time.

See which of them you have:

```
adb shell pm list packages | grep -E "expandsdk|eventupload|storeos|htcotaupdate|silentsdk"
```

Switch one off:

```
adb shell pm disable-user --user 0 com.htc.expandsdk
```

Switch it back on:

```
adb shell pm enable com.htc.expandsdk
```

We did this for `com.htc.expandsdk`, `com.htc.eventuploadservice`, `com.htc.storeos` and `com.htc.htcotaupdate`, on two projectors, and they kept working.

**Take care:**

- Don't switch off the home screen unless another one is installed and working. You could be left with a blank wall.
- A factory reset switches everything back on. The apps are part of the system.
- This doesn't close the open door on the Wi-Fi. Only level 2 did that for us. Until then, use a guest network, and unplug the projector when you're not using it.

[CleanYourTV](https://cleanyourtv.com) is a free tool that does a similar job and lists HY300 models. We haven't used it.

## Level 2: a clean system

For each projector, we took a full copy of its own software, removed what we didn't want, and put it back as an update. In outline:

1. **Copy everything first**, and check that the copy is complete. It's the only way back.
2. **Use the projector's own copy.** The four look alike, but they have different chips for memory, different builds and different settings. We never put one projector's system on another.
3. **Take out** the tracking, the store, the updater, the ad program, the spare screen-sharing servers and the open door.
4. **Leave the start-up code (the bootloader) alone.** Damage there is much harder to undo.
5. **Try it on one you can afford to lose.**

**[The scripts and every step are in `cleaning/`](../cleaning).** We aren't sharing finished images. They contain the maker's software, and the wrong one could ruin your projector.

## What we can't fix

- The core of the system dates from 2021 and has known holes. We can't bring it fully up to date.
- Android 11's Bluetooth is missing later fixes too, and the Wii controllers need Bluetooth.

**[You can help with this](../SECURITY.md).** Until then, we plan as if it could be broken into one day. It has no banking, no passwords and no email on it.

## Other projects

- [shift/sun50iw12p1-research](https://github.com/shift/sun50iw12p1-research): getting ordinary Linux running on the H713 chip.
- [hoangphi01/hy300ultra-h726-allinone](https://github.com/hoangphi01/hy300ultra-h726-allinone): cleaning the HY300 Ultra, which has a different chip.

We've read these pages. We haven't used their files.
