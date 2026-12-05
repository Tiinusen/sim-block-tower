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
  - Created At: 2026-12-05 17:46:27
  - Authors: Forge (ChatGPT)
  - Why: Consolidate the unaccepted migration candidate with exact historical source evidence; retain artifact identity and qualified Parent.
  - Summary: Commercial visit profiles and original-function comparisons
  - Status: ready/local

---

# Commercial visit profiles and original-function comparisons

## Decision

- State: inherited rule
- Subject: Commercial visit profiles and original-function comparisons

- Fast Food/café: short visits and multiple actually staffed service points; lunch and snack demand are qualitative original-function reference points, not fixed schedules; use shared exterior corridor queue and interior till admission. Completed purchases or abandonment, not forecast demand, determine results. A four-till example is not an approved universal minimum.
- Restaurant: meal service with actual seating, staff and service, longer stay; the original’s important evening traffic informs the eventual time profile, not a fixed opening window. Opening, lateness and insufficient staffing affect completed visits; it is not Fast Food with different decor. One-till example is not an approved rule.
- Retail Shop: actual reachable shopping visits and completed purchase; evaluation and future demand respond to observed performance; persistent poor conditions may affect tenant retention as an original-function comparison, not a settled SimBlockTower retail-specific automatic departure policy; the shared evaluation/tenure contracts govern and any retail-specific trigger remains a calibration/design question. [Revenue settlement](../economy/001-1-revenue-settlement.decision.trace.md) owns the still-open retail payment boundary. Distinguish customer sale from the tower's entitlement.
- Office and Condo have distinct tenure and schedules; offices have characteristic arrival and departure peaks (morning/evening in the original reference), while households create recurring home and daily-need trips; [schedules](../people/001-2-daily-schedules.decision.trace.md) and [tenure](001-3-tenure-relocation.decision.trace.md) own enduring job/identity and lease behavior. Condo uses sale rather than rental and refund where applicable; tenure owns direct relocation and disable/termination cases.
- These are qualitative original-function reference points and existing service obligations. The common [visit/queue contract](../people/001-3-service-queues.decision.trace.md) and [RoomDefinition](001-4-room-definition.decision.trace.md) apply. Exact opening windows, time spent, capacity, prices and behavioral thresholds remain explicit calibration questions; no imported original numeric balance or new game rule.

## Basis

Historical comparison only, not adopted numeric or schedule parameters: original manual p.53 cites lunch/snack demand for Fast Food, and particularly important evening traffic for restaurants; p.54 describes adjustable rent and shops leaving when conditions are poor (not permission to double-count turnover and rent); p.52 describes Office morning arrival, evening departure, noise, stress and rent; p.53 distinguishes Condo sale/refund from rental.

D1 §§15–15.2, particularly the original-function table lines 602–606 and the shared evaluation/failure contract line 636. D1 places retail departure in the original-function column; the required SimBlockTower trial concerns actual traffic, completed sale, evaluation and future customers. The baseline HUVUDKRAV member SHA-256 is `36899d74717d9fb341da40412c47ea9bb5fb05e87c82fd5816370378464e0b5e`. The cited manual pages are inherited source references, not a fresh independent edition audit.

## Consequences

Acceptance of one service profile does not prove another. Select type-specific function and evidence without duplicating queue, identity, billing or physical movement authority.


## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 573–577.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 590–592.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 598–606.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 639–645.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-rooms.trace.md](001-rooms.trace.md)
  - Value: pHdgrFuihDoUFwM9iyZwDcnootIP2fI32ITdPwEZbUE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: A38cA_jTBvqBGSoRzcX5uHMxDJdo4pHv2oZpqX8b74Y