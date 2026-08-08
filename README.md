# HomeCam TV

Your Dahua NVR on the television, driven entirely by the remote.

A camera wall, recorded playback with a scrubbable timeline, and a health page that tells you whether
anything is actually recording. Built for Android TV and Google TV — not a phone app with a TV manifest
entry bolted on.

![Camera wall](docs/screenshots/01-camera-wall.jpg)

---

## What it does

**Camera wall.** Every camera at once, 1×1 / 2×2 / 3×3. Select one for fullscreen on the main stream.

**Recordings.** Pick a camera, then scrub a 24-hour timeline to any moment. Days with no footage are
visibly empty rather than silently unplayable.

| | |
|---|---|
| ![Recordings](docs/screenshots/02-recordings.jpg) | ![Playback](docs/screenshots/03-playback.jpg) |

**Status.** One sentence telling you whether everything is recording, then per-camera detail — which
stream each is on, what resolution, and whether it answered at all. A recorder that is unreachable is
reported as its own state, not as four dead cameras, because a router reboot and a dead camera need
different responses.

| | |
|---|---|
| ![Status](docs/screenshots/04-status.png) | ![Settings](docs/screenshots/05-settings.png) |

**Channel up / down changes camera.** Live, it moves to the next one. In playback it carries the moment
across — at 18:05 on camera 1, channel up plays 18:05 on camera 2, because you switch camera to see the
same event from somewhere else.

**Cameras configure themselves.** The app asks the recorder for its channel list and uses the recorder's
own names, so what a tile says matches the text burned into the video. Add a camera to the NVR, press
Scan, and it appears. Nothing about your setup is compiled in.

**It works around broken sub-streams.** Some channels advertise a sub-stream that returns audio and no
video. The app notices when a stream produces no picture, remembers it, and uses the main stream for
that camera from then on. You can also pin any camera to Auto / HD / SD by hand.

---

## Why not the alternatives

| Instead of | The problem |
|---|---|
| **The NVR's own HDMI output** | Needs the recorder next to the TV, and its interface is a mouse-driven desktop UI from 2010 |
| **The vendor's mobile app, cast** | Designed for a touchscreen. Casting adds latency and a phone that has to stay awake |
| **A generic RTSP player** | Plays one stream. No camera list, no recorded playback, no timeline, no idea whether anything is recording |
| **General-purpose camera apps** | Usually phone-first, so the d-pad is an afterthought: focus lands nowhere, controls can't be reached, and text is sized for arm's length |

The specific thing this does better is **being usable with a remote in one hand from across a room.**
Every screen defines the control it opens on, so focus never lands nowhere and the remote never goes
dead. Up out of a page returns to the tab you're on. Text is sized for three metres, not for a phone.

It is also **small**: one APK per CPU architecture, ~45–63 MB, instead of a single ~198 MB build carrying
decoders for every architecture. On a TV box with 8 GB of storage that is the difference between
"sideload it" and "can't".

---

## Requirements

- Android TV or Google TV, **Android 6.0 (API 23)** or newer
- A Dahua-protocol NVR or IP camera reachable on the same network, with RTSP enabled
- Sub-streams enabled on each channel (`Camera → Encode → Sub Stream`) — the wall uses them so that
  nine cameras don't decode nine full-resolution streams

---

## Install

Releases ship **one APK per architecture**. Install the one matching your device:

```sh
adb connect <tv-ip>:5555
adb shell getprop ro.product.cpu.abi     # tells you which
adb install -r app-<abi>-release.apk
```

| APK | For |
|---|---|
| `app-armeabi-v7a-release.apk` | 32-bit TV boxes. Many TVs report `armeabi-v7a` with no 64-bit ABI at all |
| `app-arm64-v8a-release.apk` | 64-bit TV hardware, and the emulator on an Apple Silicon Mac |
| `app-x86_64-release.apk` | The emulator on an Intel Mac |

Installing the wrong one succeeds and then fails when the decoder loads — on the first camera, not at
install time — which looks like a broken app rather than a wrong file. Check the ABI first.

## Set it up

1. Open **Settings**
2. **Address** — your recorder's IP. The editor takes digits only and moves between octets by itself
3. **User** and **Password**
4. **Scan for cameras**

Everything is stored on the TV. Nothing is sent anywhere.

---

## Build from source

Needs **JDK 17** — Gradle 8.9 and AGP 8.6 accept nothing else.

```sh
./build-apk.sh              # debug APKs
./build-apk.sh --install    # debug, then push to the connected TV (picks the right ABI)
./build-apk.sh --release    # signed release, requires ../signing/keystore.properties
```

Kotlin 2.0 · Compose (BOM 2024.09.03) · `androidx.tv:tv-material` · libVLC 3.6.5 for decoding ·
Dahua CGI over HTTP Digest for camera discovery, snapshots and the recording index.

---

## Made with love by Hirnaymay Bhaskar

- Source — [github.com/octopols](https://github.com/octopols)
- Support — [paypal.me/hirnaymay](https://paypal.me/hirnaymay)

Contributions welcome — see [CONTRIBUTING.md](CONTRIBUTING.md).
