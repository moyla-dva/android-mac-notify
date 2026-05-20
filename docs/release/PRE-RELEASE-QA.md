# Pre-Release QA

Use this checklist before uploading a public early-test package.

## Automated Checks

Run from a clean checkout or after all intended source changes are committed.

```bash
cd android
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease

cd ../mac/app
swift test

cd ../..
./mac/scripts/build-app-bundle.sh
./mac/scripts/package-dmg.sh
```

## Package Checks

- Android release APK is signed with release signing material, not the debug keystore.
- macOS DMG opens and contains `Android Mac Notify.app` plus an Applications shortcut.
- No APK, AAB, DMG, zip, keystore, token, local config, or build output is tracked by git.
- Release notes match the package version and platform support.

## Manual Smoke Test

- Android discovers Mac on the same Wi-Fi or hotspot.
- Manual Host / Port connection works when discovery is unavailable.
- Mac receives a pairing request and can approve it.
- Android notification access is granted and relay service stays active.
- Verification-code notification appears on Mac and can be copied.
- Link notification appears on Mac and can be opened.
- Android sends one file to Mac.
- Android sends multiple files to Mac.
- Large file transfer streams without loading the whole file into memory.
- Mac can queue files for Android and Android can receive/save them.
- Pausing relay on Android or Mac is reflected on the other side.
- Reinstalling Android clears local pairing as expected and requires pairing again.
