# Android Mac Notify File Surface Functional Rules

This is a project-specific functional rule note for the Mac file surface.

It does not replace the planning packet or the main rule packet.
It only locks the functional boundary of the `文件` page so later UI work and implementation do not drift.

## 1. Core Judgment

The `文件` page is a **bidirectional file relay surface** viewed from the Mac side.

It is not:

- a general file manager
- a folder-sync product
- a storage settings center
- a second independent queue system

It should help the user understand and operate two relay paths:

1. `Mac -> Android`
2. `Android -> Mac`

## 2. Current Product Truths Confirmed In Code

These behaviors already exist and should be treated as current truth:

- `Mac -> Android` file sending uses a file picker, not a fixed source folder.
  - See [AppState.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppState.swift:107)
- Multiple file selection is supported for outbound sending.
  - See [AppState.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppState.swift:111)
- The Android-to-Mac save directory is customizable.
  - See [AppState.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppState.swift:88)
  - See [AppSharedFileCommandController.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppSharedFileCommandController.swift:17)
- There is also a restore-to-default behavior for the save directory.
  - See [AppState.swift](/Users/vainve/android-mac-notify/mac/app/Sources/AndroidMacNotifyMac/AppState.swift:97)

## 3. Surface Responsibilities

### A. Send entry (`Mac -> Android`)

This area exists to let the user choose files that should be handed to the phone.

It should communicate:

- this is a file-selection entry
- files may come from any local directory
- chosen files enter the pending outbound relay state

It should not imply:

- a fixed send source folder
- a persistent watched folder
- a separate queue page unless the queue becomes meaningfully more complex

### B. Receive save directory (`Android -> Mac`)

This area exists to show where Android-delivered files land on the Mac.

It should communicate:

- current directory path
- whether the current path is default or customized
- that the directory can be changed
- that the directory can be opened in Finder

It should not be visually confused with the send entry.

### C. Pending outbound queue (`Mac -> Android`)

This area is the visible queue of files that the phone has not yet taken.

For the current product stage, this visible list is the queue.

Therefore:

- do not add a separate `查看待发送队列` action on the same page
- do not introduce a second queue concept unless there are states not visible in this list

### D. Inbound history (`Android -> Mac`)

This area is the ledger of files that were already delivered from Android to Mac.

It exists for:

- confirmation
- recovery
- locating saved files later

It is not just a transport log. It must remain actionable.

## 4. Functional State Model

### Outbound (`Mac -> Android`)

Minimum user-facing states:

1. `待手机接收`
2. `手机接收中`
3. `已送达手机`
4. `失败` or `已取消`

Current UI may temporarily only show the first visible state, but later refinement should not invent different meanings for the same label.

`待手机接收` means:

- the file is already in the Mac outbox
- the phone has not completed retrieval yet

It does **not** mean:

- upload in progress
- phone has already acknowledged success

### Inbound (`Android -> Mac`)

Minimum user-facing states:

1. `接收中`
2. `已保存`
3. `失败`

If no inbound history exists, the empty state should still read like an empty ledger, not a feature card.

## 5. Required Information Per Record

### Outbound queue row

Each row should have at least:

- file name
- local parent directory or source context
- time
- size
- current relay state

### Inbound history row

Each row or batch row should have at least:

- file name or batch name
- save path
- time
- size or item count
- at least one follow-up action

## 6. Actions

### Required actions

- `选择文件发送`
- `更改目录`
- `打开目录`

### Recommended per-row actions later

- remove one outbound file
- retry failed outbound file
- open received file
- reveal received file in Finder
- copy received path

### Not needed now

- queue reordering
- folder sync
- automatic file routing by type
- complex bulk queue management

## 7. Keep / Change / Remove / Add

### Keep

- dual-direction file relay on one page
- visible outbound pending list
- visible inbound history area
- customizable Android-to-Mac save directory

### Change

- express save directory as customizable, not fixed
- express send entry as file picker based, not folder bound
- make default/custom directory status visible

### Remove

- duplicate queue actions on the same page when the queue is already visible
- any wording that makes the receive directory sound like the send source

### Add

- explicit `更改目录`
- later optional `恢复默认`
- richer delivery states when implementation catches up

## 8. Decision Rule

If a future UI proposal makes the user ask:

- “is this send or receive?”
- “is this folder required for sending?”
- “why is there both a queue button and a visible queue?”

then that proposal has failed the functional clarity test.

The `文件` page should make direction, state, and next action obvious without extra explanation.
