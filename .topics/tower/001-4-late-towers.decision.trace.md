# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:43:00
  - Trace: [001-tower.trace.md](001-tower.trace.md)
  - Origin:
    - [relative](001-tower.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 13:43:07
  - Authors: Forge (ChatGPT)
  - Why: Distinguish late tower activation from the one-time global lifecycle and link its dependency.
  - Summary: Towers founded after Start
  - Status: ready/local

---

# Towers founded after Start

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Towers founded after Start

- The host may issue valid new shovels/Core allocations at any time using the same Admin Tool.
- Valid right-click placement, naming and registration in the direct dialog activate only that new tower immediately; consume its shovel and lock the Core location without a post-activation provisional move.
- Begin normal Foreman/reception construction. Do not restart the global simulation, calendar, economic journal or earlier towers.
- A late tower receives normal starting conditions and its own progression, with no late compensation, refund or time bonus. A post-Start allocation is not an invalidated preparation allocation and is never reusable to create another tower.
- Its placed Core follows the same non-vulnerability rule as an earlier active Core.

## Basis

D1 §2 step 9 is an explicit product decision, not a provisional technical suggestion.

## Consequences

The [global Start and issued Core lifecycle](001-3-global-start.decision.trace.md) owns the one-time first-Start cleanup; it cannot invalidate later allocations. The late-tower lifecycle is a distinct post-Start activation branch, not another global Start. Tower-specific lifecycle must not create another global simulation.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 105–105.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-tower.trace.md](001-tower.trace.md)
  - Value: XsMxtbfxxulFhxl4kWyqbLnB-P7tp8MTDhbjxzG4j5c

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: ygtMW4jSgwHFE8D0xg-jxRY5xWAUpSHIA17DRymgZyM