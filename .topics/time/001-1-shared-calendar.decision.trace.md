# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:43:21
  - Trace: [001-time.trace.md](001-time.trace.md)
  - Origin:
    - [relative](001-time.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 13:43:23
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Shared Minecraft calendar
  - Status: ready/local

---

# Shared Minecraft calendar

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Shared Minecraft calendar

- Follow the ordinary Minecraft day: 24,000 ticks (about 20 real minutes at normal server speed); one game hour is 1,000 ticks (about 50 real seconds). No independent accelerated SimTower clock.
- Begin Saturday, 1 January 1994, 06:00, as a tribute to the release year, not a claim about the original game's start date. Continue through Monday–Sunday, months and years. All towers in the same world share time.
- NPC schedules, work, opening hours, rent, telephony, construction and incidents use this clock. Sleep, time commands, pause and save/reload must not duplicate charges or replay completed events.

## Basis

D1 §4 fixes the gameplay calendar and normal timing assumptions.

## Consequences

Time adjustments are not permission to bypass ordered event processing. The technical clock contract is separately maintained in Architecture.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 175–182.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-time.trace.md](001-time.trace.md)
  - Value: ojB7YiGO2Q7kw62rgslDe0CAxyiYiYEZXlYuh9VXpnU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: Td8nJ3sDay3L0iY57LF905bH1F1kNYtjq_5FJ0R-K0c