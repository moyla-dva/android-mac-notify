# Android Mac Notify

Android Mac Notify is a lightweight local-network Desk Conduit between an Android phone and a Mac on the same Wi-Fi or personal hotspot.

It focuses strictly on three high-frequency desk handoffs — **SMS verification codes**, **bidirectional files**, and **bidirectional text/links** — with native macOS vibrancy, floating HUD pills, and zero-jump Android sharing.

[Download v0.1.2 early test build](https://github.com/moyla-dva/android-mac-notify/releases/tag/v0.1.2) · [Release guide](docs/release/RELEASE.md) · License: MIT

## What It Does

- **SMS verification codes (Android → Mac)**:
  - Strictly filtered via a cross-platform rule contract (`shared/verification-rules.json`) so general app spam never interrupts your desk
  - Automatically copies incoming codes to the macOS clipboard (with transient/concealed pasteboard markers and 60-second safe auto-clear) and pops a non-activating floating HUD pill
- **Bidirectional file delivery (Android ↔ Mac)**:
  - **Android → Mac**: Share files via Android's system share sheet or the home dock; received files appear in a floating Mac HUD pill with instant drag-and-drop, Finder reveal, and (for images) thumbnail preview + one-click **Copy Image**
  - **Mac → Android**: Drag files directly onto the macOS menu bar icon or drop zone, or use macOS **Open With**; Android receives automatically in the background and posts a tap-to-open/install notification
- **Bidirectional text & link handoff (Android ↔ Mac)**:
  - **Android → Mac**: Zero-jump transparent share proxy (`ShareProxyActivity`) sends links/text silently from apps like Xiaohongshu or Chrome without leaving your reading flow, or send clipboard text in one tap from the home dock
  - **Mac → Android**: Send macOS clipboard text/links to Android directly from the menu bar popover; Android surfaces a quick open-link / copy notification
- **Seamless Wi-Fi & Hotspot switching**:
  - Automatic mDNS (`_amnotify._tcp`) + LAN subnet rediscovery in the background when switching between personal hotspot and home Wi-Fi, verified against the paired device before updating the saved endpoint
- **Native macOS ergonomics**:
  - Optical Arc Bridge menu bar glyph, adaptive frosted popover, sidebar-free main ledger window, and native **Launch at Login** (`SMAppService`)

The app is intentionally not a full phone mirror, remote-control tool, or general notification floodgate.

## Download

Go to [v0.1.2 Releases](https://github.com/moyla-dva/android-mac-notify/releases/tag/v0.1.2) for the earlier packaged test build, or build from `main` for the latest Desk Conduit redesign:

- Android: `android/app/build/outputs/apk/release/app-release.apk`
- macOS: `mac/dist/Android Mac Notify.app` (Apple Silicon, macOS 13+)

## Setup

1. Open **Android Mac Notify** on Mac (the curved optical arc icon appears in the macOS menu bar).
2. Install and open the Android APK.
3. Connect Android and Mac to the same Wi-Fi, or connect Mac to the phone's personal hotspot.
4. On Android, pick the discovered Mac (or enter its address manually), send a pairing request, and approve it on Mac.
5. Grant Android Notification Access (and optional battery/notification permissions) for automatic SMS code relay and received-file alerts.

## Known Limits

- macOS builds are ad-hoc signed and not notarized yet. If macOS blocks first launch, move the app to `/Applications`, right-click it, and choose **Open**.
- Designed for trusted local Wi-Fi or personal hotspot networks. Optional TLS pinning plumbing is included in the codebase while local HTTP/WebSocket remains the default for early local builds.
- Android background reliability depends on vendor battery optimization settings.
- Multi-device management, phone ringing, remote control, and continuous clipboard mirroring are intentionally out of scope.

## Repository Layout

```text
android-mac-notify/
  android/          Android app source, Gradle config, and unit tests
  mac/              macOS SwiftPM app source, app bundle template, and packaging scripts
  shared/           Cross-platform verification code rule contract & shared test fixtures
  assets/           Shared Optical Arc Bridge app icon sources (SVG/PNG/iconset)
  .interface-design/ Desk Conduit visual design tokens & system reference
  design-previews/  Interactive HTML prototype (conduit-redesign-v3.html)
  design-system/    Legacy product/design reference docs
  docs/             Operational and release documentation
  scripts/          Icon generation and utility scripts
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

Android release signing reads `~/.android-mac-notify/signing/keystore.properties` by default, or `ANDROID_MAC_NOTIFY_SIGNING_DIR` when set. Keystores and signing passwords must not be committed.

## Docs

- [Documentation Scope](docs/README.md)
- [Release Guide](docs/release/RELEASE.md)
- [Pre-Release QA](docs/release/PRE-RELEASE-QA.md)
