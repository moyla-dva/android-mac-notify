# Android Mac Notify · Desk Conduit Design System (v3)

> Single-page cross-platform design memory for macOS (`SwiftUI` + `AppKit`) and Android (`Jetpack Compose`).
> Visual metaphor: **Desk Conduit / Optical Arc Bridge** — a calm, native desk bridge between phone and Mac.

---

## 1. Direction & Intent

- **Human & Moment**: Desktop-first user working on Mac with an Android phone nearby. Interruption window is 2–5 seconds: paste an SMS verification code, drag/copy a received screenshot, or share a link from mobile without breaking flow.
- **Scope**: Strictly three high-frequency handoffs — **SMS verification codes**, **bidirectional files**, and **bidirectional text/links**. Zero notification floodgate, zero dashboard theater.
- **Visual Identity (Option A — Optical Arc Bridge)**: Two endpoints bridged by a subtle upward-arching optical arc (white origin → emerald `#34D399` receiver), unified across the macOS `.icns`, macOS menu bar glyph, Android adaptive icon, Android home bridge, and Android pairing hero.
- **Depth Strategy**:
  - **macOS**: Native `NSVisualEffectView` vibrancy (`.hudWindow`, `.popover`, `.underWindowBackground`) tinted with dark obsidian veil (`black 32%`) + crisp `1px` specular hairline borders (`white 8%–16%`).
  - **Android**: Deep obsidian canvas (`#0B0C0E`) + whisper-quiet translucent surface fills (`white 4.5%`) + hairline borders (`white 11%`).

---

## 2. Core Tokens

### Spacing (4px / 4dp Grid)
- `space-1`: `4` (micro icon/label gaps)
- `space-2`: `8` (compact control & row gaps)
- `space-3`: `12` (card internal padding, section rhythm)
- `space-4`: `16` (screen/popover horizontal margin, primary card padding)
- `space-6`: `24` (major section separation)

### Unified Obsidian Surface & Ink Ramp
| Role | Hex / Alpha | macOS (`RelayMacTheme`) | Android (`Color.kt`) |
| :--- | :--- | :--- | :--- |
| Canvas | `#0B0C0E` | `VisualEffectView` + obsidian veil | `RelayBlack` |
| Surface 1 (Sheet/Card) | `#141519` | `surface` / translucent `white 4.5%` | `RelaySurface1` |
| Surface 2 | `#1A1C21` | `surfaceRaised` | `RelaySurface2` |
| Surface 3 | `#22252B` | `surfaceMuted` | `RelaySurface3` |
| Hairline Border | `white 8–11%` | `border` | `outlineVariant` / `white 11%` |
| Strong Border | `white 14–16%` | `borderStrong` | `outline` / `white 14%` |
| Primary Ink / CTA Bg | `#F5F4F0` | `primaryButtonBackground` / `primaryText` | `RelayTextPrimary` |
| Primary CTA Ink | `#0D0E10` | `primaryButtonInk` | `RelayPrimaryInk` |
| Secondary Ink | `#A39E96` | `secondaryText` | `RelayTextSecondary` |
| Tertiary Ink | `#6B6760` | `mutedText` | `RelayTextTertiary` |

### Semantic Accents (~10% Visual Budget — Signal Only)
- **Emerald (`#34D399`)**: Live connection online dot, optical arc receiver glow, auto-copy & saved file confirmation.
- **Amber (`#FBBF24`)**: Pending pairing approval, paused / reconnecting state, missing permission banner.
- **Blue (`#60A5FA`)**: Actionable link & active transfer progress accents.
- **Red (`#F87171`)**: Errors, failed transfer, destructive confirmation.

### Typography & Tabular Digits
- **macOS**: Native sans-serif UI (`11 / 12 / 13pt`) + monospaced tabular digits for OTPs (`19pt` grouped `727 520` in HUD) and technical metadata (`host:port`, counts).
- **Android**: Native sans-serif (`12 / 14 / 18–21sp`) + `RelayMono` with `fontFeatureSettings = "tnum"` for counts, endpoints, and transfer percentages.
- **Rule**: Every dynamic number MUST use tabular digits (`.monospacedDigit()` / `"tnum"`).

### Concentric Radius & Touch Targets
- Pills & primary action chips: full capsule (`999`) on macOS HUD/buttons, `16dp` rounded dock buttons on Android.
- Cards / popovers: `10–12pt` (macOS) / `16–18dp` (Android).
- Touch / hit targets: Android icon buttons use `48dp` hit boxes framing crisp `38dp` visual pills; primary dock buttons `>= 50dp`.

---

## 3. Core Surfaces & Motion Discipline

- **macOS Top-Center Floating HUD (`ConduitHUDView`)**:
  - Non-activating floating capsule beneath the menu bar/notch with hover-pause auto-dismiss and monotonic `presentationID` animation guards.
  - **OTP**: Grouped mono code + `已复制 ⌘V` pill + subtle emerald countdown bar.
  - **Received File / Image**: Async downsampled 42×42 thumbnail for images + primary `复制图片` pill + draggable `拖走` chip + `定位`.
  - **Shared Link / Text**: Source kicker + compact URL/preview + `打开` / `复制`.
- **macOS Menu Bar Popover (`StatusMenuView`, 320pt)**:
  - Compact top device/status row (no raw IP clutter) + breatheable dashed drop-to-send card + slim clipboard push row + max 3 actionable recent items + collapsible inline preferences (Auto-Copy OTP, Launch at Login, Finder-open Save Directory + Change, LAN address, Forget Device).
- **macOS Main Window (`MainWindowView`) & Settings (`SettingsView`)**:
  - Sidebar-free native vibrancy window with top segmented pills (`记录 / 文件 / 连接`). Settings matches the exact vibrancy canvas and capsule buttons.
- **Android Single-Screen Optical Conduit (`ConduitHomeScreen`)**:
  - Zero bottom navigation bar. Top Mac name + `48dp` refresh/settings targets; center upward-arching **Optical Arc Bridge** (gentle emerald pulse along arc when online, dashed arc when paused, haptic feedback on tap); bottom transfer dock (`发送文件到 Mac` + clipboard button) + dismissible saved-file confirmation card; settings tucked in `ModalBottomSheet`.
- **Android Zero-Jump Share (`ShareProxyActivity`)**:
  - Transparent activity for text/link shares from Xiaohongshu/Chrome — dispatches silently in the background with a crisp Toast without leaving the current app.

---

## 4. Decisions Log

| Decision | Rationale | Date |
| :--- | :--- | :--- |
| Pivot to Desk Conduit v3 (`#0B0C0E` + native macOS vibrancy + `#34D399`) | Pure flat black felt generic; vibrancy + specular hairlines feel genuinely native on macOS and cohesive with Android obsidian | 2026-12-26 |
| Unify Optical Arc Bridge (Option A) across icons, menu bar, and Android home | One recognizable geometric signature connecting both devices instead of generic notification bells or straight lines | 2026-12-26 |
| Non-activating floating HUD + 60s transient clipboard auto-copy | Eliminates window switching for 2–5s OTP/screenshot handoffs while keeping clipboard managers clean | 2026-12-26 |
| Remove Android bottom 3-tab bar in favor of single-screen bridge + bottom sheet | 95% of daily sessions only check live state or tap send; infrequent settings belong in a sheet | 2026-12-26 |
