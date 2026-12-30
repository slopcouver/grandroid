# GranDroid

![GranDroid OS: a robot in an armchair with a projected home screen on the wall](pictures/cover.jpg)

Cheap HY300-style projectors, cleaned up and turned into a simple screen for older relatives, with homemade games you play by moving.

This repo holds what we learned, so that other people can use it or carry it on. The project's website is **[grandroid.ca](https://grandroid.ca)**, where you can [try the screen](https://grandroid.ca/try) in a browser.

## What's here

| Page | In short |
|---|---|
| [What's inside these projectors](findings/whats-inside.md) | Tracking, a powerful app store, an ad program and an open door on the Wi-Fi |
| [Cleaning one up](findings/cleaning.md) | What you can switch off yourself, and what needs a rebuilt system |
| [Wii controllers on Android](findings/wii-controllers.md) | They work over Bluetooth, with no Wii and no sensor bar. The pairing has a catch |
| [AirPlay, Tailscale and the picture](findings/airplay-tailscale-picture.md) | One-way remote access, and why the colours look washed out |

![The equipment: projector, small remote, Balance Board, Wii Remote, Nunchuk, phone and tablet](pictures/equipment.jpg)

*The equipment, as 3D models.*

## How sure are we?

Not very, yet. We looked at four projectors with the same family of chip (Allwinner H713) between 17 and 29 December 2026. A fifth, with a newer chip, is still untouched. AI tools did much of the reading and testing, and a person tried the results on a wall. Where we only saw something once, the pages say so.

Your projector may look the same from outside and be different inside.

## What isn't here

- **Our code.** Only the findings are public for now.
- **System images.** They contain the maker's software, which isn't ours to share. An image from one projector can also break another.
- **Ways in.** We describe the security problems but leave out the details someone would need to use them.

## Things we'd love help with

- Does an iPhone or iPad stay connected over AirPlay for a whole film?
- How long is the delay between moving your arm and seeing it on the wall?
- Do newer Wii Remotes (marked RVL-CNT-01-TR) work?
- Does a USB sensor bar add pointing?
- Can a projector like this be kept safe on a home network for years?

If you know, please open an issue.

## Notes

This is a small research project, not a product, and it makes no health claims. Changing the software on a projector can break it for good, and you do it at your own risk.

## Reusing this

The text and our pictures are under [Creative Commons Attribution 4.0](LICENSE) (CC BY 4.0). You can copy, change and share them, even commercially, as long as you credit **GranDroid**, link to [grandroid.ca](https://grandroid.ca) and say if you changed anything. The licence doesn't cover other companies' names and logos, such as the YouTube logo in the picture at the top.

## Trademarks

Android and YouTube are trademarks of Google LLC. Wii, Nunchuk, AirPlay, iPhone, iPad, Tailscale and Baidu are trademarks of their owners. None of them is connected to this project.
