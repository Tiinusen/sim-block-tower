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
  - Created At: 2026-12-03 19:53:00
  - Authors: Forge (ChatGPT)
  - Why: Consolidate exact early historical domain contracts at their existing owner; preserve source and scope without introducing new implementation or balance rules.
  - Summary: Bounded scheduling and fair server work
  - Status: ready/local

---

# Bounded scheduling and fair server work

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Bounded scheduling and fair server work

- Work follows due occurrences, active trips, dirty regions and active jobs, not number of all named people, inactive rooms or floor cells. No global scans per tick or per-role parallel scheduler. Population registry identity distinct from active visitor/case and employment schedule; promote visitor in place when employment or open incident requires it, retire only after dependent queue/trip/economy/incident receipts.
- Use dueByTime, activeTripsByRegion, dirtyCellsByChunk, activeWorkByTower, queueByServicePoint, managerLotsByOwner, incidentsByTower, entityBindingsByPerson, roomByFootprint, pendingEffectsByChunk or equivalent existing indexes. Rebuild under controlled startup; incremental updates. Bound server work, continue cursor fairly, safety and critical calendar ahead of decoration, independent small towers must not starve.
- Distinguish normal server processing, game calendar and actual elapsed service ([clock domains](001-7-clock-domains.decision.trace.md)). Forward/backward time and sleep use durable occurrence identity and critical barriers, not free physical service.
- Instrument mean/p95/p99 tick duration, due lag/events processed, backlog by domain and tower, active navigation/repath, pending/world writes, chunks, NPC entities, reservations, event retries, cash mismatches, duplicate prevention, reconciliation, heap/disk. Record source and correlation/operation IDs. Configurable budgets and explicit budget categories before the corresponding implementation; no invented acceptable TPS, density or delay before dedicated profiling. [Release-scale conditions](../verification/001-14-release-scale.condition.trace.md) own the five-tower/100-logical-floor/ten-player scenario and its fault controls. Geometry registration, dirty-cell processing, reporting and world effects remain separate from lightweight logical simulation; budgeted region-interest materialization may not create a second person or change a visit outcome.

- Historical TD02 batching contract (TEKNISK-KVALITET.md SHA-256 `0527b7f91bedb4d9d1aa55992cbd029dae25960a823e854d98816e8e6b714fdc`, line 232): the verified JVM slice bounded independent logical batches at 64 jobs and 128 tower visits. No physical writes or safety fences in those batches. ACK batching applies only after prerequisite effects already have receipts; it cannot replace a business transaction or physical ACK. Preserve durable acknowledgment and failed-write fencing; verify actual runtime driver uses bounded batching before accepting scale. These historical limits are evidence of one implementation, not universal balance parameters.

- A caught-up driver cursor means the current eligible sweep has been processed; it does not mean pending physical jobs, receipts, outbox, money or return journeys are complete. Unknown occurrence routing or unexpected command failure is explicit halt/diagnosis, not a generic agenda ACK. Blocked local work retains its reason and does not starve other towers. Historical active indices for office and construction could be reconstructed and cursors could rotate at unchanged logical time; repeated pumps do not earn service duration. Readiness, actual worksite and the final world-access proof are distinct guards. Preserve those distinctions while improving workload selection.

## Basis

D1 §§21.4–21.4b,21.15; PoC PopulationSystem.Registry.tick full registry scan is known anti-pattern. [Chunk lifecycle](001-8-chunk-lifecycle.decision.trace.md) separates availability from scheduling.

## Consequences

Use real load gate; faster local suite or fewer Posts is not product performance claim.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1410–1445.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1695–1706.
- Historical `I0.8a-DOMANKONTRAKT.md` — SHA-256 `24f1367d5b47b74b907709aeedfc82e114512b32f48c21199958e4e8769ee2bb`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `I0.8b-DOMANKONTRAKT.md` — SHA-256 `47954059117f4d6bb6655efe0122bb5b2d03b932b518e2e781386738dc9153da`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: jOedJA1ULkhtiMMiYooDUTIRtLeOu242d1VdwOMChtE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: GcZBA-rx70syz1NceLP4LZ7akYfmGF5dbLxSZNqhX2g