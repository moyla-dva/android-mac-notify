# Release Guide

This guide explains how to build packages that can be shared through GitHub Releases.

Current public release channel: early test build.

Do not upload debug packages for public installation.

Before uploading artifacts, run the [Pre-Release QA checklist](PRE-RELEASE-QA.md).

Release notes must describe the packages actually uploaded for that tag. If `main` is ahead of the latest packaged build, keep that distinction clear in README and GitHub Release copy.

## Android

Do not distribute:

- `app-debug.apk`
- APKs signed with the debug keystore
- Packages containing local debug config, test certificates, or machine-specific paths

For public releases:

- Use the `release` build type
- Sign with a release keystore
- Never commit the release keystore, passwords, or `keystore.properties`
- Install the APK on a real Android device before uploading
- Android app data is not backed up by the system. Pairing and device tokens must be recreated after reinstalling or moving to another phone.

The project reads Android release signing config from `~/.android-mac-notify/signing/keystore.properties` by default, or from `ANDROID_MAC_NOTIFY_SIGNING_DIR` when that environment variable is set. Legacy in-repo `android/keystore.properties` is still supported as a fallback. Signing material is intentionally ignored by git.

Build:

```bash
cd android
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
cp app/build/outputs/apk/release/app-release.apk \
  app/build/outputs/apk/release/android-mac-notify-android-v0.1.2.apk
```

If signing config exists, the generated release APK can be installed directly. Without signing config, do not use the release APK as a public download.

Network note:

- Current builds use local-network HTTP between the Android phone and Mac.
- This is intended for same Wi-Fi or Android hotspot early testing.
- Optional TLS plumbing can remain in the codebase, but the early-test product posture is trusted local network first.
- A future stable release should add a hardened encrypted local channel before positioning the app for broader untrusted-network use.

## Mac

Build the app bundle:

```bash
./mac/scripts/build-app-bundle.sh
```

Output:

```text
mac/dist/Android Mac Notify.app
```

Package DMG:

```bash
./mac/scripts/package-dmg.sh
```

Output:

```text
mac/dist/Android-Mac-Notify-macOS-arm64-v0.1.2.dmg
```

For public releases:

- Prefer DMG for end users
- Keep zip as an optional fallback if needed
- Add Developer ID signing and notarization before calling the package stable
- Clearly mention Gatekeeper behavior while the package is not notarized

## Open Source Safety Check

Do not commit:

- Android keystore files: `.jks`, `.keystore`, `.p12`
- `local.properties`
- Build artifacts: APK, AAB, DMG, ZIP
- Real tokens, passwords, or API keys
- Local runtime state, paired-device data, or logs

These common artifacts are covered by `.gitignore`.
