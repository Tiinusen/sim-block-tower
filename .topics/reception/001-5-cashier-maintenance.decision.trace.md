# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:43:10
  - Trace: [001-reception.trace.md](001-reception.trace.md)
  - Origin:
    - [relative](001-reception.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 16:23:46
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Cashier and maintenance funding
  - Status: ready/local

---

# Cashier and maintenance funding

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Cashier and maintenance funding

- The cashier trades Minecraft resources for tower currency and offers materials used by rooms; prices and possible vanilla-trade server settings belong to economy. The same cashier also accepts physical business cash under [manager cash transport and serialized cashier service](../economy/001-2-manager-cash.decision.trace.md); no extra reception service capacity.
- The reception hosts the registered common chest; its item possession, authorized transfer, exact unauthorized-withdrawal trigger and no-magic-refund rule belong to [physical currency and registered chest transfers](../economy/001-3-currency-transfer.decision.trace.md). Private chests and buried treasure are not implicitly monitored.
- The Maintenance villager accepts mod gold coins by physical trade into the separate durable repair budget. [Budgeted maintenance](../services/001-1-maintenance.decision.trace.md) owns repair eligibility, corridor clearance, insufficient funds, the exceptional reception/entrance repair debt and debt repayment. The reception station is not a second budget or work scheduler.

## Basis

D1 §3.1 specifies cash trade, physical withdrawal consequences and maintenance funding. D1 §§17–18 own the wider security/economic rules.

## Consequences

Keep physical item custody, legal tower membership and economic accounting distinct. The [exclusive treasury backend](../economy/001-4-treasury-rebind.decision.trace.md) and linked maintenance/manager contracts control those effects; the reception interface must not introduce another owner.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 137–142.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-reception.trace.md](001-reception.trace.md)
  - Value: PirEwRofDYUdI0d33_o5SsUecMHrlMKC1Z3ELee1DKc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 98Pg5PCn4Nnky9Xc75Y5-nfZfiDIBNwcMD7s_2xqtiw