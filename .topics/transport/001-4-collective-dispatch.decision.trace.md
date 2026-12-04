# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:10
  - Trace: [001-transport.trace.md](001-transport.trace.md)
  - Origin:
    - [relative](001-transport.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:00:16
  - Authors: Forge (ChatGPT)
  - Why: Complete exact source-delta review and maintain one semantic owner; preserve historical limitations without implementation.
  - Summary: Directional collective dispatch and intermediate exchange
  - Status: ready/local

---

# Directional collective dispatch and intermediate exchange

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Directional collective dispatch and intermediate exchange

- Fleet alone owns ticket/seat, stop plan, capacity, routing direction and service lifecycle; physical adapter reports idempotent ACK/BLOCKED for a unique action, never reorders or issues alternate routes. Building, Security and Movement request services without competing for the rider.
- Along current direction, stop at a commissioned intermediate floor to discharge only riders whose destination matches; others retain their places, identity and destination. Admit compatible waiting NPCs and players if capacity permits. A door session must support one off + one on, and concurrent doors if body sweeps and exit priority allow. A full car skips new boarding; it does not reverse simply because full. Normally maintain direction with remaining riders or compatible commitments ahead.
- Direction-incompatible waiters must not automatically block compatible service behind them; age/FIFO within direction, bypass geometry and preservation of old priority are a candidate policy, not a fixed algorithm. Reversal, fairness, bounded wait, SCAN/LOOK, Local/Express-to-Top/Bottom and timing remain policy questions. Test frozen random traffic at 15–30 floors and genuine co-passengers; logical PASS is insufficient for physical acceptance.
- Dispatch, logical queue order and exclusive docking must not form a wait cycle: a later group cannot lock a dock while an earlier body blocks its entrance. Unreasonably long lack of genuine progress yields diagnosable safe wait/failure and a recovery path, not unbounded silent deadlock.

- Before granting a motion into a station conflict, reserve its future swept approach/departure window, including destination dock and intersecting lanes. Disjoint current poses do not imply compatible next motions. Hold the departure claim until actual clearance; known competing car may yield and retry under bounded wait, foreign blocks/unknown bodies or revised cells deny, unavailable chunks safely pause. Do not use a global crossing token that stops unrelated lanes. [Historical v44/v45 evidence](001-9-historical-queue-and-fleet.evidence.trace.md) supplies a bounded counterexample, not a fixed lookahead distance.

- Older single-car sources indexed offered/riding tickets by service; the frozen multi-car counterpart indexes custody by exact CabinId, while waiting remains service/station/direction FIFO. A previous single-car implementation is not authority for one shared service manifest. Legacy ticket records without a car or passenger kind are historical format variants; do not infer a body or player trip from the decoder's NPC default. Restore the original single-car identity only through an explicitly compatible migration. A player's ticket is bound to the original FIFO identity and server UUID, not a simulated NPC trip. Preserve these distinctions when changing dispatch; see [passenger custody](001-3-passenger-custody.decision.trace.md).

## Basis

D1 §10–10.1. Older A3 LiftKernel/FleetDispatcher names express logical ownership rather than a mandate for a new parallel engine.

## Consequences

M1.2 needs representative intermediate exchange and common physical profile compatibility. Full optimized dispatch and configuration breadth are not inferred from this requirement or one test run.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 367–369.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 407–409.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 439–439.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 445–445.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 451–452.
- Historical `LiftQueueIndex.java` — SHA-256 `434cf78b69236186a47913f153dc16d2cf0b4e7568950a3594d1c53af737c84a`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `DirectionalStopPlanner.java` — SHA-256 `9647c2f9463e318ee102b269e73ffda77018850c19a0f2e614de2f2296f5d66f`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `LiftTypes.java` — SHA-256 `c583a859a33426b2de2bb802227c58e05999db2b90f3c2adc393f727b6d5edea`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `LiftCodec.java` — SHA-256 `671a0e740dc550a4ac2175bbaedde06dcce072db81f9954ae3641711832057c3`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: 9_4Y-7RVl9KPFwPvE71_PyNpWHef25o6FLnKj-f5hi8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: ZK1rJLqcq_Mte0sViqKaAX58NKYDdreFTqVlq-YbvW8