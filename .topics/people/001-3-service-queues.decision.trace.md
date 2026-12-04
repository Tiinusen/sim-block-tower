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
  - Why: Complete exact source-delta review and maintain one semantic owner; preserve historical limitations without implementation.
  - Summary: Visits, queues, staffing capacity and stress
  - Status: ready/local

---

# Visits, queues, staffing capacity and stress

A visitor comes to the tower to do something, not to occupy a decorative queue. The service must actually have enough staff and time to help that visitor. A failed visit is a real outcome, even when it produces no income.

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Visits, queues, staffing capacity and stress

- Generate natural demand waves from opening hours, attractiveness, show schedules and arrival routes; not prewritten queue events. Each planned visit has traceable person and outcome. Arrival/service not guaranteed; may wait, be late, meet full room, choose to leave. Log revenue only for completed service, not anonymous demand.
- Capacity depends on open hours, equipment and actual staff. Four equivalent tills with two staffed yield roughly half full till throughput; actual revenue depends on visits. Fast food may use a corridor queue plus multiple inside till queues; admit next outside customer when an inner position frees.
- Stationary corridor waiting gives stress; already admitted service queues normally do not accrue same corridor stress. Excess stress abandons visit, forfeits revenue, and must not instantly reset the same attempt in an infinite loop. Retain logical order, wait time, reservation and stress; visible population may be bounded without losing identities. Physical queue is a single connected serpentine where needed, genuinely moving, safe AABB/door reservations and not a cluster; see [station queues](../transport/001-2-station-queues.decision.trace.md).
- Service failure directly affects that business evaluation. Repeated unmet relevant needs may indirectly affect household Condo or workplace; do not multiply punishments from one delay without causal reason. Witnessed assault can cause panic and security alert, not automatic knowledge across an entire floor.
- Open: stress curves, alternatives, throughput, maximum waits and attribution weights.

- A visit's stable activity generation must prevent creating a new serial for the same abandoned or completed activity. A legitimately new need may create the next activity; no immediate retry loop after abandonment. Corridor FIFO age begins on entry, an internal reservation is not arrival, and a customer cannot serve themself. Abandonment requires no-purchase proof and actual departure at the proper anchor; an existing trip remains until safely resolved. A completed visit passes its exact outcome to the [income owner](../economy/001-1-revenue-settlement.decision.trace.md). Retiring a light visitor also closes its activity state with the actual dependent owners, not by TTL.

## Basis

D1 §13. The room-specific opening/station rules and economics are separate from shared visit flow.

## Consequences

Offscreen visits may complete logically under the same time and capacity rules, subject to [qualified room certification](../architecture/001-9-offscreen-certification.decision.trace.md). In loaded, observed space the visible person must continue an actual journey without conspicuous disappearance or teleportation. Do not infer physical arrival from demand generation. The exact older PoC serpentine algorithm was not source-qualified by D1.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 519–546.
- Historical `I0.15b-DOMANKONTRAKT.md` — SHA-256 `d08612563cfa1c26345530f13425be6e30149fa6f26ee19b71125f29fee5250f`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `I0.6a-DOMANKONTRAKT.md` — SHA-256 `12f8ea11eb36702434d6d78527eeda40b6a47983c2b2381dfe035c70c4ef4e1b`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-people.trace.md](001-people.trace.md)
  - Value: Dn_ysj7fsJT7naaUatKo9SGLrVHb_WvhGOB41QeLbeM

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: hTOtbKoW4D5gonOUlaRJQ9oNC1zndk7yfMoWEzLqx6g