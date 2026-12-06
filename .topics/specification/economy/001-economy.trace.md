# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.project.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/project/tiinex.project.v1.schema.md)
  - Created At: 2026-12-03 13:38:29
  - Trace: [001-sim-block-tower.project.trace.md](../../001-sim-block-tower.project.trace.md)
  - Origin:
    - [relative](../../001-sim-block-tower.project.trace.md)
- Current
  - Current Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:07:37
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Economy
  - Status: ready/local

---

# Economy

## Current Read

The game preserves physical money, inventory and a shared treasury per tower, with a durable accounting trail rather than a second spendable balance. Expected service, actual service, obligation, transported money, deposit and liability are different. Actual lack of transport/service explains reduced income instead of arbitrary global penalties.

## Design Direction

[Revenue and settlement](001-1-revenue-settlement.decision.trace.md), [cash transport](001-2-manager-cash.decision.trace.md), [currency and access](001-3-currency-transfer.decision.trace.md), [exclusive treasury](001-4-treasury-rebind.decision.trace.md), [evaluation](001-5-evaluation-noise.decision.trace.md), [compensation](001-6-arrest-compensation.decision.trace.md), [balance reference](001-7-economic-balance.decision.trace.md) separate shared mechanisms. Cashier and player trading are distinct use cases. A reference price is not approved balance.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-sim-block-tower.project.trace.md](../../001-sim-block-tower.project.trace.md)
  - Value: zv86zeSCSC6GNhJ2yn77RTuCblZ7LVOHag1ldGChpqk

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: xH_4llCjGJHwu4uAWwAhB4pk6a-rjZNABaoMvrFMvRs