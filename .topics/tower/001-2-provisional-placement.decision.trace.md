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
  - Created At: 2026-12-03 13:43:04
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Provisional Core placement
  - Status: ready/local

---

# Provisional Core placement

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Provisional Core placement

- Right-click a valid block cell using the shovel. Replace the hit block at exactly that coordinate with the Core marker and open deployment/name confirmation immediately; no separate place-and-click sequence.
- Before activation, retain the shovel and permit relocation of the same provisional Core to another valid cell. Restore the exact previous block and data without an extra block/drop, foreign overwrite or loss; an unsafe move must not be reported complete. Update provisional position and F0 only on a legitimate move.
- The person who actually registers the tower becomes its administrator. Dialog confirmation registers the identity and name; cancellation or absence of confirmation must not register/deploy another tower. Preserve the same ID through move and resume; permanent location locks at activation.
- No duplicated economy, extra towers from one allocation, or permanent building-zone lock before Start.

## Basis

D1 §2 steps 3–4. A1.12 §3 further specifies the server-authenticated placement and move saga.

## Consequences

The related [technical Core placement contract](../architecture/001-5-core-placement.decision.trace.md) owns exact world-cell and revision mechanics. Open details include naming/handling simultaneous provisional moves by multiple players and administrative recovery after activation.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 93–95.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-tower.trace.md](001-tower.trace.md)
  - Value: XsMxtbfxxulFhxl4kWyqbLnB-P7tp8MTDhbjxzG4j5c

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 930Ofa5U6sWbCXc_XsFQ-BhT0pgoeo1v_PBhZbXQZ9M