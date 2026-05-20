# Android Mac Notify Product Planning Packet

This is the upstream planning packet for Android Mac Notify.

It exists before visual authority.
It does not define final UI grammar by itself.
It defines what the product is trying to be, which surfaces matter, and what later design artifacts must answer.

## 1. Product Role

Android Mac Notify is a quiet relay utility between an Android phone and a Mac.

Its purpose is not to mirror the phone.
Its purpose is to turn selected Android events into ready-to-use Mac actions with as little interruption as possible.

## 2. Main User Job

The user wants to keep living on the Mac while still benefiting from time-sensitive Android events such as:

- verification codes
- links
- lightweight file handoff
- small status confirmations

The product succeeds when those events are resolved on the Mac edge surface without forcing the user to context-switch into the phone.

## 3. Primary Users And Context

Primary user:

- a desktop-first user who keeps a phone nearby but does not want to operate through it during focused work

Typical context:

- active Mac work
- short-attention interruptions
- frequent need for immediate but tiny actions

This product is not designed around long mobile sessions or phone-first browsing behavior.

## 4. Surface Plan

### Primary surface

- Mac menu bar popover

Why:

- highest-value moments are short and interruptive
- the user should resolve them where attention already is

### Secondary surface

- Mac main window

Why:

- history, trust, recovery, and diagnosis need a durable review surface

### Support surfaces

- Android pairing
- Android file send / receive
- Android reliability and device management

Why:

- Android should support trust, setup, and handoff
- it should not become a symmetric control center

## 5. Attention Model

### Edge surface

- interruptible
- short-decision
- action-first

### Review surface

- sustained attention
- higher density allowed
- evidence and recovery oriented

### Android surfaces

- low cognitive load
- guided
- sparse unless the user is blocked

## 6. Success Criteria

The product is successful when:

1. users resolve most high-value Android events from the Mac edge surface
2. users rarely need to open the phone for codes or links
3. history on Mac is trustworthy enough for audit and recovery
4. pairing and file handoff stay easy on Android
5. the product feels quieter than a dashboard and more exact than a generic notifier

## 7. Non-Goals

This product is not trying to become:

- a two-end management console
- a phone-on-desktop mirror
- a generic dark admin app
- a full notification archive on Android
- a symmetrical product where Android and Mac are equally central

## 8. Operational Constraints

Downstream design must respect:

- platform-native expectations on macOS and Android
- background reliability limits on Android
- small edge-surface real estate on Mac menu bar
- the need for honest state communication during pairing, pause, failure, and recovery

## 9. Implications For Later Artifacts

Any HTML, direction board, or rule packet used downstream must preserve:

1. Mac edge-surface primacy
2. Mac ledger-style review surface
3. Android as guided support, not mirrored control
4. scene-based density instead of one-size-fits-all density
5. action hierarchy that favors immediate edge resolution

Any artifact that breaks those points may still be useful as inspiration, but it cannot be promoted to language authority.
