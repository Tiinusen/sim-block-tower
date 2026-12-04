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
  - Created At: 2026-12-03 13:43:11
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Reception stations and administration
  - Status: ready/local

---

# Reception stations and administration

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Reception stations and administration

- Provide three staffed stations: leasing/keys, cashier/trade, and maintenance/service. PoC job labels are not binding.
- Provide four phones and four call bells (one at each staff station and one at the player position). All phones share one logical exchange and incoming queue. Retain the proven bell interaction where compatible.
- Provide one computer for economy, statistics, overview and membership requests. A towerless player may apply but gains no rights until the current administrator approves. Only the current administrator has the extra approval/rejection/removal menu; approved members have full ordinary access but not that menu. A player belongs to at most one tower until membership explicitly ends. Departure of an administrator does not end the tower; succession follows D1 §20. Logout is not resignation. This computer is distinct from the host Admin Tool.
- Provide separate blue Yellow Alert and red evacuation buttons, and separate physical key-return and key-issue stations. Prefer a paginated Minecraft-style inventory for keys over a large button form.
- The PoC contains a registered reception printer model/collision shape (`ReceptionPropBlock`, `SimBlockTowerMod`), but no verified printing mechanism; it may be scenery, not a required printer workflow.

## Basis

D1 §3.1 fixes the station responsibilities and explicitly limits the printer reference.

## Consequences

Avoid creating extra authorities or rights from UI affordances. The [telephony rules](001-3-telephone-exchange.decision.trace.md), [key rules](001-4-key-interaction.decision.trace.md) and later security/economy artifacts own their behavior.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 119–135.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-reception.trace.md](001-reception.trace.md)
  - Value: PirEwRofDYUdI0d33_o5SsUecMHrlMKC1Z3ELee1DKc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: GYlv6Ji2gX7wU7k2gq3QXns60N7ABs0LVlOTA81iMgw