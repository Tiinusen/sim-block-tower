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
  - Created At: 2026-12-03 14:00:54
  - Authors: Forge (ChatGPT)
  - Why: Consolidate exact historical domain contracts at their existing owner, preserving source and evidence scope; explain player-facing meaning before implementation details.
  - Summary: New tenure, direct relocation and actual operation
  - Status: ready/local

---

# New tenure, direct relocation and actual operation

A key and a contract belong to a person and room, even while that person is travelling. Moving a household or business must preserve its identity and settle the old agreement before the new room becomes active.

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: New tenure, direct relocation and actual operation

- A completed income room may remain vacant. Reception key issue registers contract, but opens only when responsible individual actually arrives, including manually built room. Explicit self-activating service exceptions such as security and waste; no general self-activation. Manager arrival starts ordinary business schedule; each employee has own shift; understaffing reduces capacity. Manager death immediately stops operation, others become unemployed, visitors leave; legitimate new manager/key/arrival needed.
- Approved direct relocation of Condo or Office to vacant functionally accepted room of SAME type preserves individual, household, relationships, jobs and personnel affiliation. Condo settles difference between original contract sale value and destination sale price: higher pays tower, lower receives difference. Office future rent changes, never retroactive billing. Actual address causes route/schedule updates; no duplicate active holder or recruitment just for move.
- This is not Disable. One durable transfer case reserves new key/room, freezes old key for physical return and books settlement exactly once. Old key cannot be reissued before reception registry receipt. Destination operation only on actual arrival. Broken route, logout/reload must not duplicate keys, refund, ownership or jobs. Open: physical key exchange UI/order and safe cancellation.
- Unhappy tenants may return key and leave. Found key remains a physical object, not automatic new contract or duplicate right; common register owns return, issue, replacement and revocation. Open: rent negotiation thresholds, ordinary manager delay vs death handling, found-key authority, sabotage economics, physical payout of debt.

- Frozen `HousingLedger` source comparison: a bounded round-robin selection of outstanding household debt uses a derived ordered index maintained in the same install/remove reducer as the liability and per-tower index. Do not copy the liability into an independent payment queue or retire a still-unpaid account to reduce scan cost. Exact amount and original creditor remain authoritative; selection does not pay or create new debt. The corresponding treasury housing event is bound to the household generation/revision (see [exclusive treasury record](../economy/001-4-treasury-rebind.decision.trace.md)). Source-only implementation boundary; physical settlement and full lifecycle remain subject to the existing acceptance conditions.

- Historical I0.14b implementation: relocation blocks competing *new* schedule/recruitment/service/hotel/search/cash admissions; an existing visit or custody obligation may finish. An already pending Office lifecycle takes precedence over waiting Condo relocation, and new Office admission is rejected during Condo move. This is a bounded implementation ordering, not a new game-wide priority or all-combination liveness proof. A blocked family member does not freeze unrelated members/towers. Physical key return and payout proof remain necessary; the existing debt and denomination/capacity owner handles partial payout, not the relocation driver.

## Basis

D1 §14. [Reception key interaction](../reception/001-4-key-interaction.decision.trace.md) and [person identity](../people/001-1-identity-and-employment.decision.trace.md).

## Consequences

Durable case and economic business keys prevent duplicate effects. Distinguish responsibility transfer from physical arrival and separate full Condo refund on Disable from price difference on voluntary direct move.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 551–564.
- Historical `I0.14b-DOMANKONTRAKT.md` — SHA-256 `4bf4a7832f99faf8390349fab5808664df7b94acf24cb4a0340bdee692f9b744`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-rooms.trace.md](001-rooms.trace.md)
  - Value: 4lzLYCnquB9SuwRkQd_9REvowxH9upT7FWAXcFy9164

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: FPn92xWTb0QyuI4qgTGGWbfIAB9uLRRGlhhU_5ghOVM