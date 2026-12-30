# What's inside these projectors

We looked through the software on four second-hand HY300-type projectors before changing anything. All four use the Allwinner H713 chip. The builds we dated were made between November 2023 and January 2025.

## Names they're sold under

![The projector: a white tube with a round black grille and a lens set into the front, held by two slim arms on a round foot](../pictures/projector.jpg)

*Our 3D model of one.*

Look for **HY300** or **HY300 Pro** in the listing. The brand in front of it changes from shop to shop:

- **Magcubic** and **Transpeed**, according to [AndroidPCtv](https://androidpctv.com/firmware-hy300-pro-projector), which names the same Allwinner H713 chip.
- **Salange**, **Sumtab**, **Lonaisci** and others, in shop listings for the HY300 Pro. We haven't looked inside those.

**The name doesn't tell you what's inside.** Two with the same name can have different software, and the HY300 Ultra has a different chip. If yours has another name, [tell us](https://github.com/slopcouver/grandroid/issues/new/choose).

## The basics

| | |
|---|---|
| Memory | 1 GB, with about 400 MB free on the one we measured |
| Storage | 8 GB |
| Real picture | 1280×720 |
| System | Android 11 |
| Last security fixes | February 2022, on the two where we wrote it down |
| Calls itself | A Google ADT-3 test device, which it isn't |
| Microphone or camera | None on the one we checked for them |

## The parts we didn't like

| What | How many of the four | App name |
|---|---|---|
| **Tracking.** Starts with the projector. Built to report which apps you use and your last known location, over an unencrypted connection | All | `com.htc.eventuploadservice` |
| **The maker's app store.** Can add and update apps by itself, and reports what is installed | All | `com.htc.storeos` |
| **The maker's updater.** Fetches system updates over an unencrypted connection | All | `com.htc.htcotaupdate` |
| **An open door on the Wi-Fi.** A leftover factory service with full control of the system, reachable from the same network, with no password | At least three | Part of the system, not an app |
| **An ad program.** Can draw over anything, and runs with system powers | Two | `com.htc.expandsdk` |
| **Analytics in the home screen.** Baidu's tracking | At least one | The maker's home screen |
| **Screen-sharing servers.** Up to six at once, open to the whole network | Two | Several |
| **A nosy screen-sharing app.** Tried every address on the home network, looking for shared files | One | AirPin PRO |

"HTC" in these names doesn't seem to have anything to do with the phone company.

**What we didn't see.** We watched the network traffic of one for a short while, and the open connections of another at one moment. Neither contacted the tracking or update servers then. That doesn't mean they never do.

**What we didn't find.** Other people have reported a remote-control program called SilentSDK (`com.hotack.silentsdk`) on similar projectors. We didn't find it on the one we searched for it. But in [Kavan00's analysis](https://github.com/Kavan00/Android-Projector-C2-Malware) of a different model, it was the same app store that brought SilentSDK in. We take that as a good reason to remove the store.

## Addresses to block

If your router can block addresses, these are the ones we found inside the apps above:

```
aodintech.com
triplesai.com
bigbigcloud.cn
ipdatacloud.com
leiniao.com
hmma.baidu.com
dxp.baidu.com
```

Kavan00's page has a longer list for the malware.

## Not only these

In June 2025 the [FBI warned](https://www.ic3.gov/PSA/2025/PSA250605) that some internet-connected devices, digital projectors included, arrive with malicious software or pick it up during setup.
