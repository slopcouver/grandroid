# The home screen

Big buttons, the time, the weather, a photo frame, fireplaces and calm scenes. It works with the four arrows, OK and Back on any remote. No accounts and no ads.

You can [try it in a browser](https://grandroid.ca/try).

## Build and install

```
home/build.sh
adb install home/out/Hy300Home.apk
```

Then press Home on the remote and choose it. Keep the maker's home screen until you've lived with this one for a while.

## Settings

Set from the computer, so nobody changes them by accident:

| | |
|---|---|
| Its name | `adb shell "settings put global device_name 'Projector Maple'"` |
| Weather, for a town in Canada | `adb shell settings put global home_weather on-118`. `on-118` is Ottawa. Find yours by changing the name in [this address](https://api.weather.gc.ca/collections/citypageweather-realtime/items?f=json&limit=1&name.en=Halifax): the answer has `"id":"ns-19"` |
| No weather | `adb shell settings delete global home_weather` |
| Photos it may show | `adb shell pm grant ca.grandroid.hy300.home android.permission.READ_EXTERNAL_STORAGE` |

Weather is the only thing it asks the internet for, and it's off until you set a town.

## Where files go

| On the projector | Shows as |
|---|---|
| `/sdcard/Pictures/Family`, `/sdcard/Movies/Family` | The photo frame |
| `/sdcard/Movies/Fireplace 1.mp4` and so on | Fireplace |
| `/sdcard/Movies/Scenes/` | Relax |
| A USB stick | My photos and videos |

The videos aren't here. Any will do.

## Checks

`home/test/run.sh` runs about 18,000 checks and draws every screen into `home/screens`, with no projector. It needs a Mac with Android Studio, whose screen-drawing code it borrows.

## Good to know

- YouTube opens [SmartTube](https://github.com/yuliskov/SmartTube), if it's installed (`app.smarttube.fdroid`).
- The Party button opens an app of ours that isn't in this repo. It only says so if you press it.
- It was drawn for 1280×720, the real picture size of these projectors.
