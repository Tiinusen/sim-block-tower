# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:49
  - Trace: [001-rooms.trace.md](001-rooms.trace.md)
  - Origin:
    - [relative](001-rooms.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 15:36:14
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Commercial visit profiles and original-function comparisons
  - Status: ready/local

---

# Commercial visit profiles and original-function comparisons

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Commercial visit profiles and original-function comparisons

- Fast Food/café: short visits and multiple actually staffed service points; use shared exterior corridor queue and interior till admission. Original manual p.53 cites lunch and snack demand as a comparison for profile design. Completed purchases or abandonment, not forecast demand, determine results. A four-till example is not an approved universal minimum.
- Restaurant: meal service with actual seating, staff and service, longer stay and particularly important evening traffic in the cited original (p.53). Opening, lateness and insufficient staffing affect completed visits; it is not Fast Food with different decor. One-till example is not an approved rule.
- Retail Shop: actual reachable shopping visits and completed purchase; evaluation and future demand respond to observed performance. Original manual p.54 describes adjustable rent and shops leaving when conditions are poor; preserve this as a reference, not a decision to double-count turnover and rent. [Revenue settlement](../economy/001-1-revenue-settlement.decision.trace.md) owns the still-open retail payment boundary. Distinguish customer sale from the tower's entitlement.
- Office comparison p.52: morning arrival, evening departure, noise, stress and rent; [schedules](../people/001-2-daily-schedules.decision.trace.md) and [tenure](001-3-tenure-relocation.decision.trace.md) own enduring job/identity and lease behavior. Condo comparison p.53: sale rather than rental, refund where applicable; tenure owns the separate direct relocation and disable/termination cases.
- These are qualitative original-function reference points and existing service obligations. The common [visit/queue contract](../people/001-3-service-queues.decision.trace.md) and [RoomDefinition](001-4-room-definition.decision.trace.md) apply. Exact opening windows, time spent, capacity, prices and behavioral thresholds remain explicit calibration questions; no imported original numeric balance or new game rule.

## Basis

D1 §§15–15.2, particularly the original-function table lines 602–606. The cited manual pages are inherited source references, not a fresh independent edition audit.

## Consequences

Acceptance of one service profile does not prove another. Select type-specific function and evidence without duplicating queue, identity, billing or physical movement authority.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 573–577.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 590–592.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 598–606.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 639–645.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-rooms.trace.md](001-rooms.trace.md)
  - Value: ZTudolu5eCBq-O9C-AlQtEz_SMuLOadbsFBo7JY6sSE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 8FGqI_wOtizSV-DGbZoTY0zeWgk56iPkuC9jNPF5V-M