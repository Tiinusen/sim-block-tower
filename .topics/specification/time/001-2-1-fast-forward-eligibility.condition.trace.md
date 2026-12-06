# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 13:43:25
  - Trace: [001-2-controlled-fast-forward.decision.trace.md](001-2-controlled-fast-forward.decision.trace.md)
  - Origin:
    - [relative](001-2-controlled-fast-forward.decision.trace.md)
- Current
  - Current Schema: [tiinex.condition.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/knowledge/condition/tiinex.condition.v1.schema.md)
  - Created At: 2026-12-03 13:43:42
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Fast-forward eligibility
  - Status: ready/local

---

# Fast-forward eligibility

## Condition Identity

- Condition Name: Shared sleep acceleration eligibility
- Condition Kind: prerequisite
- Condition State: not-evaluated
- Canonical Identifier: simblocktower.time.sleep-eligibility.v1

## Condition Statement

- Condition: Every currently online active SimBlockTower participant is in bed, and the authoritative simulation determines that ordered acceleration toward morning is safe.
- Plain-Language Meaning: One participant cannot advance the shared clock for the others; offline participants and ordinary Minecraft nonparticipants are excluded. The condition must continue to hold during acceleration.

## Evaluation Boundary

- Evaluation Scope: The shared Minecraft clock in one running SimBlockTower world.
- Inputs Needed: Server-authoritative participant membership and online/bed state, current calendar and pending critical events, safety decision; the [controlled fast-forward decision](001-2-controlled-fast-forward.decision.trace.md).
- Evaluation State: not-evaluated

## Branch Outcomes

- If Satisfied: Permit controlled, budgeted acceleration toward morning, while still processing due events in order.
- If Not Satisfied: Do not start acceleration, or pause/interrupt active acceleration; process legitimate events normally.
- If Unknown: Do not infer eligibility or skip events; resolve current server participation and safety state.

## Interpretation Limits

- Does Not Prove: Implemented bed integration, specific speed, correct event processing, native multiplayer or human acceptance.
- Must Not Be Inferred: Vanilla sleep percentage, proximity, client request or one tower's state is sufficient authority.

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 184–190.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-controlled-fast-forward.decision.trace.md](001-2-controlled-fast-forward.decision.trace.md)
  - Value: Ob0eKzWfMAAfOjA7ZxxkzlemjBWglYmXAoj8bnOOt9k

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: kSCh71ozRe9VouRo7KpCdVOnWMc0LNyXWylxoQFqrow