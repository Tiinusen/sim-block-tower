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
  - Created At: 2026-12-03 16:23:41
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Visits, queues, staffing capacity and stress
  - Status: ready/local

---

# Visits, queues, staffing capacity and stress

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Visits, queues, staffing capacity and stress

- Generate natural demand waves from opening hours, attractiveness, show schedules and arrival routes; not prewritten queue events. Each planned visit has traceable person and outcome. Arrival/service not guaranteed; may wait, be late, meet full room, choose to leave. Log revenue only for completed service, not anonymous demand.
- Capacity depends on open hours, equipment and actual staff. Four equivalent tills with two staffed yield roughly half full till throughput; actual revenue depends on visits. Fast food may use a corridor queue plus multiple inside till queues; admit next outside customer when an inner position frees.
- Stationary corridor waiting gives stress; already admitted service queues normally do not accrue same corridor stress. Excess stress abandons visit, forfeits revenue, and must not instantly reset the same attempt in an infinite loop. Retain logical order, wait time, reservation and stress; visible population may be bounded without losing identities. Physical queue is a single connected serpentine where needed, genuinely moving, safe AABB/door reservations and not a cluster; see [station queues](../transport/001-2-station-queues.decision.trace.md).
- Service failure directly affects that business evaluation. Repeated unmet relevant needs may indirectly affect household Condo or workplace; do not multiply punishments from one delay without causal reason. Witnessed assault can cause panic and security alert, not automatic knowledge across an entire floor.
- Open: stress curves, alternatives, throughput, maximum waits and attribution weights.

## Basis

D1 §13. The room-specific opening/station rules and economics are separate from shared visit flow.

## Consequences

Offscreen visits may complete logically under the same time and capacity rules, subject to [qualified room certification](../architecture/001-9-offscreen-certification.decision.trace.md). In loaded, observed space the visible person must continue an actual journey without conspicuous disappearance or teleportation. Do not infer physical arrival from demand generation. The exact older PoC serpentine algorithm was not source-qualified by D1.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 519–546.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-people.trace.md](001-people.trace.md)
  - Value: Dn_ysj7fsJT7naaUatKo9SGLrVHb_WvhGOB41QeLbeM

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: _yS1qcQuGo9De3mCMZmNcrMkQ2aeu4XOdlErB05RkOA