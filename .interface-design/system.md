# Android Mac Notify · Interface Design System

> Single-page cross-platform design memory for macOS (`SwiftUI`) and Android (`Jetpack Compose`).
> Inspired by precision utility tools (Linear / Raycast / Apple native utilities).

---

## 1. Direction & Intent

- **Human & Moment**: Desktop-first user working on Mac with an Android phone nearby. Interruption window is 2–5 seconds (grab a verification code, drop/receive a file, open a shared link).
- **Personality**: Precision & Quiet Utility — calm under interruption, unmistakable single focal point, zero dashboard theater.
- **Foundation**: Warm charcoal dark (`#0A0A0A` canvas, single neutral hue stepped gently by lightness).
- **Depth Strategy**: **Borders-only** — low-opacity hairline borders (`rgba(255,255,255,0.08)` default, `0.14` emphasis) + whisper-quiet surface elevation steps. No heavy drop shadows or decorative gradients.

---

## 2. Core Tokens

### Spacing (4px / 4dp Grid Only)
- `space-1`: `4` (micro icon/label gaps)
- `space-2`: `8` (compact control & row gaps)
- `space-3`: `12` (card internal padding, section rhythm)
- `space-4`: `16` (screen/popover horizontal margin, primary card padding)
- `space-6`: `24` (major section separation)

### Surface & Border Ramp (Single Warm Neutral Hue)
| Role | Hex / Alpha | macOS (`RelayMacTheme`) | Android (`Color.kt`) |
| :--- | :--- | :--- | :--- |
| Canvas | `#0A0A0A` | `window` | `RelayBlack` |
| Surface 1 | `#111111` | `surface` | `RelaySurface1` |
| Surface 2 | `#181818` | `surfaceRaised` / `sidebar` | `RelaySurface2` |
| Surface 3 | `#202020` | `surfaceMuted` | `RelaySurface3` |
| Hover / Active | `white 6%` | `hoverFill` | `surfaceVariant` |
| Hairline Border | `white 8%` | `border` | `outlineVariant` |
| Strong Border | `white 14%` | `borderStrong` | `outline` |

### Four-Tier Text Hierarchy
| Tier | Hex | Role |
| :--- | :--- | :--- |
| Primary | `#F0EDE8` | Titles, verification code, active values |
| Secondary | `#A39B93` | Body previews, supporting copy |
| Tertiary / Muted | `#67625C` | Category kickers, timestamps, metadata |
| Quaternary | `#363330` | Disabled / structural hints |

### Semantic Accents (~10% Visual Budget — Never Smeared)
- **Emerald (`#4ADE80`)**: Live connection online dot, file handoff confirmation — **status signal only**, not generic link color.
- **Amber (`#FBBF24`)**: Verification code focal highlight, pairing approval waiting, paused state.
- **Blue (`#60A5FA`)**: Actionable link & active file transfer progress.
- **Red (`#F87171`)**: Errors, failed transfer, destructive confirmation.

### Typography & Tabular Digits
- **macOS scale**: `11` (kicker/meta) · `12` (body/button) · `13` (row title) · `18` (verification code hero).
- **Android scale**: `11` (mono label) · `12` (caption) · `14` (body/button) · `18–22` (status title).
- **Rule**: Every dynamic number (verification codes, byte progress, transfer speed, counters, timestamps, host:port) MUST use tabular digits (`.monospacedDigit()` on macOS, `fontFeatureSettings = "tnum"` on Android).

### Concentric Radius
- `outerRadius = innerRadius + padding`
- Small controls/buttons: `6` (macOS) / `10` (Android)
- Cards / rows: `8–10` (macOS) / `12–16` (Android)
- Drop overlay framing a `4–6px` inset: `10–12`

---

## 3. Interaction & Motion Discipline

- **High-frequency actions**: No decorative or looping animations (no pulsing rings).
- **Hover & Press (macOS)**: Every interactive button/row in the menu bar and settings MUST show a hover surface tint (`hoverFill`) and tactile press feedback (`scaleEffect(0.97)` with `0.12s easeOut`).
- **Hit Areas**: macOS action cells `minHeight: 34pt`; Android touch controls `minHeight: 48dp`.
- **States**: Every surface explicitly handles `default`, `hover/pressed`, `empty`, `loading/transferring`, and `error`.

---

## 4. Key Patterns

- **Menu Bar Action Card (macOS)**: `12pt` horizontal padding, `8pt` radius, `1px` semantic border (`22%` opacity), single focal element (18pt mono bold code for verification cards), bottom split action cells (`minHeight: 34pt`) using `RelayInteractiveCellButtonStyle`.
- **Settings Overview (macOS)**: Single scrollable page, `16pt` horizontal padding, `12pt` row vertical padding, strictly `11 / 12 / 13pt` typography, quiet ghost buttons with hover/press states.
- **Android Relay Status Card**: Left-aligned precision telemetry strip (`16dp` padding, `12dp` radius) — live 8dp status dot + status headline + `tnum` Mac host/port + 48dp primary/secondary action buttons.

---

## 5. Decisions Log

| Decision | Rationale | Date |
| :--- | :--- | :--- |
| Borders-only dark mode | Shadows vanish on `#0A0A0A`; `8%` white hairlines keep density crisp | 2026-12-26 |
| Verification-code hero at `18pt` mono bold | Passes 2-second squint test in menu bar popover | 2026-12-26 |
| Replace Android `GlowRing` with status strip | Infinite 120dp pulsing ring felt like a cleaner/booster app, clashing with quiet utility | 2026-12-26 |
| Unify macOS hover/press button styles | Plain `.buttonStyle(.plain)` left menu actions feeling lifeless | 2026-12-26 |
