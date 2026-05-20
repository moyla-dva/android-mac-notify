# Android Mac Notify MLP Boundary

This note defines the **minimum lovable product** boundary for the current project.

It is not a UI spec.
It is not a full roadmap.
It exists to keep the product from becoming broader than its real value.

## 1. Core Product Claim

Android Mac Notify is worth building if it makes short-lived but important Android-side information feel **immediately usable on Mac**.

The product does **not** win by becoming a complete desktop control console.
It wins by making cross-device relay feel:

- fast
- quiet
- trustworthy
- recoverable

## 2. Must-Have Value

If these are not good, the product does not justify itself.

### A. Verification-code relay

Android receives a code.
Mac makes that code immediately usable.

Minimum success:

- the code arrives reliably
- the user can copy or use it immediately
- the action feels faster than checking the phone

### B. Link relay

Android receives a useful link.
Mac makes that link immediately openable.

Minimum success:

- the link arrives reliably
- the source context is still understandable
- opening it on Mac feels easier than continuing on the phone

### C. Minimum file relay

The product must support lightweight bidirectional file handoff:

- `Mac -> Android`
- `Android -> Mac`

Minimum success:

- the user can send a file from Mac without friction
- the user can find where Android-sent files landed on Mac
- the file path and result are trustworthy

### D. Basic trust state

The user must be able to answer:

- is the relay connected?
- did the last important thing arrive?
- if not, is the product currently usable?

Without this, the product becomes magic when it works and confusing when it fails.

## 3. Primary Surface Strategy

### Menu bar

Primary surface.

Use it for:

- immediate actions
- newest actionable relay events
- short-lived handoff state

Do not use it for:

- full history
- full settings
- heavy diagnostics

### Main window

Secondary review and trust surface.

Use it for:

- light history
- file relay review
- basic connection confidence
- recovery context

Do not turn it into:

- a daily command center
- a permanent dashboard
- a page-heavy admin shell

### Settings

Low-frequency preference surface.

Use it for:

- history/privacy retention
- storage preferences
- advanced service configuration

Do not use it for:

- live pairing triage
- operational review
- event handling

## 4. Must-Have Product Structure

For the current MLP stage, the Mac product only needs to feel solid in these areas:

1. `menu bar` immediate relay
2. `history` as a light review surface
3. `files` as a first-class relay surface
4. `basic connection/device confidence`
5. `minimal settings`

This means the product may keep more structure internally, but these are the only areas that must feel product-complete.

## 5. Can Be Delayed

These may be useful later, but they are not required to prove the product:

- dedicated first-class `验证码` page
- dedicated first-class `链接` page
- dense rules surface
- heavy diagnostics surface
- detailed queue management
- complete file lifecycle model
- elaborate device management
- failure/retry workflows beyond the minimum necessary recovery signal
- control-center style settings hierarchy

These features often increase completeness faster than they increase value.

## 6. What The Product Must Not Become

The project should not drift into:

- a generic desktop dashboard
- a full notification archive
- a file manager
- a system-control console
- a page-heavy settings product

If a feature mainly improves “product completeness” but not “relay usefulness,” it should be treated as suspect.

## 7. MLP Success Test

The product is succeeding at the MLP stage if a user can honestly say:

- I no longer need to check my phone for codes as often.
- Links that matter are easier to continue on Mac.
- Small file handoffs feel natural.
- When something goes wrong, I can tell what happened quickly.
- Most of the time, I do not need to open the main window.

If users must frequently open the main window to make the product usable, the main surface strategy is probably wrong.

## 8. Current Design Implication

For the current stage:

- `history` should stay, but remain light
- `files` should stay first-class
- `menu bar` should remain the product battleground
- `settings` should stay small
- deeper system pages may exist, but should not visually or structurally dominate the product

## 9. Decision Rule

Before adding a new feature, ask:

> Does this make relay materially better, or does it mainly make the product feel more complete?

If the answer is mostly “more complete,” delay it unless it directly improves trust, recovery, or handoff speed.
