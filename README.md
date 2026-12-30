# GranDroid

![GranDroid OS: a robot in an armchair with a projected home screen on the wall](pictures/cover.jpg)

Cheap HY300-style projectors, cleaned up and turned into a simple screen for older relatives, with homemade games you play by moving.

This repo has the code and what we learned, so that other people can use it or carry it on. The project's website is **[grandroid.ca](https://grandroid.ca)**, where you can [try the screen](https://grandroid.ca/try) in a browser.

**[Help us watch for security fixes](SECURITY.md).** These projectors stopped getting them in 2022. That's the thing we most need other eyes on.

## The code

| Folder | What it is |
|---|---|
| [`cleaning/`](cleaning) | Copy a projector's software, take out the junk and the open doors, and install the result as an update |
| [`home/`](home) | The home screen: big buttons, clock, weather, photos, fireplaces |
| [`messages/`](messages) | Notes, photos and songs from a phone straight to the projector, over Tailscale |
| [`wii/`](wii) | Wii Remotes and the Balance Board on Android with no Wii, and the games |
| [`airplay/`](airplay) | Our small changes to an open-source AirPlay receiver |
| [`tools/`](tools) | Build an app, set up a projector, adjust the picture |
| [`models/`](models) | 3D models of the equipment, the room and the two robots |
| [`site/`](site), [`demos/`](demos) | The website and the game videos |

## What we learned

| Page | In short |
|---|---|
| [What's inside these projectors](findings/whats-inside.md) | Tracking, a powerful app store, an ad program and an open door on the Wi-Fi |
| [Cleaning one up](findings/cleaning.md) | What you can switch off yourself, and what needs a rebuilt system |
| [Wii controllers on Android](findings/wii-controllers.md) | They work over Bluetooth, with no Wii and no sensor bar. The pairing has a catch |
| [AirPlay, Tailscale and the picture](findings/airplay-tailscale-picture.md) | One-way remote access, and why the colours look washed out |

![The equipment: projector, small remote, Balance Board, Wii Remote, Nunchuk, phone and tablet](pictures/equipment.jpg)

*The equipment, as 3D models.*

## Where to start

- **You have one of these projectors.** Read [what's inside](findings/whats-inside.md), then [switch the worst apps off](findings/cleaning.md). That part is easy to undo.
- **You want to build the apps.** You need a Mac or Linux computer with a JDK (17 or later) and the Android SDK (platform 36, build-tools 36.1.0). There's no Gradle. For example:

  ```
  home/build.sh                            # makes home/out/Hy300Home.apk
  cd wii/android && ./build.sh games       # makes games/out/games.apk
  ```

  The first build makes your own signing key in `~/.config/hy300`. Keep it: updates must be signed with the same one.
- **You want to clean a whole system.** Read [`cleaning/`](cleaning) from top to bottom before you type anything.

We wrote this for four projectors with an Allwinner H713 chip, on a Mac with a Linux computer beside it. Yours may look the same from outside and be different inside. AI tools wrote much of the code, and people tried it on a wall.

## What isn't here

- **System images.** They contain the maker's software, which isn't ours to share. An image from one projector can also break another.
- **Signing keys, backups and anything personal.** Names, places and addresses in the code are made up.
- **Instructions for breaking in.** We say what's open and how to close it.

## Things we'd love help with

- **Security fixes:** see [the watch list](SECURITY.md).
- Cleaning profiles for other models. Copy one from [`cleaning/profiles`](cleaning/profiles).
- Does an iPhone or iPad stay connected over AirPlay for a whole film?
- How long is the delay between moving your arm and seeing it on the wall?
- Do newer Wii Remotes (marked RVL-CNT-01-TR) work?
- Does a USB sensor bar add pointing?

Open an issue or send a pull request.

## Notes

This is a small research project, not a product, and it makes no health claims. Changing the software on a projector can break it for good, and you do it at your own risk.

## Reusing this

- **Code:** [MIT](LICENSE). Use it for anything, and keep the copyright line.
- **Text, pictures, music and 3D models:** [Creative Commons Attribution 4.0](LICENSE-docs.txt). Use them for anything, credit **GranDroid**, link to [grandroid.ca](https://grandroid.ca) and say if you changed anything. One thing isn't ours: the crackling fire is [Campfire 02 by HECKFRICKER](https://freesound.org/s/729396/), CC0.
- **The AirPlay patch** in [`airplay/`](airplay): [GPL-3.0](airplay/COPYING), like the app it changes.

None of these cover other companies' names and logos, such as the YouTube logo on the home screen.

## Trademarks

Android and YouTube are trademarks of Google LLC. Wii, Nunchuk, AirPlay, iPhone, iPad, Tailscale and Baidu are trademarks of their owners. None of them is connected to this project.
