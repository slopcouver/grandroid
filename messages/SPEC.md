# Messages (`ca.grandroid.sharing`), version 1

The owner's phone sends a message straight to a projector over Tailscale; the viewer sees it large and answers with one press.

**A message:** who from, when, a note (up to 200 letters), and up to 10 photos plus at most one song or YouTube link; or one video. Never empty. **Each projector is on its own:** own page, Home Screen icon, messages and pairing. For both, send twice.

## Projector (1280x720)
- **Opens on** the numbers if no phone is connected (Back then shows the list, if there are messages), else the newest new message, else the list.
- **Message:** photo left, whole; right "From Sam", "Today, 10:41 PM", the note (72 px, 104 without a picture, never under 36). Photos change every 7 s. One row, fixed places: **Thumbs up**, **Play** (only if there is something), **Next** ("1 new"). **Chosen first:** Play, while its song, video or YouTube link was never played; else Thumbs up (always for photos and notes, and as soon as one comes back from Play); once that is sent, "Thumbs up sent" takes its place and Play, else Next, is chosen first.
- **Thumbs up:** "Thumbs up sent / Sam will see it." for 2.6 s, then as Next. During a song: no such screen, the song goes on.
- **Next:** the next new one, newest first, then the list with "No more new messages". Opened from the list: the next older one.
- **Play:** a song plays here and Play becomes Stop. A video fills the screen and shows no button, so a second, slow press on Play does no harm; the first OK shows Stop, OK again or Back returns. YouTube: `ACTION_VIEW https://www.youtube.com/watch?v=ID` for `app.smarttube.fdroid`, or "YouTube did not open". Leaving stops the sound.
- **List:** four rows, newest first, "New" or a thumb. Empty: "No messages yet / New ones will show here."
- **Keys:** Back goes message, list, home. A held key counts once. The same OK or Back within 0.5 s, the same arrow within 0.22 s, and OK within 0.7 s of a new screen are ignored. OK also rests for 3 s after Play and for 1.5 s after a song or video ends or is stopped, so that a slow second press does no harm. Ignored too is everything during "Thumbs up sent".
- **Seen:** 3 s on screen, played, or answered. An arriving message changes only counts and the list. No sound.

## Phone page
Home Screen steps (skipped when opened from there), numbers and name, then three tabs: **New**, **Sent** (Not seen yet / Seen today, 7:42 PM / the same with a thumb; Remove), **Phones** (name, phones, Add another phone, room). Photos are redrawn at no more than 1920 px, JPEG: upright, no location. The phone also makes a video's still (this chip gives wrong colours); if it cannot, a plain Play picture. A YouTube link pasted in the note becomes the video. While sending, the page must stay open and tries again every 5 s: "Maple does not answer. It may be switched off or have no Wi-Fi, or Tailscale is off on this iPhone. What arrived is kept. Keep this page open: it goes on by itself." If the page was closed on the way: what had all arrived goes out when it is opened again; else "Your last message was not sent", with the words back in the note. Sent is refreshed every 10 s.

## Web addresses
`http://<sharing_host>:8020` (apps cannot use port 80; 5555, 7000, 8090 for YouTube casting, 8873, 47160 and UDP 1900 are taken on the projectors). JSON; errors are `{"error":"word",...}`. `/api`, except hello and pair, needs the header `X-Sharing-Key`, else 401 `key` (the page then shows pairing again). Times in ms, sizes in bytes.

| Address | In | Out |
|---|---|---|
| GET `/` `/page.js` `/page.css` `/icon.png` | | the page |
| GET `/api/hello` | | `{name:"Maple", v:1}` |
| POST `/api/pair` | `{code, name, device}` | `{key, id}`; 403 `code` `{left}`; 429 `locked` `{seconds}` |
| GET `/api/state` | | `{name, room, me, phones:[{id,name,device,used}]}` |
| POST `/api/me` | `{name}`, 1 to 20 letters | 204 |
| POST `/api/code` | | `{code, seconds}`, for another phone |
| DELETE `/api/phones/{id}` | | 204; its messages stay |
| GET `/api/messages?before=SEQ` | | `{messages, more}`, newest first, 30 |
| POST `/api/messages` | `{id, sentAt, note, photos:[size], play}`; id: a UUID; play: null, `{kind:"video",size,seconds,still:size}`, `{kind:"song",size,seconds,name}`, `{kind:"youtube",url}` | `{id, parts:[{n,size,have}]}`: photos, still, video or song. Same id: same answer. 507 `room` `{need, room}` |
| PUT `/api/messages/{id}/parts/{n}?at=BYTES` | up to 4 MB, raw | `{have}`; 409 `at` `{have}`: go on from there |
| POST `/api/messages/{id}/done` | | the message, now on show; may be repeated. 409 `parts`, 415 `kind` |
| DELETE `/api/messages/{id}` | | 204; the message and its files, or a half-sent one |
| GET `/api/messages/{id}/pictures/{n}` | `?small=1`: 360 px | JPEG |

Message: `{id, seq, from, sentAt, note, photos:count, play:{kind,name,seconds,still}|null, seen, seenAt, thumb, thumbAt}`. Order is by `seq`, a counter. If the projector's clock is behind `sentAt`, it shows no day and gives no times back.

## Access
- Listen only on 127.0.0.1 and on the `tun` interface's 100.64.0.0/10 address (look every 15 s), and check both ends of each connection. Never open on Wi-Fi.
- If the port cannot be opened: everything can still be read, the numbers screen says "No phone can connect just now. It tries again by itself.", and it is tried again every 15 s. The log (tag `messages`) says it once, and `adb shell dumpsys activity service ca.grandroid.sharing/.ShareService` says how it is now.
- `Host`: `sharing_host`, its first part, or those two addresses; else 421. `Origin`: `http://` + Host, required except on GET; else 403. No CORS. CSP `'self'` plus `blob:` pictures, no framing.
- Code: 6 digits, one at a time, 5 minutes, one use. 5 wrong: code gone, locked 15 minutes ("Too many tries. Wait 15 minutes."). Key: 32 random bytes; only its SHA-256 is kept.
- From afar: `adb shell am start -n ca.grandroid.sharing/.CodeActivity` shows a code and ends a lock. It needs permission `DUMP`: the shell has it, ordinary apps do not.
- Limits: 6 connections, 8 KB headers, 64 KB JSON, 30 s silence, no chunked bodies (411).

## Storage and running
- Photos, videos, songs in `/sdcard/Pictures/Family`, `/sdcard/Movies/Family`, `/sdcard/Music/Family` under our own names; `.part` until whole (home skips those), then fsync and rename. Stills, one JSON file per message and `phones.json` in the app's private folder.
- Room = free space, less 700 MB, less what half-sent messages still need. Half-sent ones go after 24 hours (never while the clock is behind); nothing else goes by itself. JPEG; MP4, MOV, M4V; MP3, M4A, AAC, WAV, told by their first bytes. Files are streamed, never whole in memory. After a power cut the last 4 MB of a half-sent file are sent again: they may be zeros. The screen never waits for the disk.
- **USB stick, later:** only `Store.videoFolder()` decides where a video goes; each message keeps the full path.
- `settings put global sharing_host projector-maple.<tailnet>.ts.net` also gives the name "Maple". Foreground service from boot. targetSdk 29, `requestLegacyExternalStorage`, install with `-g`. `build.sh` calls `../tools/build-app.sh`: home's key.

## For the home app
`content://ca.grandroid.sharing/new`: always one row, about the newest new message. `count` int; `sender`, `words` (first 60 letters, or "A photo", "3 photos", "A video", "A song"), `picture` (address for `openInputStream`, JPEG within 360x360): text or null; `at` long. `notifyChange` on every change. No permission needed: the provider compares the caller's certificate with ours (`checkSignatures`), else SecurityException. Home has our key; Games has the Mac's debug key and cannot read it. Ask off the main thread, on coming to the front and on change; missing or failing means 0. Home needs `<package android:name="ca.grandroid.sharing" />` in its `<queries>`, or Android 11 hides us from it.

## Later
One send to both; waiting on the phone while the projector is off; going on after the page was closed; USB stick; one-tap room; copies of notes.

## To check
1. Every address and error; wrong Host or Origin, no key, `..`, too large, chunked.
2. No answer on Wi-Fi; Tailscale off and on.
3. Code expired, used, wrong 5 times, locked, by adb.
4. 1 GB video cut off three times: identical, memory flat, not visible before it is whole.
5. No room; two phones at once.
6. Photo upright, 1920 px, no location.
7. Power cut while saving loses at most that message.
8. All keys and timings; three quick OKs never answer; removing the open message.
9. 200 letters with wide, upright and no photo, in Roboto; emoji; no note.
10. Arrival during a video, game or song: nothing happens.
11. Provider with 0, 1, 120 new; a stranger refused.
12. Screenshots 390x844, 820x1180, 1280x720.
13. Later, real iPhone: icon keeps its key a week; long video, screen locking; does the projector play what Photos sends (HEVC, HDR, 4K)?
14. Later, real projector: SmartTube and Back; starts after a power cut; frame shows the photos.

**Decided by the owner, 28 December:** Play comes first until it was played, then Thumbs up. That it was played is kept on the projector only; phones are told no more than seen and thumbs up.
