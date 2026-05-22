# Android Mac Notify

Android Mac Notify lets an Android phone hand off useful events to a Mac on the same trusted local network.

It is built for a simple desk setup: keep the phone nearby, work on the Mac, and handle Android verification codes, links, and file delivery without picking up the phone every time.

[Download v0.1.2 early test build](https://github.com/moyla-dva/android-mac-notify/releases/tag/v0.1.2) · [Release guide](docs/release/RELEASE.md) · License: MIT

The packaged public build is currently `v0.1.2`. The `main` branch is ahead of those artifacts and includes ongoing work on Mac-side pairing approval, realtime relay state, file transfer surfaces, and menu bar behavior.

## What It Does

- Sends selected Android notification events to Mac
- Detects verification codes and lets you copy them from the Mac menu bar
- Detects links and opens them on Mac
- Sends files from Android to Mac through the Android share sheet or the app's file page
- Supports single-file, multi-file, and large-file streaming transfer
- Lets Android request access while Mac confirms the pairing
- Discovers nearby Macs on the same Wi-Fi or phone hotspot, with manual connection as a fallback
- Lets either side pause and resume relay state
- Shows actionable Mac menu bar prompts, then retracts automatic prompts after a short delay
- Keeps a Mac-side recent activity and file delivery ledger

The app is intentionally not a full phone mirror, remote-control tool, or general notification floodgate. The current direction is conservative: only events that are likely to be useful on the Mac should interrupt you.

## Download

Go to [v0.1.2 Releases](https://github.com/moyla-dva/android-mac-notify/releases/tag/v0.1.2) and download:

- Android: `android-mac-notify-android-v0.1.2.apk`
- macOS: `Android-Mac-Notify-macOS-arm64-v0.1.2.dmg`

Current macOS package is Apple Silicon only and requires macOS 13 or later.

## Setup

1. Open Android Mac Notify on Mac. For normal use, open the packaged `.app` so the `AMN` menu bar item is available.
2. Install and open the Android APK.
3. Put Android and Mac on the same Wi-Fi, or connect both through the phone hotspot.
4. On Android, choose the discovered Mac or enter the Mac address manually.
5. Send the access request from Android and confirm the pairing request on Mac.
6. Enable Android notification access when prompted.

For file delivery, choose Android Mac Notify from Android's system share sheet, or open the app's file page and select files there.

## Known Limits

This is an early test build.

- macOS package is ad-hoc signed and not notarized yet. If macOS blocks the first launch, move the app to Applications, right-click it, and choose Open.
- Current transport is designed for trusted local Wi-Fi or a phone hotspot. The default local channel is HTTP/WebSocket; optional TLS plumbing exists in the codebase but is not the default product posture for this early test channel.
- Android notification reliability depends on each phone vendor's background restrictions.
- Notification filtering is intentionally conservative and may miss some useful app-specific cases.
- Multi-device management, phone ringing, remote control, clipboard sync, and resumable file transfer are not part of the current release.

## Repository Layout

```text
android-mac-notify/
  android/   Android app source, Gradle config, tests, and local release assets
  mac/       macOS app source, app bundle template, packaging scripts, and local builds
  assets/    Shared app icon source files
  docs/      Operational docs only; no UI design direction
  design-system/ Product/design authority, project rule packets, and implementation contracts
  design-previews/ HTML design specimens used as visual implementation references
  scripts/   Repository utility scripts
```

## Development

Android:

```bash
cd android
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Mac:

```bash
cd mac/app
swift test
cd ../..
./mac/scripts/build-app-bundle.sh
```

Release packaging:

```bash
cd android
./gradlew :app:assembleRelease
cd ..
./mac/scripts/build-app-bundle.sh
./mac/scripts/package-dmg.sh
```

Android release signing reads `~/.android-mac-notify/signing/keystore.properties` by default, or `ANDROID_MAC_NOTIFY_SIGNING_DIR` when set. Legacy in-repo `android/keystore.properties` is still supported as a fallback. Keystores and signing passwords must not be committed.

## Docs

- [Documentation Scope](docs/README.md)
- [Release Guide](docs/release/RELEASE.md)
- [Pre-Release QA](docs/release/PRE-RELEASE-QA.md)
