# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:07:37
  - Trace: [001-economy.trace.md](001-economy.trace.md)
  - Origin:
    - [relative](001-economy.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:07:47
  - Authors: Forge (ChatGPT)
  - Why: Consolidate the unaccepted migration candidate with exact historical source evidence; retain artifact identity and qualified Parent.
  - Summary: Versioned economic profile and historical comparison
  - Status: ready/local

---

# Versioned economic profile and historical comparison

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Versioned economic profile and historical comparison

- Original quarter is 2 WD +1 WE, not Gregorian three months. Normalize relative revenue and cost to Minecraft 20-minute day and seven-day Gregorian calendar, opening hours/services and weekday/weekend. No parallel calendar. Test full-staff low-stress tower on comparable availability, actual visits/services cause divergence. No automatic $→Coin conversion.
- Version one profile for actual prices, material/labor, exchange scale, period/schedules, stress/noise, service capacity, wages/expenses, tenant acceptance, debt payout and penalties after simulation and player checks. Explicitly marked test values may be used for bounded verification, not accepted final rule. Open version 1.1/1.2 historical differences, price elasticity, hotel service effects, cockroach impact, VIP weighting, exact retail rent/revenue period, rest-value representation if many small amounts. Manual formulas illustrative.

## Basis

Historical reference data (not an operative price profile). PC1.0 comparison, original dollars only (construction → typical income/cost): Office 40k→10k/quarter; Condo 80k→150k one-time sale; Fast Food 100k→~3k/day (higher with office customers); Restaurant 200k→~6k/day; Retail 100k→~15k/quarter; single hotel 20k→~6k/quarter, twin 50k→~9k/quarter, suite 100k→~18k/quarter; Housekeeping 50k→10k quarterly cost, Security 100k→20k cost, Recycling 500k→50k cost, Metro 1m→100k cost. These are comparison values from a played PC1.0 reference, not adopted mod prices or other edition claims.

D1 §§18.3–18.4. Historical [PC1.0 reference](https://relentlessoptimizer.com/gaming/2021/03/13/simtower-reference/) and original manual cited by D1, not newly verified here.

## Consequences

Keep numeric reference distinct from product Decision to adopt any particular profile. No silent constant inherited from PoC or model.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 889–914.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 936–936.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-economy.trace.md](001-economy.trace.md)
  - Value: _-4sUlTScGSw5LO_LeBWtVVtX3ToKj7IKScNRUG872w

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: Ovr4rtUKngTqKkuhQlnzx1AkzMuxMT5C4z_hVnqBo_8