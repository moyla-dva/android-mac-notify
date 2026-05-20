# Product Design System v4

## 1. How To Use This File

This file defines the universal method only.

It is:

- not a project packet
- not a component library
- not a template for one product's UI

Read it in this order:

1. core rule
2. system objects
3. decision authority
4. authority gate
5. routing logic

If a project-specific fact appears to be changing this file, stop.
That fact probably belongs in a planning packet or rule packet instead.

## 2. Core Rule

Do not start by making a screen.
Do not start by admiring a reference.
Do not start by reading the current code structure as product truth.

Start by answering:

1. what product is being built
2. what role it should play
3. where its highest-value moment should happen
4. what the user's attention model can support
5. only then, what artifact should carry the design authority

## 3. System Objects

Keep these objects separate.

### Universal method

Owns:

- decision order
- authority boundaries
- routing rules
- artifact types
- risk guards

### Project planning packet

Owns:

- product role
- user jobs
- primary and secondary surfaces
- attention model
- success criteria
- non-goals

### Language artifacts

Own:

- direction claims
- visual grammar
- density expression
- action hierarchy
- candidate or confirmed language authority

### Perceptual quality review

Owns:

- whether a direction-consistent artifact is executed with enough craft to carry authority
- craft-level judgments about rhythm, motion, typography, spacing, finish, and feel

This lane may be implemented by a craft-review skill such as `impeccable`.

It may reject rough execution.
It may not rewrite product role, creative core, surface strategy, or language authority.

### Project rule packet

Owns:

- project-specific surface rules
- component semantics
- density permissions
- keep / change / remove / add decisions
- allowed and forbidden divergence during implementation

### Implementation

Owns:

- code
- platform adaptation
- accessibility details
- state handling
- technical quality

Implementation does not own product posture, primary surface, language, or density.

## 4. Decision Authority

When layers disagree, this order wins:

1. product role
2. user job
3. success criteria and non-goals
4. creative core, when present
5. product posture
6. surface strategy
7. language authority
8. density posture
9. structure rules
10. component semantics
11. frontend craft
12. perceptual quality review
13. implementation convenience

Implementation may challenge feasibility.
It may not rewrite design authority.

## 5. Authority Gate

Before a direction board, HTML specimen, or rule packet can become authoritative, the project needs a minimum planning packet.

That packet must define:

- what this product is
- who it is for
- the main user job
- the primary surface
- the support surfaces
- the attention model
- success criteria
- explicit non-goals

Without this packet:

- HTML may be visually strong but strategically wrong
- downstream layers start inventing product logic
- implementation pressure can quietly become product direction

If the product is identity-led, expressive, or creatively opinionated, a creative-core brief is also required before language authority is promoted.

That brief defines:

- worldview
- relationship model
- emotional contract
- aesthetic position
- non-negotiable

Every design artifact must be labeled before it can influence later work.

### Inspiration

Use when:

- the artifact only contributes mood or fragments

Cannot decide:

- product posture
- surface strategy
- language authority

### Direction artifact

Use when:

- the artifact proposes a product claim or surface claim

Can decide:

- candidate hierarchy between surfaces
- candidate posture expression

Cannot decide alone:

- final language authority

### Candidate language master

Use when:

- the artifact already expresses product grammar strongly enough that later work would mostly be extraction and extension

Must be checked against the planning packet before promotion.

### Language master specimen

Use when:

- the artifact is approved as controlling visual authority for the project

Once promoted, downstream layers must preserve:

- surface hierarchy
- density expression
- action hierarchy
- component grammar
- key semantic color roles

### Extraction comparison artifact

Use when:

- the artifact exists mainly to show what gets lost when the system over-formalizes

### Rule packet

Use when:

- the project needs durable design rules after the language authority is known

### Implementation target

Use when:

- the artifact is being used as the current landing reference for code changes

### Reference Height Check

Before promoting any HTML, screenshot, or reference, score its height.

Check whether it already defines:

1. product posture
2. primary surface
3. information density logic
4. component grammar
5. action hierarchy

Interpretation:

- `0-1` = inspiration
- `2-3` = direction artifact
- `4-5` = candidate language master

Promotion to confirmed language master is allowed only when the artifact also matches the planning packet.

## 6. Routing Logic

### Route to product-soul first when:

- the product is identity-led, expressive, or creatively opinionated
- the worldview or emotional contract would change which design moves are legitimate
- multiple functional directions remain equally plausible because the stance is still missing

### Route to product-evidence when:

- evidence is too weak for a high-risk direction choice
- the team is arguing from taste or assumption
- the next decision depends more on user behavior than on concept quality

### Route to product planning work first when:

- the product role is still vague
- the primary surface is not agreed
- success criteria are unclear

### Route to product-design-thinking when:

- posture, surface, or density need judgment
- the team is solving the wrong layer
- an input artifact's height is unclear

### Route to design-language-lab when:

- the next uncertainty should be resolved by comparing multiple language options

### Route to frontend-design when:

- posture is known
- the next artifact should be one assertive specimen
- a candidate language master needs to be authored or strengthened

### Route to product-and-design-direction when:

- a language authority already exists
- the work should now become durable rules

### Route to engineering-execution when:

- planning is done
- rule packet is approved
- implementation is the only meaningful uncertainty left

## 7. Risk Guards

### Risk A: Premature visual authority

Failure mode:

- a beautiful HTML becomes design truth before the product is planned

Guard:

- no planning packet, no authority promotion

### Risk B: Planning vacuum

Failure mode:

- every later layer improvises product logic

Guard:

- require a minimum planning packet before direction work becomes controlling

### Risk C: Formalization smoothing

Failure mode:

- rule extraction turns a sharp mother artifact into generic, safer language

Guard:

- `product-and-design-direction` may extract, name, constrain, and sequence
- it may not rebalance the surface hierarchy, soften the action hierarchy, or genericize the component grammar

### Risk D: Implementation override

Failure mode:

- code structure quietly becomes product structure

Guard:

- implementation feedback is valid only as feasibility or quality feedback
- if implementation pressure would change posture, surface, language, or density, route back upstream

### Risk E: Project leakage into the universal method

Failure mode:

- one product's successful pattern becomes fake universal truth

Guard:

- universal documents describe how to decide
- project packets describe what was decided

### Risk F: Routing overhead

Failure mode:

- a local change is pushed through the full upstream process even though the authority chain is already settled

Guard:

- when a confirmed language master already exists and the change does not alter surface hierarchy, creative-core constraints, density posture, or component semantics, take the fast path
- fast-path work may route directly to frontend craft or implementation when the scope is local to one component, one localized state, or one clearly bounded polish task
- if the change would reopen authority questions, it is not a fast-path change

## 8. Handoff Boundary

Every downstream handoff must state:

- what is already decided
- what is still open
- what the next layer may decide
- what the next layer may not change

If those four fields are missing, the handoff is incomplete.
Use fixed stage-specific templates rather than freeform prose whenever possible.
See [HANDOFF-TEMPLATES.md](/Users/vainve/android-mac-notify/design-system/HANDOFF-TEMPLATES.md).

## 9. Practical Review Questions

Before moving forward, ask:

1. do we have a planning packet
2. does this product need a creative-core brief before structure
3. what artifact type is controlling this project right now
4. is the current artifact only inspirational, directional, or authoritative
5. is the next step comparative exploration, a single specimen, a rule packet, or implementation
6. is this a fast-path local change or an authority-level change
7. is any downstream layer silently redesigning instead of extending
8. is the direction right but the perceptual quality still not there

If these questions are answered clearly, the system stays coherent.
