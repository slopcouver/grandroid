# Security

## The short version

These projectors run Android 11 with fixes from February 2022, on a Linux kernel from early 2021. The maker sends no more. We can take out the junk and close the open doors, but the old core stays.

So two things help, and **we'd love a hand with both**:

1. **Watch** for new holes and fixes in the parts below.
2. **Bring fixes over** to these projectors, or show that one can't be.

Seen something? [Open an issue](https://github.com/slopcouver/grandroid/issues/new/choose) and pick "Security fix or warning". A link and one sentence is plenty.

## Found a hole in our own code?

Please [report it privately](https://github.com/slopcouver/grandroid/security/advisories/new) first, so there's time to fix it.

## What to watch

| Part | What the projectors have | Where to look |
|---|---|---|
| **Android 11** | Fixes up to February 2022. Google's bulletins went on listing Android 11 until February 2024 | [Android Security Bulletins](https://source.android.com/docs/security/bulletin), monthly |
| **Linux kernel** | 5.4.99. The 5.4 series has ended | [kernel.org](https://www.kernel.org), and [CISA's list of holes in active use](https://www.cisa.gov/known-exploited-vulnerabilities-catalog) |
| **Graphics driver** | Arm Mali-G31, driver r20p0 | [NVD search for "Mali Bifrost"](https://nvd.nist.gov/vuln/search) |
| **Bluetooth** | Android 11's own. Needed for the Wii controllers | Android bulletins |
| **Wi-Fi** | The maker's driver, built into the system | Android bulletins, kernel news |
| **Web engine** (WebView) | The maker's is Chromium 83, from 2020. Our clean version puts in a newer one | [Chrome releases](https://chromereleases.googleblog.com) |
| **AirPlay receiver** | [android-airplay-server](https://github.com/jqssun/android-airplay-server) 0.0.36, with OpenSSL, FFmpeg, UxPlay and libplist inside | Each project's releases. It listens on the Wi-Fi, so this one matters |
| **Tailscale** | The Android app | [Tailscale security bulletins](https://tailscale.com/security-bulletins) |
| **SmartTube** | The F-Droid app | [SmartTube releases](https://github.com/yuliskov/SmartTube/releases) |

## Known holes to start with

We matched these by version number, against the US [National Vulnerability Database](https://nvd.nist.gov). Nobody has tested them on a projector. "In use" means they're on CISA's list of holes that attackers have really used.

| Hole | Where | In use | A fix would need |
|---|---|---|---|
| [CVE-2022-38181](https://nvd.nist.gov/vuln/detail/CVE-2022-38181) | Graphics driver | Yes | A newer Mali driver in the kernel |
| [CVE-2023-4211](https://nvd.nist.gov/vuln/detail/CVE-2023-4211) | Graphics driver | Yes | The same |
| [CVE-2022-46395](https://nvd.nist.gov/vuln/detail/CVE-2022-46395) | Graphics driver | | The same |
| [CVE-2021-22555](https://nvd.nist.gov/vuln/detail/CVE-2021-22555) | Kernel networking, fixed in 5.4.113 | Yes | A new kernel |
| [CVE-2023-45866](https://nvd.nist.gov/vuln/detail/CVE-2023-45866) | Bluetooth: a stranger nearby can act as a keyboard | | A patched Bluetooth library |
| [CVE-2023-40088](https://nvd.nist.gov/vuln/detail/CVE-2023-40088) | Bluetooth: memory error | | The same |

The first four need something bad to be running on the projector already. The Bluetooth ones only need someone nearby.

## Jobs we'd love someone to take

- **Go through the Android 11 fixes from March 2022 to February 2024**, and list the ones that matter for a projector with no camera, microphone or web browser. The fixed source code is public.
- **Bluetooth first.** Can Android 11's Bluetooth library be rebuilt with the later fixes and swapped in?
- **A newer kernel.** [shift/sun50iw12p1-research](https://github.com/shift/sun50iw12p1-research) is getting ordinary Linux running on this chip.
- **SELinux**, Android's inner fence. The maker left it in "report only" mode. [`build-clean.py`](cleaning/scripts/build-clean.py) has an untested version that switches it on.

## What our clean version closes

- The factory service that gave anyone on the Wi-Fi full control.
- Two leftover tools that hand out full control from inside the projector (`qw` and `wifi`, where the maker left them).
- Files that let any app read the whole disk or every key press.
- The tracking, the maker's store and updater, and the ad program.

## What it doesn't

- Everything in "Known holes" above.
- **adb stays on over the network** (port 5555), because that's how the projector is looked after from afar. It asks before it trusts a new computer. Check that your router doesn't let that port in from outside, over IPv6 too.
- The system is signed with Android's public test keys, as it was by the maker. **Anyone can sign an app that these projectors trust as part of the system.** So install only apps you know.

## How to live with one

- Put it on a guest network, away from computers and phones.
- No banking, no email, no passwords on it.
- Unplug it when nobody uses it.
- Never open it to the internet. Tailscale reaches it without that.
