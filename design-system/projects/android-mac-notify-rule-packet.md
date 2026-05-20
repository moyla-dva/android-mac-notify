# Android Mac Notify Rule Packet

This is the project-specific rule packet for Android Mac Notify.

It is generated from the universal method in:

- [PRODUCT-DESIGN-SYSTEM-V4.md](/Users/vainve/android-mac-notify/design-system/PRODUCT-DESIGN-SYSTEM-V4.md)
- [DESIGN-SYSTEM-STACK.md](/Users/vainve/android-mac-notify/design-system/DESIGN-SYSTEM-STACK.md)

Its current authority chain is:

- [android-mac-notify-product-planning-packet.md](/Users/vainve/android-mac-notify/design-system/projects/android-mac-notify-product-planning-packet.md) as the planning authority
- [relay-direction-board-v2.html](/Users/vainve/android-mac-notify/design-previews/relay-direction-board-v2.html) as the chosen surface-claim direction
- [android-mac-notify-frontend-only-v1.html](/Users/vainve/android-mac-notify/design-previews/android-mac-notify-frontend-only-v1.html) as the current language master specimen
- [android-mac-notify-extracted-specimen-v2.html](/Users/vainve/android-mac-notify/design-previews/android-mac-notify-extracted-specimen-v2.html) as the current implementation-target specimen

This packet is not a universal design-system rule.
It only governs this product.
It is downstream of the planning packet and approved frontend specimen.
It must extract from them rather than visually reinterpret them.

## 1. Core Judgment

Android Mac Notify is not a two-end control center.

It is a quiet relay layer that turns Android events into ready-to-use Mac actions, then preserves what happened as trustworthy history.

This packet assumes the upstream product planning packet is already accepted.
It does not re-argue the product role.
It translates that role into design behavior.

The product is:

- an **invisible utility** on its primary surface
- a **developer / infrastructure ledger** on its review surface
- a **light guided utility** on Android

The product is not:

- a dashboard shell
- a mirrored phone-on-desktop experience
- a card-heavy command center
- a symmetric "both ends are equally central" product

## 2. Decision Authority

When this project's design layers disagree, this order wins:

1. The product should minimize interruption and finish high-value actions quickly.
2. The Mac edge surface is primary.
3. The Mac review surface exists to confirm, audit, and recover.
4. Android exists to pair, send, confirm, and lightly recover.
5. The selected language is quiet, semantic, and exact.
6. Density is scene-based, not taste-based.
7. Current code structure does not become product authority automatically.

Practical rule:

- existing module names may be implementation artifacts
- they do not automatically define the product's information architecture

## 3. Surface Map

### A. Mac menu bar popover

Role:

- primary action surface

Posture:

- invisible utility
- precision tool

Frequency:

- highest-frequency Mac surface

Default job:

- receive the newest event
- expose the next obvious action
- surface pairing or file handoff when urgent

Allowed density:

- medium to medium-high
- short rows
- zero decorative sprawl

Must feel like:

- action-ready
- immediate
- calm under interruption

Must not feel like:

- a mini dashboard
- a miniature full app

### B. Mac main window

Role:

- secondary review and history surface

Posture:

- operational ledger
- trust and recovery surface

Frequency:

- intermittent
- opened when the user needs history, file review, filtering, or diagnosis

Default job:

- show what happened today
- show what was handled, ignored, filtered, saved, or failed
- let users inspect history, trust state, and system behavior

Allowed density:

- high, if alignment and scanning remain strong

Must feel like:

- ledger
- history
- evidence

Must not feel like:

- the main daily control center
- a generic admin workspace

### C. Android relay surface

Role:

- ambient status and first-run enablement

Posture:

- guided utility

Frequency:

- moderate

Default job:

- confirm whether relay is alive
- guide pairing and permissions
- reassure the user when things are working

Allowed density:

- low to medium

Must not become:

- a notification archive
- a mirrored Mac control surface

### D. Android file surface

Role:

- lightweight send and receive surface

Posture:

- task-focused utility

Default job:

- send files to Mac
- receive files from Mac
- show recent file delivery evidence

Allowed density:

- medium

### E. Android devices and reliability surfaces

Role:

- support and recovery surfaces

Posture:

- guided setup / recovery

Frequency:

- low

Default job:

- select or forget a Mac
- confirm permissions and battery settings

These surfaces must not visually dominate the product.

## 4. Flow And State Rules

### Primary default path

1. Android event reaches Mac.
2. Mac menu bar shows the next ready action.
3. User resolves it at the edge whenever possible.
4. If needed, the event remains visible in the Mac ledger.

### Pairing path

1. Android discovers or targets a Mac.
2. User confirms trust.
3. Android returns to quiet status mode.
4. Mac only surfaces pairing when it requires action.

### File path

1. User sends from Android or receives from Mac.
2. The handoff shows immediate transfer state.
3. Completion becomes a ledgered record on Mac.

### Recovery path

1. Failure or unreachable state appears on the smallest responsible surface.
2. Recovery should begin on the same surface when possible.
3. Deep diagnosis belongs in the Mac review surface, not the default action surface.

## 5. Information Density Rules

### Mac menu bar

- Show only the newest and most actionable items.
- Keep rows compact and scannable.
- Prefer semantic ordering: urgent action, active transfer, pairing request, quiet state.
- Do not expose full history here.

### Mac main window

- High density is allowed.
- Density must come from row rhythm, stable alignment, and semantic contrast.
- History should be legible at a glance before any panel detail opens.

### Android relay surface

- Prefer one strong connection state, one or two next actions, and compact reliability cues.
- Do not stack large explanatory sections unless the user is blocked.

### Android file surface

- The primary action is file transfer.
- Secondary history may appear, but it should stay subordinate to the send/receive task.

## 6. Component Semantics

### Ledger rows

Use for:

- event history
- file history
- action outcomes
- filtered or ignored records

Meaning:

- one row = one completed or pending relay event

### Action rows

Use for:

- current menu bar items
- immediate event handling

Meaning:

- one row = one next obvious action

### Status pills / badges

Use for:

- outcome state
- urgency
- type signal

Meaning:

- semantic, not decorative

### Sidebars and grouped navigation

Use for:

- separating action/history views from system/recovery views

Meaning:

- category logic, not feature sprawl

### Cards

Allowed for:

- bounded Android support blocks
- short setup or recovery modules
- compact repeated objects when the surface is not ledger-first

Not allowed for:

- defaulting the Mac main surface into a card grid
- turning the menu bar into stacked promo blocks

## 7. Design Language Constraints

Keywords:

- edge
- relay
- ready
- quiet
- semantic
- exact
- trustworthy

Anti-keywords:

- dashboard shell
- phone mirror
- card-heavy control center
- generic dark SaaS
- decorative command bunker

Typography stance:

- authored display voice where the product needs identity
- monospace for metadata, timestamps, source labels, and technical evidence
- display typography should create product memory, not just label sections

Color stance:

- dark neutral base
- semantic accents only
- accents should identify event meaning, not act as ambient decoration

Spatial stance:

- stable row rhythm
- thin dividers
- low-drama spacing
- compact but breathable alignment
- stronger action hierarchy on edge surfaces than on review surfaces

Motion stance:

- restrained
- clipped
- confirmation-oriented

## 8. Reference Status

### Directional claim

- [relay-direction-board-v2.html](/Users/vainve/android-mac-notify/design-previews/relay-direction-board-v2.html)

Status:

- **surface-claim specimen**

Controls:

- main surface emphasis
- Mac vs Android hierarchy
- density posture by surface
- remembered move for the product

### Current visual authority

- [android-mac-notify-frontend-only-v1.html](/Users/vainve/android-mac-notify/design-previews/android-mac-notify-frontend-only-v1.html)

Status:

- **language master specimen**

Controls:

- micro-grammar of menu bar actions
- typographic attitude
- action hierarchy
- honesty of connection-state copy
- Android native-screen feel
- the authored edge-tool quality that later formalization must preserve

### Current landing specimen

- [android-mac-notify-extracted-specimen-v2.html](/Users/vainve/android-mac-notify/design-previews/android-mac-notify-extracted-specimen-v2.html)

Status:

- **implementation-target specimen**

Controls:

- how the approved language master should tighten into a product-facing specimen
- what is allowed to become more implementation-aware without flattening the language
- how Mac ledger, Mac menu bar, and Android support surfaces relate in one coherent artifact

### Non-controlling comparative artifact

- [android-mac-notify-converged-specimen-v1.html](/Users/vainve/android-mac-notify/design-previews/android-mac-notify-converged-specimen-v1.html)

Status:

- **extraction comparison artifact**

Use:

- to show what gets lost when formalization becomes overly smoothing

## 9. Current Artifact Judgment

### Keep

- [StatusMenuView.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/Views/StatusMenuView.swift): the menu bar already acts like a compact action surface instead of a full micro-app.
- [RelayMacTheme.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/Views/RelayMacTheme.swift): dark semantic base is directionally correct.
- [ShareDeliveryScreen.kt](/Users/vainve/android-mac-notify/android/app/src/main/java/com/vainve/androidmacnotify/ui/pairing/ShareDeliveryScreen.kt): file delivery is already treated as a focused task surface rather than a full file manager.
- [ConnectionSections.kt](/Users/vainve/android-mac-notify/android/app/src/main/java/com/vainve/androidmacnotify/ui/pairing/ConnectionSections.kt): the relay state is already framed around readiness and connection.

### Change

- [MainWindowView.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/Views/MainWindowView.swift): the main window should become more explicitly history-first and less like equal-weight feature navigation.
- [AndroidMacNotifyApp.kt](/Users/vainve/android-mac-notify/android/app/src/main/java/com/vainve/androidmacnotify/ui/AndroidMacNotifyApp.kt): Android navigation should continue to feel like support surfaces around relay, not three equally loud product centers.
- Mac main-window grouping should move closer to `动作 / 系统` logic, even if implementation modules remain separate under the hood.
- The Mac menu bar should regain harder primary-vs-secondary action hierarchy instead of flattening all actions into similarly quiet pills.
- Connection-state copy on the edge surface should be more truthful and operational, not replaced by less useful aggregate counts.

### Remove

- any assumption that the Mac main window is the product's daily primary battleground
- any drift toward full symmetric "manage everything everywhere" UX
- any generic card-grid treatment for the Mac review surface

## 10. Allowed And Forbidden Divergence

### Allowed divergence during implementation

- adapting control sizes to native platform norms
- adjusting spacing so real data does not collide or truncate badly
- adding accessibility and keyboard affordances
- introducing platform-specific recovery states the specimen did not show
- simplifying non-signature micro-details when they do not alter surface hierarchy or language meaning

### Forbidden divergence during implementation

- moving the primary product moment away from the Mac menu bar
- equalizing Android and Mac into two equally central control surfaces
- replacing ledger rows with card-grid or dashboard modules on Mac
- flattening primary vs secondary edge-surface actions into one neutral button tier
- swapping honest operational state copy for decorative or aggregate summary copy
- treating current code modules as if they were automatically the product information architecture

### Add

- stronger ledger-row grammar in the Mac main window
- clearer event-type grouping and filtering on the Mac review surface
- stronger urgency ordering in the menu bar
- tighter Android separation between default status, file handoff, and recovery
- a more authored `display + mono` visual voice where it strengthens recognition without damaging trust
- more native-feeling Android screen grammar instead of abstract concept cards

## 10. Governance Checks

Before approving new work, ask:

1. Did the Mac edge surface stay primary?
2. Did the main window become history and evidence instead of a generic control center?
3. Did Android stay light?
4. Did density follow scene logic?
5. Did semantic colors stay semantic?
6. Did any module name quietly become product authority?
7. Did implementation convenience flatten the chosen direction?

## 11. Implementation Direction

Safe translation order:

1. Strengthen the Mac menu bar grammar first.
2. Rework the Mac main window into a clearer ledger surface.
3. Tighten Android surface hierarchy around relay, file handoff, and support.
4. Only then broaden settings, rules, diagnostics, or other low-frequency surfaces.

Protected non-goals:

- do not turn the product into a dashboard-first workspace
- do not expand Android into a mirrored command center
- do not let low-frequency admin surfaces dominate the mental model
