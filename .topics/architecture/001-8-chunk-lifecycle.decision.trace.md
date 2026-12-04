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
  - Created At: 2026-12-03 16:46:07
  - Authors: Forge (ChatGPT)
  - Why: Consolidate exact historical source-body comparison into the existing domain boundary; no new implementation.
  - Summary: One simulation and a guarded physical chunk lifecycle
  - Status: ready/local

---

# One simulation and a guarded physical chunk lifecycle

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: One simulation and a guarded physical chunk lifecycle

- Distinguish rendering, safe server block-data presence, actual block/entity ticking, player visibility/participation, forced tickets and readiness of all neighboring cells. HAS_CHUNK, ChunkEvent.Load and EntityJoin are observations, not readiness or receipts. Callbacks enqueue chunkKey/eventType/loadGeneration/serverTick/body identity; no synchronous world reads/moves/loads or reentrant aggregate writes. Later verified server tick reconciles, without stopping the common reducer.
- SimulationRoot per save owns stable identities, tower, revisions, due events, applied IDs and capacity. One reducer in rendered, loaded-not-rendered and genuinely unloaded worlds, stable order (tick, phase, towerId, aggregateId, operationId), deadline/dirty indexes, bounded fair backlog; no second offscreen engine, forced loading or ticks during paused server. Same logical rule/event outcome for equal legitimate known inputs and server ticks. Explicit physical pending and eventual convergence; real differing external inputs become diagnosed conflicts, not hidden parity exceptions.
- Preserve PersonId/TripId/UUID/binding generation/owner revision/last safe physical and logical location. Unload not death, drop, lease relocation or agenda reset. Durable revoke of old generation before new binding; stale entity cannot work on return, fresh target/readback before visibility/interaction. Player never virtualized, observed NPC ride retains body. No fictitious physical arrival due to timer.
- One Fleet state (CabinId, stop plan, manifest, capacity, dock lease, simulated position). All actual source/destination chunk data and bodies needed for group movement; partial shaft SAFE_HOLD_PARTIAL_SHAFT, no half car or one-sided door, stale ACK rejected. Entirely unobserved, wholly headless NPC journey may logically proceed only under previously verified route/capacity and accepted materialization contract; full reconstruction remains unproved. Use hysteresis and fencing to prevent repeated load-mode transitions from creating fresh effects or replaying boarding/arrival. A fresh body at rejoin requires actual safe target, body dimensions, door/floor and identity checks before release. Physical support/fences retained; other towers continue.
- UNLOADING → HEADLESS_DOMAIN_ONLY/PENDING_WORLD → CHUNK_LOAD_OBSERVED → WAIT_FULL_SAFE_TICK → RECONCILING → PHYSICAL_ACTIVE. Check ID, revision/generation, last verified physical state, safe pending diff, foreign blocks, actual occupancy before exactly one materialization/receipt; local BLOCKED_RECONCILIATION if uncertain. No blanketing force-load, auto sync or premature release.
- Planning, bookings and due events may advance logically; build/repair never physically VERIFIED before real write/readback. Logical offscreen commissioning is separately gated in [offscreen certification](001-9-offscreen-certification.decision.trace.md). Treasury record deposit is a separately qualified exception; never fake manager service or duplicate physical cash.
- Explicit intertower exception, D1 §21.2/§22: after 60 real seconds from outdoor leg start, ordinary unobserved intertower NPC not halfway may receive ONE safe invisible correction to approximately halfway, valid actual route/protection/destination/body/TripId; no bypass of known blocker. Never for player, observed body, pursuit, arrest, escort or stalled builder. Requires own acceptance oracle. General teleport rescue prohibited.

- Frozen `ChunkObservationGate` source comparison: the early version assigned generations per observed key. The later implementation uses one increasing session serial when invalidating a key, immediately marks it UNKNOWN, and publishes only against the exact session, key and current UNKNOWN generation. Final observation owner release removes both pending and tracked state. Re-watching a released key cannot reuse a former generation (ABA) within the same session, without keeping a tombstone for every visited chunk. No world load, cell write or positive entity authority follows from watch/release. An UNKNOWN result remains pending for bounded reevaluation. Preserve the separation between safe observation retirement and durable world/body ownership; the latter cannot be retired on mere unwatch. This is a frozen source fact, not an additional native parity result.

## Basis

A1.12 §§5,11,15.3 and D1 §10. Current `ChunkObservationGate`/`NeoForgeCellPort` distinguish block data from ENTITY_TICKING; see IMPLEMENTATION §§3–4. This is an inherited safety/liveness contract, not universal physical parity proof.

## Consequences

Separate [person](../people/001-1-identity-and-employment.decision.trace.md) and [passenger custody](../transport/001-3-passenger-custody.decision.trace.md) rules from physical rejoin. Normal loaded recovery belongs to M1.2; full G-U2/G-U3 and parity are M2. No native test repeated merely for new grounding.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 82–92.
- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 265–312.
- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 410–412.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 402–402.
- `IMPLEMENTATION.md` (historical source locator) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 28–30.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: jOedJA1ULkhtiMMiYooDUTIRtLeOu242d1VdwOMChtE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: uNjOSYDhRDAdbSqZYgf51fMebb2GTrTLF1KKKhWr5n0