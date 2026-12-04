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
  - Created At: 2026-12-03 14:00:18
  - Authors: Forge (ChatGPT)
  - Why: Consolidate exact historical source-body comparison into the existing domain boundary; no new implementation.
  - Summary: Exclusive docking and demand-driven visible parking
  - Status: ready/local

---

# Exclusive docking and demand-driven visible parking

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Exclusive docking and demand-driven visible parking

- An empty safely closed car normally remains visibly parked at the serviced floor indefinitely and can serve another call from there. No timed despawn, deletion of car identity or automatic removal just because a ride completed. Test fixture teardown is not gameplay.
- Only actual competing demand for the same exclusive dock may temporarily remove an empty parked car. Require verified empty manifest and body sweep, safe closed doors, known cell state, safe IDLE and checked world transaction. Keep stable car identity, configuration, tickets and saved state. Do not remove occupied cars or open/unsafe doors.
- Release dock only after complete physical car clearance, not changed logical mode. If an evicted car later needs to revive at an occupied dock, safely retire and actually release the empty old owner first. An active/occupied owner means safe wait, not fake ACK. Avoid permanent DOCK_REVIVAL_WAIT and gratuitously empty shaft; give separate wake/retry and liveness path.
- The user allowed noncolliding cars inside the shaft if real bodies and UI remain valid. V71 BlockDisplay spike was an unapproved method; no visual-only rider support. Shared shaft, exclusive safe dock and genuine body support remain required.

- Explicit handoff order: verified safe retirement of old empty owner → actual lease release → new claim → physically verified revival of the same requested CabinId → door-open acknowledgement. Require original revision, empty manifest, no pending action/reservation and actual body clearance; preserve waiting ticket across the handoff. A pickup reposition never completes a passenger ticket. Commit delivery only after actual alighting and verified door closure/safe parking before allowing demand retirement. Each physical effect and receipt remains independently durable; an attempted same-tick handoff is not an atomic Minecraft save. See [historical dock failure](001-12-projection-and-client-failures.evidence.trace.md).

- Frozen `CabinGeometry` source comparison: a dock-lifecycle operation derives its stable identity from the same existing car and committed lifecycle revision (`dock-lifecycle-v1`), with exact palette bound into the command. The materialized and retired targets share one complete geometry scope; the retired target explicitly contains AIR for all those cells. This is an effect target, never a permission to clear foreign blocks or bodies, and must pass the existing readback and custody gates. Do not invent a fresh car/operation because the old geometry-only source lacked these helpers. This source comparison is not an additional native dock-revival result.

## Basis

D1 §§10, 10.1. Historical v68 Q188/Q190 were FAIL because oracle required all cars PARKED_VISIBLE even when lawful demand-eviction occurred; v69 scoped result corrected this, without proving later reactivation or universal fairness.

## Consequences

Use [durable operation](../architecture/001-4-durable-operation.decision.trace.md) and physical fences; no new persistent car owner. Historical evidence must retain both failures and passes.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 373–373.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 379–382.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 419–419.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 439–441.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: 9_4Y-7RVl9KPFwPvE71_PyNpWHef25o6FLnKj-f5hi8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: MtLz0S9UL-QB48yzCscPhAOYBDsbl8kbi_DbMrnAJdo