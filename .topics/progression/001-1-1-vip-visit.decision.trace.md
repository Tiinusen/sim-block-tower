# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:11:26
  - Trace: [001-1-prestige.decision.trace.md](001-1-prestige.decision.trace.md)
  - Origin:
    - [relative](001-1-prestige.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 16:46:04
  - Authors: Forge (ChatGPT)
  - Why: Consolidate exact historical domain contracts at their existing owner, preserving source and evidence scope; explain player-facing meaning before implementation details.
  - Summary: VIP visit and durable evaluation
  - Status: ready/local

---

# VIP visit and durable evaluation

A VIP visit checks whether the tower provides a good hotel experience. The player should be able to understand the result after the visit, including the actual reasons a guest was dissatisfied.

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: VIP visit and durable evaluation

- Eligible distinct VIP person scheduled in shared calendar, actual free suitable suite, credible arrival (parking where relevant), route, elevator, stay and departure. Announce arrival briefly to authorized players; allocated suite highlighted yellow during inspection.
- Evaluate actual wait/travel stress, suite validity/cleanliness and relevant hotel service, not random click. After departure persist a readable report with traceable causes in the reception computer plus a short HUD result notification for present authorized players; optional telephone only atmospheric, not sole/missable report. Survives save/reload without duplicate visit. Negative result blocks relevant progress until next legitimate chance, not permanent lock.
- Exact timing/frequency, scoring weight, number of suites and parking constraints remain versioned balance research. Historical original announcement/marked suite/result inspiration is retained, no uncertain period adopted.

- I0.15a logical implementation boundary: HotelVip remains part of HotelBook, not a second booking, travel or payment owner. The suite-only mandate is limited to one active VIP per tower; versioned terms bind the original visit. Admission/check-in/checkout-or-abandon/report are atomic with the ordinary hotel lifecycle. Approach and exit intervals measure entire admission-to-check-in and checkout-to-retirement, not pure elevator wait. Unknown evidence without a known negative stays UNVERIFIED; legitimate promotion/retention is not a positive departure. The latest report replaces earlier evidence for not-yet-earned progression, while earned stars remain; validate this historical candidate against final balance, not a new scoring rule. The current [prestige decision](001-1-prestige.decision.trace.md) owns progression, and hotel service owns stay/cleaning.

## Basis

D1 §19 VIP. [Hotel housekeeping](../services/001-3-hotel-housekeeping.decision.trace.md), [transport](../transport/001-transport.trace.md).

## Consequences

Durable observable result and physical service chain are separate from animation and historic reference.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1026–1041.
- Historical `I0.15a-DOMANKONTRAKT.md` — SHA-256 `93e52250a8814474d117695a80549e09c9eab0108bbe86cfb175c47a4fde0aca`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-prestige.decision.trace.md](001-1-prestige.decision.trace.md)
  - Value: vvUv83vx74UQrnQfBw5e1A2xJ5-RuMfJK6I54FAXH8Q

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 3sEbmsR5Pm8yECBa57SlNrQuC34xV_rC6p-yDstNTqQ