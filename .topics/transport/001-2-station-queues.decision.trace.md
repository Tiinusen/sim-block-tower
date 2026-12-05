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
  - Created At: 2026-12-03 16:04:23
  - Authors: Forge (ChatGPT)
  - Why: Reconcile exact inherited transport reference material and scope without adding implementation or new product requirements.
  - Summary: Station geometry and physical queue order
  - Status: ready/local

---

# Station geometry and physical queue order

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Station geometry and physical queue order

- A station is part of a coherent visible floor: two standard door columns, one yellow button directly beside them, physical walls, facade, floors, rooms and support. Nominal free corridor width is three blocks, with an uninterrupted through-line never claimed by queues. Make a larger entrance/landing niche if exit needs space; no noClip or stealth reduction of intended shaft/room space. The PoC 17-block overall tower depth is a reference, not a fixed final template. Preserve the [shared three-lane shaft and approved car geometry](001-1-service-profiles.decision.trace.md); widening the corridor cannot silently take cells from that scope.
- Side queue is a single visible line or simple connected serpentine, rank0 nearest a safe entrance, later ranks behind it. At a turn it must not become a cluster. Stable server-owned order, one safe waiting place per visible body, real forward walking as places free. No leapfrogging just because someone is closer. Separate service queues may not block each other or stairs. Overflow remains ordered logically; no clumped spawns.
- Validate left/right queues, serpentine turns, simultaneous arriving cars, real players and through traffic in actual 3D geometry; three blocks alone do not prove absence of congestion. Queue ranks must remain visibly distinct even when scoped NPC soft push applies. Exit traffic leaves toward the opposite side from boarding; whole bodies must clear door sweep before the next boarding phase. Full STANDARD presentation must allow at least 21 distinct possible exit positions (explicit D1 §10 line 358, not inferred from ZJ’s 21 observed landings). This layout requirement is not a universal capacity parameter or proof that an arbitrary station works.
- Logical direction-compatible selection must appear as an orderly physical queue transition, preserve priority of incompatible waiters and avoid crossing solid geometry or unsafely passing other bodies. Apply the scoped own-NPC soft-push decision in [passenger custody](001-3-passenger-custody.decision.trace.md), not a blanket collision exception.
- V73 coordinates X1–2/Z12 door, X0/Z13 button, Z13 through lane, Z15 queue/Z14 return, negative-X exit wing describe an unrun historical fixture, not general station dimensions.

- Door clearance and destination parking are separate verified states: a body clear of the door sweep is not yet a completed arrival. Allocate actual exit rank to a reachable distinct landing slot per ticket, across competing cars sharing that landing; never use the reserved swept exit aisle as parking. Keep physical queue/slot leases until the appropriate full-body release. Reversed exit order requires corresponding per-group slot mapping, not a globally reversed list. See the [v50–v52 negative and positive evidence](001-9-historical-queue-and-fleet.evidence.trace.md) for the inherited rationale.

## Basis

D1 §§10, 13; explicit layout rejection v72 and subsequent V73 NOT_RUN. StationLayout geometry is not itself render or native capacity evidence.

## Consequences

Every queue change has identity, order, reservation and physical movement consequences. Reserve a place and queue order per trip; cancellation releases that trip’s reservation without permitting duplicate boarding or overbooking. This does not release actual body custody or a safety reservation before physical clearance. The generic business queue stress and admission rules belong to [people](../people/001-people.trace.md).

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 358–363.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 413–415.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 449–451.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 531–535.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 413–415.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 451–452.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: 9_4Y-7RVl9KPFwPvE71_PyNpWHef25o6FLnKj-f5hi8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: ChylWHMUkD9HVzwDlU06_Kh8wJASPh-y7UWq7BYyRD4