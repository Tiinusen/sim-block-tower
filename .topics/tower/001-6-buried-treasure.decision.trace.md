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
  - Created At: 2026-12-03 14:11:14
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Physical buried treasure on new land purchase
  - Status: ready/local

---

# Physical buried treasure on new land purchase

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Physical buried treasure on new land purchase

- Each genuinely newly owned ground purchase may yield one durable chance outcome based on new area/standard parcels, not number of clicks. Save result/finding ID once; never reroll old purchase or create on unowned land. Original dialogue-only automatic cash bonus is explicitly rejected.
- Place actual wooden chest containing recognizable physical mod gold coins (reuse PoC item if appropriate) in prepared, unexcavated dirt under new land across registered X and full active Z width (17 blocks in PoC only). Complete earth preparation first. Only the bounded prepared dirt volume, not arbitrary deeper geology, rooms, shafts, inventories, foreign construction, bedrock, lava or visible surface. No hidden second payout when no physical chest.
- Actual digging/opening/taking coins is reward. Breaking or emptying chest, re-buy, unload/reload or crash cannot generate extra loot. Chance, amount and optional maximum finds unresolved; no evidence for exactly one or two.

## Basis

D1 §16.5 and historical manual/FAQ references.

## Consequences

Apply durable purchase event and [world effect contract](../architecture/001-4-durable-operation.decision.trace.md); preserve legitimate conflict.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 705–718.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-tower.trace.md](001-tower.trace.md)
  - Value: IpwReTIt7GNc2N9lbndBPzpuvfVmuUd9qR3s9Zfjjp8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: TDZwj0Ji7m-4F52s5EXWMeyyTMLdm2dlLGtGKdMCDss