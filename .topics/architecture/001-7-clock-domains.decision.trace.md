# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:43:44
  - Trace: [001-architecture.trace.md](001-architecture.trace.md)
  - Origin:
    - [relative](001-architecture.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 20:08:00
  - Authors: Forge (ChatGPT)
  - Why: Consolidate exact historical domain contracts at their existing owner, preserving source and evidence scope; explain player-facing meaning before implementation details.
  - Summary: Three distinct clock domains
  - Status: ready/local

---

# Three distinct clock domains

The calendar determines when a game event is due; a processing clock determines which operation may run; and real elapsed service time determines whether a person has actually finished a time-based activity. These clocks must not stand in for one another.

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Three distinct clock domains

- `GameCalendarClock`: vanilla 24,000-tick day and shared anchor; `OccurrenceId` idempotence. Forward/backward `/time` or sleep cannot create an equivalent period receipt again.
- `SchedulerProcessingClock`: durable monotonically increasing processing epoch, per-job lease generation and safe rebind. Raw `gameTime`, wall time or new boot `tickCount` alone cannot reclaim old workspots. New `BootEpoch` invalidates old temporal authorization, not actual occupancy/fences.
- `RealServiceElapsed`: 3–4 actual seconds per manager visit and explicitly real-time services. Measure server-active actual elapsed time, store acknowledged accumulated time and safely pause/resume at restart. Sleep/clock warp cannot shorten handling and a crash cannot grant a free completion. Wall-time behavior under lag needs actual Minecraft proof, not a 20 TPS model assumption.
- Use stable `OccurrenceBusinessKey=(rule, domain/tower/contract, originalPeriod)`. `ClockAdjustmentEpoch` is diagnostic/anchor, not part of equivalent business occurrence identity. New legally/economically distinct due events require explicit version decision, not automatic new key. Reproduce rent, `/time` +48,000 then backward, replay and restart: at most one deposit per same period key.
- Current `OrdinaryDayTime` uses `WorldClocks`, not `getGameTime`. The cashier's 70 ordinary server ticks are not calendar jumps or guaranteed wall time; do not treat that candidate as proof of real duration.

- Persist the common time anchor, calendar date and last processed event cursor against the same Minecraft clock. Process due events in (due time, priority, durable ID) order under a measured budget; restart is not a new occurrence. A forward `/time` or rate discontinuity processes due work in order or pauses visibly if game-relevant timing is unavailable. Backward changes preserve already acknowledged periods; the exact calendar presentation remains open if the choice changes gameplay. Frozen cycle, empty group, logout and reload require deterministic wait/abort/reconciliation. Controlled sleep advances only to the next safe boundary before morning and stops for critical events, waking or joining participants. NeoForge 26.3 `CanPlayerSleepEvent` regression fix #3541 in 26.3.0.30-beta is an API lead, not proof of actual sleep interception.

- Frozen `CalendarTimeline` source comparison: an upcoming or retired series may be replanned at a genuine planning point with exact expected generation; an already due occurrence must be processed, never erased by a replan. `calendar.series.replan.v1` increments generation and maintains the same due index. An acceleration barrier applies to sleep acceleration only: ordinary elapsed time must still process legitimate deadlines. A separate session-local input boundary installed once by idle runtime composition limits **all** advances (including sleep/admin) and due completion: an actual pending input at or before the cursor blocks agenda completion until settled. Restart must re-establish that boundary from fresh producers; it is not another durable clock. `OccurrenceRegistry` composes domain events and the original occurrence receipt in one planned transaction, rejects changed payload for the same key, and includes the same receipt identities in its checkpoint. The earlier direct-commit/non-checkpoint variants are not competing authorities. These are source-confirmed implementation boundaries of the frozen candidate, not native proof or a diagnosis of the unresolved ZK boarding failure.

- Historical I0.17a candidate requires installed driver, positive budget and strictly increasing session-local normal-Post ordinal; one actual call counts at most once and an ordinal jump does not grant missed service ticks. Calendar catch-up, ACK and lane pumping cannot create service credit. ServerFoundationRuntime kept legacy lane-only FND by default, with explicit enableDriverPosts only after a real driver was installed: port.post then root.runtimePost, not a second lane pump. That historical source-only slice did not prove installed lifecycle, real dayTime provider, restart accumulation or real seconds under lag. G-U0 fixture disagreement at equal logical tick remained a negative, not offscreen proof.

## Basis

A1.12 §4 corrects the A1.4 epoch-key example; IMPLEMENTATION §2 records current behavior. [Shared calendar](../time/001-1-shared-calendar.decision.trace.md) and [fast-forward](../time/001-2-controlled-fast-forward.decision.trace.md) own player-facing time rules.

## Consequences

Keep clock concepts, progression, leases and real service duration distinct. Verify relevant failure/replay behavior before changing any clock integration.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1426–1445.
- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 74–81.
- `IMPLEMENTATION.md` (historical source locator) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 22–27.
- Historical `I0.17a-DOMANKONTRAKT.md` — SHA-256 `ee7ae8490d1ccbff6bdfc2fbef727cd496e26b0d463b0c4f52d17e7b288b12fd`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: jOedJA1ULkhtiMMiYooDUTIRtLeOu242d1VdwOMChtE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: wG1QHV2W9B8Q8lMdKLQr8DJGMOtQGc2AmNFxssXTw-c