# Contributing

Thanks for taking the time. This is a TV app, which changes what "works" means — most of the notes
below exist because something looked fine on a laptop and was unusable from a sofa.

## Getting it running

```sh
./build-apk.sh --install    # builds debug and pushes to the connected TV
```

You need **JDK 17** (Gradle 8.9 and AGP 8.6 accept nothing else) and a Dahua-protocol recorder on your
network. No recorder to hand? The app runs without one — it shows its unconfigured state, which is worth
keeping working.

An Android TV emulator is enough for anything about focus and layout:

```sh
sdkmanager --install "system-images;android-34;android-tv;arm64-v8a"
avdmanager create avd -n tv -k "system-images;android-34;android-tv;arm64-v8a" -d tv_1080p
```

It reproduces real focus bugs faithfully. It cannot tell you whether something is legible at three
metres — only a television can.

## The rules that matter here

**Everything must be reachable with a d-pad.** No touch targets, no hover-only affordances, no gesture
that has no key equivalent.

**Focus must never land nowhere.** This is the single most common bug in TV apps and the remote appears
to die when it happens. Two rules prevent it:

- A screen names the control it opens on, with `Modifier.contentEntry()`.
- Anything at a screen edge names its vertical neighbour instead of relying on geometry. Focus search
  only considers candidates inside the source's beam, so a right-aligned button with nothing above it
  finds nothing at all.

**Focus must be visible.** If you add a focusable, it must change appearance when focused. A focus stop
you cannot see is worse than no focus stop.

**Anything that has to be read when focused must be inside the focusable.** Only the focused element is
scrolled into view, so a label outside it can end up past the edge of the list.

**A list only scrolls as focus moves through it.** Read-only content after the last focusable is content
nobody can reach.

**Legibility at three metres beats density.** When in doubt, one size larger and one item fewer.

## Code style

Match the file you are editing. In general:

- Comments explain **why**, never what. If a comment restates the code, delete one of them.
- Prefer code that needs no comment. Name the constant, extract the function.
- No hardcoded device assumptions — no IP addresses, credentials, channel counts or camera names. If the
  recorder can be asked, ask it; if it cannot, let the viewer set it.
- Keep diffs minimal and to the point. Unrelated tidying makes a change hard to review.

## Verifying focus behaviour

Reading pixels will not tell you where focus is. Ask the accessibility tree:

```sh
adb shell uiautomator dump /sdcard/u.xml && adb shell cat /sdcard/u.xml \
  | tr '<' '\n<' | grep 'focused="true"'
```

That reports which node genuinely holds focus, and returns nothing when the answer is "none" — which is
exactly the bug you are usually hunting.

## Submitting

- One concern per pull request.
- Say which device you tested on, and whether it was a real TV or the emulator.
- If it changes anything about focus or navigation, say what you pressed and what happened.
- If it changes the look, a photo of the screen from a normal viewing distance is worth more than a
  screenshot.

## Reporting a bug

Include the device and its Android version, the recorder model (Settings shows it), and what you pressed.
For anything about focus or navigation, the `uiautomator` output above is the most useful thing you can
attach. Please do not include your recorder's address, username or password.
