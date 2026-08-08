# HomeCam TV

Your Dahua NVR on the television, driven entirely by the remote.

![Camera wall](docs/screenshots/01-camera-wall.jpg)

## What it does

- **Camera wall** — every camera at once, 1×1 / 2×2 / 3×3. Select one for fullscreen.
- **Recorded playback** — scrub a 24-hour timeline to any moment. Days with no footage read as empty.
- **Status** — whether everything is actually recording, and which stream each camera is on.
- **Channel up / down changes camera** — in playback it keeps the time, so 18:05 on camera 1 becomes
  18:05 on camera 2.
- **Cameras configure themselves** — the app asks the recorder for its channels and uses its names.
- **Handles broken sub-streams** — spots a stream with no picture and falls back to the main one.

| | |
|---|---|
| ![Recordings](docs/screenshots/02-recordings.jpg) | ![Playback](docs/screenshots/03-playback.jpg) |
| ![Status](docs/screenshots/04-status.png) | ![Settings](docs/screenshots/05-settings.png) |

## How it compares

| Alternative | What HomeCam TV gives you over it |
|---|---|
| **[tinyCam Monitor FREE](https://play.google.com/store/apps/details?id=com.alexvas.dvr)**<br>$0, ad-supported | No ads. No 4-camera live limit — every channel the recorder reports. Recorded playback with a 24-hour timeline, which the free tier doesn't include at all. Cameras discovered and named by the recorder instead of added one at a time. |
| **[tinyCam PRO](https://play.google.com/store/apps/details?id=com.alexvas.dvr.pro)**<br>$3.99 one-off | Free and open source. Playback reads the **recorder's own archive** — a timeline of what the NVR actually holds, scrubbed with the d-pad, rather than footage the app recorded itself. Channel up/down changes camera and keeps the moment. Detects a sub-stream that returns no picture and falls back to the main one. A status page that answers "is everything recording" in a sentence. Nothing to configure per camera. |
| **[DMSS](https://play.google.com/store/apps/details?id=com.mm.android.DMSS)**<br>Dahua's own, free | A real television interface. DMSS installs on Android TV but is a phone UI — reports are that it doesn't work properly there. Every control here is reachable with a d-pad, and text is sized for three metres. |
| **VLC**<br>free | A camera list, recorded playback, and recording health. VLC plays one stream you paste in and knows nothing about the recorder. |
| **The NVR's own HDMI output / web UI** | The recorder can stay in the cupboard. No mouse, no Internet Explorer-era plugin, no second display. |

### What's missing — come and build it

tinyCam PRO is still the better buy for mixed hardware, and it's fair to say why: thousands of camera
brands, PTZ, two-way audio, motion alerts, 24/7 recording to disk/cloud/FTP, time-lapse, a web server.
This app has none of it. Each one is a good first contribution, and the hard part — a TV interface that
never loses focus — already works:

| | Where to start |
|---|---|
| **PTZ** | Dahua exposes a PTZ CGI. The work is the d-pad scheme: pan on the stick, and a way to leave |
| **Motion alerts** | The recorder already publishes events; nothing subscribes to them yet |
| **ONVIF** | Would end the Dahua-only limitation and open the app to most other recorders |
| **Two-way audio** | Nothing in the app captures a microphone today |
| **Recording to the TV** | The stream is already decoded; it isn't written anywhere |
| **Push notifications** | DMSS has them, this doesn't |

**One thing is deliberately out of scope: writing to the recorder.** The app reads configuration and
never changes it. A camera setup is the thing standing between you and evidence, and a TV in the living
room is the wrong place to reconfigure it by accident. Use the NVR's own interface for that.

[CONTRIBUTING.md](CONTRIBUTING.md) covers the setup and the focus rules that keep a d-pad usable.

## Requirements

- Android TV / Google TV, **Android 6.0+**
- A Dahua-protocol NVR or camera on the same network, RTSP enabled
- Sub-streams enabled per channel (`Camera → Encode → Sub Stream`) — the wall uses them

## Install

```sh
adb connect <tv-ip>:5555
adb shell getprop ro.product.cpu.abi     # which APK you need
adb install -r app-<abi>-release.apk
```

| APK | For |
|---|---|
| `armeabi-v7a` | 32-bit TV boxes — most TVs, including ones running Android 14 |
| `arm64-v8a` | 64-bit TV hardware |
| `x86_64` | Emulator |

The wrong ABI installs fine, then fails on the first camera. Check first.

## Set it up

Settings → **Address** (digits only, octets advance themselves) → **User** and **Password** →
**Scan for cameras**.

Everything stays on the TV.

## Build

Needs **JDK 17**.

```sh
./build-apk.sh              # debug
./build-apk.sh --install    # debug, pushed to the TV with the right ABI
./build-apk.sh --release    # signed, needs ../signing/keystore.properties
```

Kotlin 2.0 · Compose · `androidx.tv:tv-material` · libVLC · Dahua CGI over HTTP Digest.

---

Made with love by **Hirnaymay Bhaskar** —
[github.com/octopols](https://github.com/octopols) ·
[paypal.me/hirnaymay](https://paypal.me/hirnaymay)

Contributions welcome — see [CONTRIBUTING.md](CONTRIBUTING.md).
