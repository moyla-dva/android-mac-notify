# Android Mac Notify Mac Settings Implementation Contract

## Purpose

This contract exists to prevent the approved settings specimen from being treated as a loose reference during implementation.

It defines what the macOS settings surface must preserve and what implementation may translate without redesigning.

## Controlling Authority

- **Implementation authority artifact**:
  [/Users/vainve/android-mac-notify/design-previews/mac-complete-surfaces-v1.html](/Users/vainve/android-mac-notify/design-previews/mac-complete-surfaces-v1.html)

- **Surface scope**:
  the `Mac 端 · 设置` surface inside that artifact

## Surface Model That May Not Change

The settings surface is:

- a **quiet preference surface**
- a **single-page overview**
- a **stable-preferences surface**
- a **two-group preference summary**

The settings surface is not:

- a tabbed settings app
- a pane-switching control center
- a review ledger
- a runtime status surface
- a duplicate file-management surface

## Non-Redesignable Structural Decisions

Implementation may not change these:

1. **Settings is a plain overview, not a sidebar-driven pane model**
   - the right side is the page
   - implementation must not simulate tab switching or anchor-only navigation when the page remains short

2. **Right side is a single overview page**
   - it shows all stable-preference groups in one continuous flow
   - it is not a one-pane-per-section settings model

3. **The preference groups remain grouped as follows**
   - `历史与隐私`
   - `高级`

4. **The preference rows remain grouped as follows**
   - `历史保留策略`
   - `接力服务`
   - `配对与重置`

5. **File directory management belongs to the file surface**
   - changing/opening/resetting the receive directory remains owned by the file page
   - settings may not duplicate that full control set as a peer surface

6. **`接力服务` remains one grouped preference area**
   - `Host / Port / low-frequency recovery control` belong to the same group
   - they must not be exploded into unrelated pseudo-status rows

## Non-Redesignable Language Decisions

Implementation may not:

- reinterpret the settings page as a ledger/review surface
- borrow main-window event-row grammar as the dominant settings grammar
- increase headline or row emphasis until the page feels like a content-reading surface
- convert preference values into runtime-status theater
- add explanatory blocks that compete with the preference groups
- keep “not here” guidance as visible user-facing chrome when structure already makes the boundary clear

## Allowed Translation Work

Implementation may decide:

- SwiftUI layout composition
- native control selection
- exact binding strategy
- field composition inside an approved preference group
- native spacing adjustments needed for legibility
- inline action wiring
- accessibility and keyboard behavior

## Forbidden Translation Moves

Implementation may not:

- turn anchors into tabs
- turn overview groups into isolated panes
- split one approved group into multiple pseudo-features for component reuse
- reintroduce file-directory controls as a full peer group in settings
- replace the approved surface model with "more native", "more platform-like", or "safer" alternatives without routing back upstream

## Review Questions Before Accepting Implementation

1. Does the settings surface still read as one overview page?
2. Does the page feel quieter than the main window?
3. Is file-directory management clearly owned by the file page instead of duplicated here?
4. Is `接力服务` still one grouped preference block?
5. Did any main-window ledger grammar leak back into settings?
6. Did implementation convenience introduce a new structure model?

If any answer is "no", the implementation has drifted and must be corrected before acceptance.
