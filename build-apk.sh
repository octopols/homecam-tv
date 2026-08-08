#!/bin/bash
#
# Builds a sideloadable debug APK.
#
# Debug rather than release, on purpose: a release build needs a signing key, and an unsigned release APK
# cannot be installed at all. The debug build is signed with the local debug keystore, which is exactly what
# `adb install` wants. It carries `.debug` on its application id, so it can sit alongside a release build on
# the same TV.
#
# Usage:
#   ./build-apk.sh              build only
#   ./build-apk.sh --install    build debug, then push to the connected TV over adb
#   ./build-apk.sh --release    build a signed release APK and archive it
#   ./build-apk.sh --release --install
#
# Release vs debug matters for daily use, not just tidiness. A debug build keeps Compose's runtime checks and
# source information, and is marked debuggable, which stops ART optimising it ahead of time. The release build is
# noticeably quicker to open a screen and lighter while four streams are decoding.
#
set -euo pipefail

cd "$(dirname "$0")"

# Locate a JDK 17. Gradle 8.9 and AGP 8.6 both need 17 specifically — 21 is not accepted by this AGP, and
# 11 is too old for the Kotlin toolchain.
if [ -z "${JAVA_HOME:-}" ]; then
  for candidate in \
    /opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home \
    /Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home \
    "/Applications/Android Studio.app/Contents/jbr/Contents/Home"
  do
    if [ -x "$candidate/bin/java" ]; then
      export JAVA_HOME="$candidate"
      break
    fi
  done
fi

if [ -z "${JAVA_HOME:-}" ]; then
  echo "No JDK 17 found. Install one with:" >&2
  echo "  brew install openjdk@17" >&2
  exit 1
fi

echo "JAVA_HOME=$JAVA_HOME"
"$JAVA_HOME/bin/java" -version 2>&1 | head -1

# The Android SDK location. local.properties wins if present; otherwise fall back to the usual spot.
if [ ! -f local.properties ] && [ -d "$HOME/Library/Android/sdk" ]; then
  echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties
  echo "wrote local.properties -> $HOME/Library/Android/sdk"
fi

# --release anywhere in the arguments selects the signed variant.
VARIANT="debug"
for arg in "$@"; do
  [ "$arg" = "--release" ] && VARIANT="release"
done

if [ "$VARIANT" = "release" ]; then
  if [ ! -f "../signing/keystore.properties" ]; then
    echo "No signing/keystore.properties found — a release build cannot be signed without it." >&2
    exit 1
  fi
  ./gradlew --no-daemon assembleRelease
  OUT="app/build/outputs/apk/release"
else
  ./gradlew --no-daemon assembleDebug
  OUT="app/build/outputs/apk/debug"
fi

# One APK per ABI. libVLC's decoder stack is ~40-55 MB per architecture, so a single APK carrying all of them
# would be ~198 MB of which only one slice is usable on any given device.
echo
echo "Built:"
found=0
for apk in "$OUT"/app-*-"$VARIANT".apk; do
  [ -f "$apk" ] || continue
  found=1
  printf '  %-40s %s\n' "$(basename "$apk")" "$(ls -lh "$apk" | awk '{print $5}')"
done
if [ "$found" = 0 ]; then
  echo "Build reported success but no APK appeared in $OUT." >&2
  exit 1
fi

# Archive every release APK under a version-stamped name, so the exact binary running on the TV is always on
# hand — for reinstalling after a factory reset, or for putting the previous version back if a new one misbehaves.
if [ "$VARIANT" = "release" ]; then
  VERSION="$(grep -m1 'versionName *=' app/build.gradle.kts | sed -E 's/.*"([^"]+)".*/\1/')"
  CODE="$(grep -m1 'versionCode *=' app/build.gradle.kts | sed -E 's/[^0-9]*([0-9]+).*/\1/')"
  ARCHIVE="../apk"
  mkdir -p "$ARCHIVE"
  for f in "$OUT"/app-*-release.apk; do
    [ -f "$f" ] || continue
    ABI_PART="$(basename "$f" | sed -E 's/^app-(.*)-release\.apk$/\1/')"
    cp -f "$f" "$ARCHIVE/HomeCam-$VERSION($CODE)-$ABI_PART.apk"
  done
  echo
  echo "Archived to $(cd "$ARCHIVE" && pwd):"
  ls -1sh "$ARCHIVE" | tail -n +2 | sed 's/^/  /'
fi

INSTALL="no"
for arg in "$@"; do
  [ "$arg" = "--install" ] && INSTALL="yes"
done

if [ "$INSTALL" != "yes" ]; then
  echo
  echo "To install on the TV:  ./build-apk.sh${VARIANT:+ --$VARIANT} --install"
  exit 0
fi

ADB="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb"
if [ ! -x "$ADB" ]; then
  echo "adb not found at $ADB" >&2
  exit 1
fi

echo
"$ADB" devices

# Ask the device which architecture it is, rather than guessing. Installing the wrong ABI fails at the point
# libVLC tries to load its .so — which happens on the first camera, not at install time, so it would look like
# a broken app rather than a wrong APK.
ABI="$("$ADB" shell getprop ro.product.cpu.abi 2>/dev/null | tr -d '\r\n')"
if [ -z "$ABI" ]; then
  echo "No device is reachable over adb. Connect the TV first:" >&2
  echo "  adb connect <tv-ip>:5555     (enable ADB debugging on the TV)" >&2
  exit 1
fi
echo "device ABI: $ABI"

APK="$OUT/app-$ABI-$VARIANT.apk"
if [ ! -f "$APK" ]; then
  echo "No APK was built for $ABI. Add it to the splits block in app/build.gradle.kts." >&2
  exit 1
fi

# -r reinstalls over an existing copy and keeps its stored settings, so an update does not wipe the recorder
# address, the camera names or the privacy PIN.
"$ADB" install -r "$APK"

echo
echo "Installed. Launch it from the TV home row, or:"
echo "  $ADB shell monkey -p com.octopols.homecam.debug -c android.intent.category.LEANBACK_LAUNCHER 1"
