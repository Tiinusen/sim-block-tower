# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 05:20:44
  - Trace: [001-2-1-delivery-planning-discipline.decision.trace.md](001-2-1-delivery-planning-discipline.decision.trace.md)
  - Origin:
    - [relative](001-2-1-delivery-planning-discipline.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 12:43:47
  - Authors: Forge (ChatGPT)
  - Why: Preserve Sigma historical estimation warning and prevent unchecked work expansion
  - Summary: Early progress and feasibility stop controls
  - Status: ready/local

---

# Progress, estimate and feasibility stop controls

## Decision

- State: operative local delivery-control refinement, subject to Sigma review; no product rule or milestone acceptance change.
- Subject: Prevent a third long-running milestone attempt without early evidence that the planned scope is feasible.
- Decision: Retain the inherited acceptance obligations, but do not assume their old work decomposition or estimates are reliable. Sigma reports two previous executions of the original milestone plan, both exceeding 50 turns without completion; this is direct operator history, not independently audited past turn logs. The recent activation recovery was another observed warning. Use actual closed deliverables and remaining blockers, not artifact count or apparent busyness.
- Each active bounded Task carries a current estimate range, observable outcome, dependencies and next stop condition. Count actual assistant work turns separately from focused local iterations and operator-wait turns; no conversion ratio until measured. Multiple tool calls or artifact authorings in one turn are not separate completed tasks. For this post-roadmap continuation, one work turn and one bounded local diagnostic iteration consumed; earlier plan/setup turns are not erased from project history but no historical total is invented.
- Re-estimate immediately after first discriminating diagnostic, at a new dependency or scope change, or at the upper iteration estimate. After two attempted corrections without a demonstrable advance toward the same done criterion, stop the approach and review the source/assumption/architecture rather than extend it mechanically. A blocked or unestimable Task records the exact dependency, next discriminating step and disposition; do not silently reset its elapsed cost by renaming it. Carry actual failed attempts forward. Do not equate elapsed time with acceptance.
- For the current M1.2 workstream, the sum of the recorded planned local Task ranges is 6–15 focused iterations (transport 1–3, exchange 2–5, shared access 2–4, integration 1–3); the preceding Windows scope is conditionally 2–5 local iterations. These are arithmetic initial planning ranges, not independently proven forecast, calendar duration or turn promise; target execution, multi-client needs, acceptance and unavailable primitives may expand them. Initial work-turn review trigger: review at eight actual assistant work turns since this checkpoint (or earlier at any Task stop trigger), and at fifteen require explicit milestone feasibility disposition before further work on the same broad approach. These are technical management thresholds chosen by Forge, not acceptance deadlines. No waiting to 40/50 turns to notice poor progress. Independent work may continue with explicit scope without claiming the blocked gate closed.
- Before a substantive implementation, qualify the actual controlling source and prior evidence, discriminating test where uncertainty matters, integration boundary and acceptance witness. Do not retest established scopes unless inputs or a decision-relevant question changed. Freeze v9/v10 launch path unless a concrete defect requires alteration. Plan future slices when their prerequisite outcome actually supplies sufficient knowledge.
- At each material result report initial/current estimate, actual consumption, done criteria achieved, remaining uncertainty, next bounded action and operator need. Put this in existing Task-linked Evidence/disposition rather than a parallel administrative tracking system. For new milestones do not mark complete on a model PASS or merely good-looking plan.

## Basis

[Parent planning discipline](001-2-1-delivery-planning-discipline.decision.trace.md); Sigma's direct report in the current continuation of two prior >50-turn attempts without milestone completion, and request for realistic estimates and actual completion. [M1.2](../../work/plan/sim-block-tower/001-1-2-m1-2-loaded-mobility.milestone.trace.md), [Windows task](../../work/tasks/windows-durability/001-windows-managed-journal-durability.task.trace.md), [first diagnostic result](../../work/tasks/windows-durability/001-1-1-publication-capability.evidence.trace.md). The latter establishes a real platform blocker rather than a justification for improvisation.

## Consequences

Preserve the accepted scope and dependency order, but use explicitly bounded evidence-based execution, stop and reconsider early. No acceptance, arbitrary cap on correctness, manufactured independent agents or operator wait obligation. The current diagnostic has consumed one of its estimated 1–2 local iterations; its remaining feasibility review must end with a justified capability or explicit blocker, not speculative production edits. No new gameplay or launch change in this checkpoint.

## Review Conditions

At each bounded Task result, upper estimate, two non-advancing attempts, new cross-owner dependency, eight-turn M1.2 review and fifteen-turn feasibility disposition; earlier if Sigma reports changed priorities or evidence shows the assumptions fail.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-1-delivery-planning-discipline.decision.trace.md](001-2-1-delivery-planning-discipline.decision.trace.md)
  - Value: nkjtw3eL3vwY6yAyUt0s0cYaT9vpTuhaFYwTWdeDnO8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: cCQg6oLcVCLOEvaUQzWChCyJYXaSO-qF534Ieq30jd0