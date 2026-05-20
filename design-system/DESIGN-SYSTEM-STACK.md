# Design System Stack

## 1. Start Here

Read the stack in this order:

1. universal blueprint: how the system decides
2. skill runtime: how work is routed
3. optional upstream lanes: creative core and evidence, when needed; these are not additional core layers
4. project planning packet: what this product is and is not
5. project rule packet: how this product should look and behave
6. implementation: what actually ships

If you skip straight to rules or code, the system usually becomes noisy or contradictory.

## 2. The Five Layers

There are five layers in the current stack.
They are connected, but they must not be merged.

```mermaid
flowchart TD
    A["Universal Blueprint<br/>How the system decides"] --> B["Skill Runtime<br/>How the system routes work"]
    B --> C["Project Planning Packet<br/>What this product is and is not"]
    B -. identity-led products .-> S["Creative Core Brief<br/>Optional upstream lane"]
    S --> C
    B -. evidence loop .-> V["Product Evidence<br/>Cross-cutting lane"]
    V -. informs .-> C
    V -. informs .-> D
    C --> D["Project Rule Packet<br/>How this product should look and behave"]
    D --> E["Implementation<br/>Code, screens, and interactions"]

    C -. promotes or rejects .-> F["Language Artifacts<br/>direction / master / comparison"]
    F -. controls .-> D
    Q["Perceptual Quality Review<br/>Optional craft lane"] -. reviews .-> D
    E -. feasibility or quality feedback .-> D
    E -. upstream contradiction only .-> B
```

## 3. Layer Meanings

### Layer 1: Universal Blueprint

Defines:

- decision order
- authority boundaries
- artifact types
- risk guards
- routing logic

Current file:

- [PRODUCT-DESIGN-SYSTEM-V4.md](/Users/vainve/android-mac-notify/design-system/PRODUCT-DESIGN-SYSTEM-V4.md)

### Layer 2: Skill Runtime

Defines:

- who owns each stage
- which artifact should come next
- when work must route back upstream
- when optional lanes should activate

It should not contain project-specific UI decisions.

### Layer 3: Project Planning Packet

Defines:

- product role
- user jobs
- primary surface
- support surfaces
- attention model
- success criteria
- non-goals

This is the planning authority.
It comes before visual authority.

### Layer 4: Project Rule Packet

Defines:

- approved surface hierarchy
- design language constraints
- density permissions
- component semantics
- allowed and forbidden divergence in implementation

It must be downstream of:

- a planning packet
- a promoted language authority

### Layer 5: Implementation

Defines:

- code
- platform adaptation
- interaction details
- accessible and maintainable behavior

It may not redefine:

- product role
- primary surface
- language master
- density posture

## 4. Optional Lanes

These are not always active, and they are not additional core layers, but they must be visible in the stack.

### Creative Core Lane

Use for identity-led, expressive, or creatively opinionated products before planning is finalized.

Owns:

- worldview
- relationship model
- emotional contract
- aesthetic position
- non-negotiable

### Evidence Lane

Use when the next product or design decision needs validation rather than more assertion.

Owns:

- evidence plans
- confidence updates
- decision-changing signals

It informs planning, direction, or rule work, but it does not replace them.

### Perceptual Quality Review Lane

Use when the direction is right but the executed craft still feels wrong.

Owns:

- craft-level quality judgment
- refinement feedback on rhythm, motion, spacing, typography, and finish

This lane may be implemented by a skill such as `impeccable`.

It may reject rough execution.
It may not rewrite product role, primary surface, or language authority.

## 5. Language Artifacts Sit Between Planning And Rules

Visual artifacts are not a substitute for planning.
They are interpreted through planning.

Use these labels:

- `inspiration`
- `direction artifact`
- `candidate language master`
- `language master specimen`
- `extraction comparison artifact`
- `implementation target`

Comparative language work belongs to `design-language-lab`.
Single assertive mother specimens belong to `frontend-design`.

## 6. What To Change Depending On The Problem

If the problem is:

### "The method is weak or contradictory"

Change:

- the universal blueprint

### "The system keeps using the wrong owner"

Change:

- the skill runtime

### "We do not know the product's stance yet"

Change:

- the creative core lane

### "We are arguing without enough signal"

Change:

- the evidence lane

### "We still have not decided what this product should be"

Change:

- the project planning packet

### "We know the product, but the design keeps drifting"

Change:

- the project rule packet

### "The approved design is right, but the shipped UI is wrong"

Change:

- the implementation

### "The direction is right, but the feel is still off"

Change:

- the perceptual quality review lane

## 7. Practical Rule

Before editing anything, ask:

1. is this a blueprint problem
2. is this a routing problem
3. is this a creative-core problem
4. is this an evidence problem
5. is this a planning problem
6. is this a rule-packet problem
7. is this an implementation problem

If this is answered clearly, most design confusion disappears fast.
