# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:22
  - Trace: [001-people.trace.md](001-people.trace.md)
  - Origin:
    - [relative](001-people.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:29:37
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Body binding and physical movement
  - Status: ready/local

---

# Body binding and physical movement

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Body binding and physical movement

- PersonId persists independently of entity UUID; binding generation is monotonic. An unloaded saved body is not absent merely because no live entity is returned. Fence older generations before issuing another body; reject stale joins before AI. One current movement authority; no force-load as normal recovery, duplicate spawn or invented arrival.
- Current NativeStationPresence candidate: explicit installation, at most 32 registered profiles/nodes/pending requests, bounded round robin on existing Post. Verify whole station, save/person/generation, original UUID, alive/onGround/full AABB and no transport. Initial generation-zero body can be requested at unchanged first-trip origin; durable reserve ACK precedes new clearance and creation. Created → wait-confirm-ACK → active through existing registry. Invalidated confirmation reobserves same original; ambiguous add/lost ACK retains reservation. Historical bodyless reserve and migration remain open.
- Real 26.3 NoAI suppresses travel and gravity; initial stationary body can be unsupported logically despite actual stone floor. Existing scoped 0.01 downward vanilla collision contact only at reserved original spawn with fresh support, clearance and ticking; never setOnGround, teleport or spawn another. Broader idle/support-loss physics not proven.
- NativeMovementController uses disposable person/trip/leg/binding/epoch/goal grants; EntityTickEvent.Pre fence, actual vanilla Path before wake, marker-scoped Brain mixin required, retain vanilla navigation/physics. Current budgets 4 path plans/Post, 20 Posts backoff, 80 no-progress, max160 nodes and loaded/ticking halo; these are current candidate engineering values not universal game balance. Interior within tower, outdoor terrain normally. Same-cell MoveControl alignment with swept clearance. Arrival requires actual AABB, grounding, no collision and stop; path-done/due insufficient. Revision changes recover from safe observed origin; pending journal/leave/epoch invalidation fences grants. Fleet owns lift custody; no second movement owner.
- Current short loaded WALK scope does not prove long routes, general native replanning, all vertical/terrain cases, actual rebind, broad idle gravity or normal gameplay bootstrap. A recovery exception must not break existing custody or guards.

## Basis

D1 §§21.20,21.21; IMPLEMENTATION §5. Related [chunk lifecycle](../architecture/001-8-chunk-lifecycle.decision.trace.md), [physical resources](../architecture/001-3-physical-resources.decision.trace.md), [person identity](001-1-identity-and-employment.decision.trace.md).

## Consequences

Keep physical recipe and actual implementation limits visible together. Never generalize the local body contact to arbitrary repositioning. Future modifications must inspect original paths and prior R/S/T evidence.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1783–1794.
- `IMPLEMENTATION.md` (historical source locator) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 48–56.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-people.trace.md](001-people.trace.md)
  - Value: Dn_ysj7fsJT7naaUatKo9SGLrVHb_WvhGOB41QeLbeM

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: GmIykIDyH7A2U1__2lzUKfOVeERWg_wxH3msCOMWS5s