# Android Mac Notify File Surface Implementation Map

This note maps the current `文件` page semantics to the real Mac implementation state.

It answers one question:

> Is this a wording / layout problem, a UI exposure problem, or a missing capability?

It is downstream of:

- [android-mac-notify-file-surface-functional-rules.md](/Users/vainve/android-mac-notify/design-system/projects/android-mac-notify-file-surface-functional-rules.md)
- [mac-review-surfaces-extension-v2.html](/Users/vainve/android-mac-notify/design-previews/mac-review-surfaces-extension-v2.html)

## 1. Already Implemented In Code

These are not speculative. They already exist.

### A. Send files to Android from any local directory

Status: **implemented**

- Mac uses a file picker, not a fixed source folder.
- Multiple file selection is supported.

Code:

- [AppState.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppState.swift:106)
- [AppState.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppState.swift:118)

Meaning for UI:

- the large folder entry can safely map to `chooseOutboundFilesForAndroid()`
- wording must not imply a fixed send folder

### B. Android-to-Mac save directory is customizable

Status: **implemented**

- choose custom directory
- persist chosen directory
- reset to default
- reveal current directory in Finder

Code:

- [AppState.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppState.swift:87)
- [AppState.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppState.swift:97)
- [AppState.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppState.swift:101)
- [AppSharedFileCommandController.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppSharedFileCommandController.swift:17)
- [AppSharedFileCommandController.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppSharedFileCommandController.swift:42)
- [AppSharedFileCommandController.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppSharedFileCommandController.swift:52)

Meaning for UI:

- `更改目录` is real
- `打开目录` is real
- `恢复默认` is real
- `默认 / 自定义` is a presentation-layer decision, not a backend blocker

### C. Visible outbound queue

Status: **implemented**

- selected files enter a real in-memory outbox
- current pending files are available to the UI

Code:

- [AppState.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppState.swift:23)
- [AppState.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppState.swift:127)
- [LocalServer.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/Services/LocalServer.swift:64)
- [OutboundFileStore.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/Services/OutboundFileStore.swift:17)

Meaning for UI:

- the `等待手机接收` list is already a real queue
- a duplicate `查看待发送队列` action is unnecessary in the same page

### D. Inbound history from Android

Status: **implemented**

- Android-delivered files already group into visible delivery history
- rows can already reveal files in Finder
- rows can already copy saved paths

Code:

- [AppStateDisplayProjection.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppStateDisplayProjection.swift:39)
- [MainWindowView.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/Views/MainWindowView.swift:782)
- [SharedFileDeliveryViews.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/Views/SharedFileDeliveryViews.swift:8)
- [AppSharedFileCommandController.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppSharedFileCommandController.swift:59)
- [AppSharedFileCommandController.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppSharedFileCommandController.swift:74)

Meaning for UI:

- inbound history is already actionable
- this is not just a placeholder concept

## 2. Implemented, But Not Properly Surfaced In The File Page

These are real capabilities, but the current main file page does not express them well enough.

### A. Change save directory

Status: **implemented but hidden in Settings / not primary enough in file page**

Current surface:

- available in settings
- not clearly exposed in the main file surface

Code:

- [SettingsSections.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/Views/SettingsSections.swift:54)

Needed:

- expose `更改目录` directly in the file page

### B. Reset to default save directory

Status: **implemented but not exposed in file page**

Current surface:

- only visible in settings

Needed:

- only show `恢复默认` when the directory is customized
- do not show it when already on default

### C. Default/custom state labeling

Status: **data available, label logic not yet fully surfaced**

Current source of truth:

- `sharedFileSaveDirectoryURL == nil` means default
- non-nil means custom

Code:

- [AppStateDisplayProjection.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppStateDisplayProjection.swift:67)
- [MainWindowView.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/Views/MainWindowView.swift:828)

Needed:

- `默认` badge when nil
- `自定义` badge when non-nil
- `恢复默认` only in customized state

## 3. Partially Implemented Or Not Yet Represented As Full Product States

These are the places where product semantics are ahead of current implementation.

### A. Outbound state model beyond `待接收`

Current real behavior:

- pending files are visible
- once Android acknowledges delivery, the file is removed from the outbox
- feedback message says the phone received the file

Code:

- [LocalOutboxHandler.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/Services/LocalOutboxHandler.swift:80)
- [OutboundFileStore.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/Services/OutboundFileStore.swift:68)
- [AppState.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppState.swift:136)

What is missing:

- no durable `已送达手机` row in the file page
- no explicit `手机接收中` state
- no visible failure row for outbound files

Conclusion:

- this is not just a wording issue
- this needs additional event/state design if we want richer outbound lifecycle in the file page

### B. Outbound queue item removal or cancellation

Current status: **not exposed and likely not implemented as a single-item action**

What exists:

- the whole outbox can be cleared indirectly during reset flows
- individual pending record removal was not found in current user-facing Mac actions

Conclusion:

- if we want a remove-one-file action in the queue, this is a capability gap, not just a style gap

### C. Outbound retry

Current status: **not implemented as a user-facing flow**

The system has retryability concepts in HTTP/file transfer errors, but not a clear Mac file-page retry action for outbound queue items.

Conclusion:

- treat retry as later-stage functionality, not something the current page should pretend already exists

## 4. UI-Only Changes We Can Safely Make

These can be implemented without changing product behavior:

1. turn the send area into a large folder-entry surface
2. rename the send action to something closer to `选择文件发送`
3. split send entry from receive save directory visually
4. expose `更改目录`
5. expose `打开目录`
6. show `默认 / 自定义`
7. reveal `恢复默认` only in customized state
8. remove duplicate queue actions when the queue is already visible

## 5. Changes That Need Real Capability Work

These should not be faked in UI first:

1. per-row outbound removal
2. durable outbound `已送达手机` history
3. visible outbound `接收中` lifecycle
4. outbound failure and retry actions

## 6. Practical Implementation Order

### Safe now

1. update file-page wording and action labels
2. expose `更改目录`
3. expose `恢复默认` conditionally
4. keep visible queue as the only queue concept on the page

### Later, if we want a richer file relay product

1. define outbound lifecycle states
2. decide whether outbound delivery should leave history
3. add per-row management actions

## 7. Decision Summary

Right now:

- the product already supports custom save directory
- the product already supports sending files from any directory
- the visible `等待手机接收` list already is the queue

So the main near-term work is:

**surface clarification, not major backend invention**

The exceptions are outbound lifecycle richness and queue-item management, which are real capability additions if we choose to pursue them.
