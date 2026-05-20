# Android Mac Notify Mac IA Restructure

This is a project-specific information architecture note for the Mac side.

It is not a UI spec.
It is not a visual redesign.
It only defines what should belong to:

- the Mac menu bar
- the Mac main window
- the Mac settings window

## 1. Core Judgment

The current Mac-side structural problem is not lack of pages.

The real problem is that:

- real-time relay state
- review/history surfaces
- stable preference settings

are partially mixed together.

The Mac product should separate them clearly.

## 2. Surface Roles

### A. Menu bar popover

Role:

- immediate action surface

Owns:

- newest actionable event
- pairing or relay interruption that needs attention now
- short-lived file handoff state when it matters right now

Does not own:

- full history
- durable rules
- stable preferences

### B. Main window

Role:

- review, trust, recovery, and evidence surface

Owns:

- history
- file relay review
- connection and device state
- relay rules
- diagnostics

Does not own:

- low-level preference editing as its main job

### C. Settings window

Role:

- stable preference and advanced configuration surface

Owns:

- history/privacy retention settings
- file storage preferences
- advanced host/port/service configuration
- destructive reset actions

Does not own:

- real-time pairing requests
- live relay triage
- operational review flows

## 3. Target Main Window Structure

At the full structure level, the Mac main window can be understood as:

1. `历史`
2. `文件`
3. `连接与设备`
4. `接力规则`
5. `诊断`

However, for the current **MLP stage**, the product should visually and structurally center only:

1. `历史`
2. `文件`
3. `连接与设备`

At this stage:

- `接力规则` should be reduced to a light behavioral snapshot inside `连接与设备`
- `诊断` should be reduced to a light recovery snapshot inside `连接与设备`

This keeps the product focused on relay usefulness rather than product completeness.

### 3.1 历史

Role:

- default review surface
- single source of truth for what happened

Contains:

- all relay history
- filtered views for verification codes and links

Rule:

- `验证码` and `链接` should no longer be treated as equal first-class structural surfaces
- they should become filters or scoped subviews inside `历史`

Reason:

- they are event types, not separate product jobs
- turning them into top-level IA increases navigation weight without adding product meaning

### 3.2 文件

Role:

- bidirectional file relay surface from the Mac point of view

Contains:

- send entry
- receive save directory
- pending outbound queue
- inbound file history

Reason:

- file relay has enough unique semantics to remain a first-class section

### 3.3 连接与设备

Role:

- trust and session surface

Contains:

- connection state
- paired device state
- trusted devices
- pending pairing requests
- receiver pause / active state

Reason:

- these pieces describe one operational domain
- splitting them across settings and status pages makes the product feel harder to read than it is

### 3.4 接力规则

Role:

- behavioral interpretation surface

Contains:

- routing logic
- interruption policy
- what becomes an edge action
- what becomes ledger-only

Reason:

- this is not generic settings
- this is product behavior review

MLP note:

- this does not need to survive as a first-class structural surface yet
- its most valuable current role is as a compact explanation block inside `连接与设备`

### 3.5 诊断

Role:

- recovery and debugging surface

Contains:

- recent failures
- relay service condition
- copyable summaries
- reset and investigation helpers that are operational rather than stable preference

MLP note:

- keep the recovery meaning
- reduce the standalone tool feeling
- a light recovery block inside `连接与设备` is enough for the current stage

## 4. Target Settings Window Structure

The settings window should be reduced to **three** stable groups:

1. `历史与隐私`
2. `文件与存储`
3. `高级`

### 4.1 历史与隐私

Owns:

- retention policy
- clear history

### 4.2 文件与存储

Owns:

- save directory preference
- change directory
- open directory
- restore default directory

Rule:

- the file page may expose the active directory and quick actions
- settings remains the stable preference home

### 4.3 高级

Owns:

- host
- port
- service lifecycle controls
- pairing token / QR payload
- reset pairing

Rule:

- advanced network and service configuration belongs here
- not in ordinary review surfaces unless needed for diagnosis

## 5. What Must Move

### Move out of Settings

- `配对请求`
- `到达后处理`

Why:

- they are not stable preferences
- they are either live operational state or behavioral explanation

### Move into Main Window

- pending pairing requests -> `连接与设备`
- connection health + trusted device state -> `连接与设备`
- behavior explanation -> light snapshot inside `连接与设备`

## 6. Keep / Change / Remove / Add

### Keep

- menu bar as primary action surface
- main window as review surface
- settings as separate window
- files as first-class main-window section

### Change

- reduce top-level main-window sections from event-type sprawl to job-based sections
- convert `验证码` and `链接` into history filters/subviews
- merge connection-related concerns into one section
- reduce settings to stable preference groups

### Remove

- real-time pairing requests from settings
- behavioral explanation sections from settings
- duplicated operational logic across status/settings/history

### Add

- `连接与设备` as a single trust/session page
- light behavior snapshot inside `连接与设备`
- light recovery snapshot inside `连接与设备`
- explicit distinction between operational review and stable settings
- history filtering model instead of separate event-type top-level pages

## 7. Decision Rules

When deciding whether a Mac-side concern belongs in main window or settings:

### Put it in Main Window if:

- it changes during live relay operation
- the user may need to inspect or act on it in context
- it explains trust, history, session state, or recovery

### Put it in Settings if:

- it is a stable preference
- it changes infrequently
- it configures long-lived behavior rather than current session state

## 8. Practical Next Step

Implementation should follow this order:

1. lock the new Mac IA
2. rename and regroup main-window sections
3. remove pairing-request and relay-overview content from settings
4. introduce `连接与设备`
5. convert `验证码` and `链接` into history filtering instead of primary IA
6. reduce `接力规则` and `诊断` into light support blocks rather than first-class product emphasis

## 9. Summary

The Mac structure should stop thinking in terms of:

- every event type gets a page
- settings can hold both live state and stable preference

It should instead think in terms of:

- action now
- review later
- configure rarely

That means:

- menu bar handles `now`
- main window handles `review`
- settings handles `preferences`
