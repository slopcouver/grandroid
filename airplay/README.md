# AirPlay

The projector can show an iPhone or iPad with [android-airplay-server](https://github.com/jqssun/android-airplay-server), an open-source receiver by jqssun. This is a patch for version 0.0.36, so that nobody gets stuck on its page:

- It goes back to the home screen when nobody has been connected for six seconds.
- It comes forward by itself when a phone starts a video, music or mirroring.
- The picture always fills the screen, and there's nothing to press.
- The home screen can start it again if it stopped.

## Build

```
LINUX=your-linux-computer airplay/build.sh
```

It fetches the source, applies the patch, compiles in a container (podman) on the Linux computer and signs on the Mac with the home screen's key. You need the Android SDK on the Mac, with its licence accepted, and about 20 GB free on the Linux computer.

Then, once on each projector:

```
P=ca.grandroid.hy300.airplay
adb install own-airplay.apk
adb shell appops set $P SYSTEM_ALERT_WINDOW allow
adb shell am start -n $P/io.github.jqssun.airplay.MainActivity
```

The second line lets it open by itself when a phone connects. Only one receiver can run at a time.

## Known gaps

- A phone that vanishes, out of Wi-Fi or battery, can stay counted as connected. The Home key works, and the next phone takes over.
- Pressing Home during a session doesn't disconnect the phone, so its sound goes on.
- Anyone on the same Wi-Fi can send a picture to it.

## Licence

The app is GPL-3.0, and so is this patch: see [COPYING](COPYING). Inside it are UxPlay (GPL-3.0), OpenSSL (Apache-2.0), FFmpeg (LGPL-2.1 or later) and libplist (LGPL-2.1 or later).
