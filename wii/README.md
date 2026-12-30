# Wii controllers, and the games

Wii Remotes, Nunchuks and the Balance Board connected straight to an Android 11 projector. No Wii and no sensor bar. [What we learned](../findings/wii-controllers.md) explains how it works.

| Folder in `android/` | |
|---|---|
| `games` | Five games: Long Tails, Woolly Owls, Boots and Feathers, Ducks in a Row, Follow the Goose. All work with the projector's own remote too |
| `wiipair` | A small service with no screen. Pairs controllers, reads tilt, and switches forgotten ones off |
| `wiitest` | Shows what each controller sends. Start here if something doesn't work |
| `wiisound`, `wiilink` | Early tests: sound from the remote's own speaker, and the first connection |
| `common` | Code they share |
| `test` | The checks |

## Build

```
cd wii/android
./build.sh games          # and wiitest
./build.sh wiipair        # needs the key below
```

- Ordinary apps are signed with `~/.android/debug.keystore`, which Android Studio makes.
- `wiipair` and `wiisound` need more rights than an app normally gets, so they're signed with the system's own key. On these projectors that's Android's [public test key](https://android.googlesource.com/platform/build/+/refs/heads/android11-release/target/product/security/). Put `platform.pk8` and `platform.x509.pem` in `~/.config/hy300/aosp-platform`. On a properly signed device this won't work.

## Pair one

```
adb install wiipair/out/wiipair.apk
adb install games/out/games.apk
adb shell pm grant ca.grandroid.lean android.permission.ACCESS_FINE_LOCATION
```

Android wants the location permission before an app may search over Bluetooth. Open Games, choose Wii Remotes, and press the red SYNC button in the battery compartment. After that, pressing A is enough.

`Names.java` gives three of our remotes fixed colours by the end of their address. The addresses there are made up: put in your own, or leave it. New ones get a number.

## Checks

The first line of each file in `android/test` says how to run it. They need only Java, except `FrontTest`, which borrows Android Studio's drawing code. We took out the recordings of real people moving, so a few checks that used them are gone too.

`lean.html`, `lean.mjs` and `board.swift` are the first version: a Balance Board read by a Mac, and a game in a web page.

No Nintendo names, art or characters are used in the games. It isn't connected to Nintendo.
