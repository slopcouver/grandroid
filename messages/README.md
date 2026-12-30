# Messages

Send a note, photos, a song or a video from a phone straight to the projector. The person watching sees it large, and can answer with one press: a thumbs up.

There's no server and no account. The projector has a small web page of its own, and only answers over [Tailscale](https://tailscale.com), a private link between chosen devices. It's never open on the Wi-Fi.

```
messages/build.sh
adb install -g messages/out/Messages.apk
adb shell settings put global sharing_host projector-maple.YOUR-TAILNET.ts.net
```

Open Messages on the projector, and it shows six numbers. On the phone, open that address with `:8020` at the end and type them in. Sign it with the same key as the home screen, or the home screen can't show what's new.

[`SPEC.md`](SPEC.md) has every rule and address. `messages/test/run.sh` runs the real server, the projector's screens and the phone's page, on a Mac with Android Studio, Chrome and Node.
