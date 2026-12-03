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
  - Created At: 2026-12-03 16:23:47
  - Authors: Forge (ChatGPT)
  - Why: Consolidate and correct an unaccepted migration candidate against exact frozen D1 clauses; independent review remains pending.
  - Summary: Physical currency, free possession and registered chest transfers
  - Status: ready/local

---

# Physical currency, free possession and registered chest transfers

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Physical currency, free possession and registered chest transfers

- Preserve actual PoC physical gold coin 1,000 and note 100,000, common chest, ordinary player inventory and cash exchange. No new exchange rate, no duplicate ledger/item spendability. Remainder 1–999 is marked NONSPENDABLE local claim until legitimately aggregated into representable denomination; no rounding/free credit or fabricated small coin. Test 999+1, 1999+1, 100000 note, full chest/empty inventory, double click and reload during exchange. Historical 200000 starter amount not new final budget. PoC CoinTender/physical assets and cash sounds may be reused with current authority, not a second balance.
- Physical possession after actual pickup/withdrawal belongs to player, freely usable without hidden ownership. Lost manager transport is recorded once; dropped cash pickup does not itself trigger automated chest alarm or new revenue. Actual registered chest withdrawal reduces treasury and adds same value to recipient exactly once. Verified withdrawal by NONMEMBER triggers immediate one idempotent Security event with cashTransferId, amount, registered source chest, last known withdrawal position and player, without requiring a witness. Denied attempt or opening alone no alarm. No magic refund, forced return or cancel of completed lawful transfer. Chest break separate: actual destruction removes available contents, no duplicate respawn, actual drops freely pickable; no new automatic withdrawal alarm just for break, other witnessed incident/repair rules apply. Even an empty chest sabotage remains recorded for damage and repair.
- Registered controlled chest appears/behaves like ordinary chest where safely supported. No global scanning of unobserved vanilla chest or nearby player inventories. Normal click, shift, drag, number keys, cursor, simultaneous menus, hopper, capability/external mod, destruction require exact controlled actor/operation transfer with observed actual change; deny unsupported path on this registered chest only. Verify permission, identity, amount/capacity, conservation, and exact item movement, not GUI open or totals alone.
- Minimum product evidence: member withdrawal no alarm, outsider retains money plus single alarm, denied no theft, full chest no manager credit, death before/during/after receipt, break/unload midtransfer, separate automation path no bypass, plus denomination/reload. Unknown effect fenced, no double spend. No periodical normalizeTreasury reshuffle while menus/hoppers open. No PAPER envelope or cosmetic receipt scan as payment authority.

## Basis

D1 §§18,18.5–18.6; A1.12 §§5E,9.3,10.1–10.7. Older chest adapter hypothesis superseded by selected record/marker method, see [exclusive treasury](001-4-treasury-rebind.decision.trace.md).

## Consequences

Cash event, transfer and incident IDs remain distinct. Existing historical source is UX/reuse evidence, not proof of actual production currency. Private chests and buried treasure are outside this automatic alarm boundary. No general inventory surveillance or global block immunity.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 863–865.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 974–974.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 979–997.
- [TEKNISK-DESIGN.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 92–92.
- [TEKNISK-DESIGN.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 152–160.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-economy.trace.md](001-economy.trace.md)
  - Value: xUqchpT-nCe16k1XxLv8D3YcG62sWMr4CGVU0992mlc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: kD69JXhIGHWNVuoHkAQBXnmBq8zk2gjmA1XZG6yuADU