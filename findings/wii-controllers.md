# Wii controllers on Android

A Wii Remote, a Nunchuk and a Balance Board all work straight from the projector's Bluetooth, on Android 11. You don't need a Wii, a computer or a sensor bar.

The Linux part of Android already knows these controllers (its driver is called `hid-wiimote`). The hard parts are pairing and tilt.

## Pairing

1. Press the red SYNC button in the battery compartment.
2. The controller asks for a PIN. It's the projector's own Bluetooth address **backwards**, as six raw bytes, not as text. Android's normal Bluetooth page can't enter that, so an app has to.
3. **The catch:** the controller hangs up about 0.8 seconds after pairing unless its control link is opened. Android asked for it after 0.6 seconds, which was too late. Asking after 0.2 seconds worked.

After that, pressing A brings the controller back in about a tenth of a second.

Two more things we learned:

- **Pressing red SYNC again makes the controller forget the projector.** You then have to clear the old pairing and start over.
- Pressing 1 and 2 together also pairs, but only for a while.

[WiiBrew](https://wiibrew.org/wiki/Wiimote) explains the PIN and much more.

## What an ordinary app can read

| | Ordinary app? |
|---|---|
| Pairing, with the raw PIN | Yes |
| Buttons on the Remote | Yes. Plus and minus arrive as "unknown", so read the key's own code |
| The four corners of the Balance Board | Yes, in hundredths of a kilogram |
| Tilt and movement | No. Android ignores the sensor because it has no buttons |
| Opening the control link quickly | No |
| The projector's own Bluetooth address | No |

For the last three we wrote a small helper with system permission. It opens only Nintendo controllers, only reads them, and saves nothing.

An app can't talk to the controllers over its own Bluetooth channel on Android 11. The system asks for a newer kind of connection that, as far as we can tell, these controllers don't have.

## The sensor bar

The sensor bar doesn't sense anything. It's two infrared lights, and the camera is inside the Remote. Tilt, swings and buttons all work without it. Only pointing at the screen needs it. A USB one should work, but we haven't tried.

## What helped in games

- **Tilt arrives about 90 times a second,** which is plenty.
- **Every Remote has its own zero.** One of ours read a little low in every direction. We learn it while the Remote is lying still.
- **Let tilt say where, not how fast.** Our kite game was hard to steer until the hand's angle set the kite's place.
- **Let people choose their own level hold.** We take it from a calm moment just before the start.
- **Switch the Remotes off after ten quiet minutes,** to save the batteries. A fresh set reads about 75 out of 100.
- **The projector can draw simple 3D** at about 50 to 60 pictures a second.

## Not tried yet

- Newer Remotes marked RVL-CNT-01-**TR**. WiiBrew says they expect their commands another way.
- More than two Remotes at once on one projector.
