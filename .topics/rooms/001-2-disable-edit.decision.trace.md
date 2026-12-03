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
  - Created At: 2026-12-03 14:00:52
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Disable, vacancy and controlled room editing
  - Status: ready/local

---

# Disable, vacancy and controlled room editing

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Disable, vacancy and controlled room editing

- Authorized explicit Disable of leased business/Condo ends old tenure immediately, cancels new visits/staffing for that operation, permits existing visitors to leave, starts responsible key holder return and actual household move-out. Not a pause with retained contract; not lift Disable. Person/household jobs and identity persist, travel may block and return is not fake. Preserve room ID, type and last approved design; old contract never reappears automatically.
- Only vacant room in separate authorized edit mode can change editable cells without Maintenance competing. Pending edit persists through logout/reload; unauthorized damage still recorded, protected outer shell, corridor/transit and special systems retain rules. Do not absorb sabotage into new reference. Manual designs need approved reference before internal restoration.
- Finish edit is bounded validation of actual functional requirements, registered volume, protected boundaries, service points and real access, not tower rescan. If valid register new design revision for Maintenance, room eligible for NEW contract/sale; operation starts only after actual responsible arrival. If invalid remain editing with understandable report, retain previous reference and ID. Saving reusable variant separate from this room acceptance.
- Condo separate Disable repays original whole sale price, same as ordinary departure; even empty treasury does not prevent move-out, unpaid amount durable liability to prior holder settled when funds arrive. Separate damages/fines not silently netted. Physical refund details open. Exact disable/edit UX and abandoned concurrent edit policy open.

## Basis

D1 §§6.2,9,14. Room Disable does not exist in PoC; new normative product behavior.

## Consequences

No duplicated ownership, keys or refunds; economics will own the accounting transaction. Explicit termination is different from direct relocation.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 253–253.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 333–349.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 547–550.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 561–561.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-rooms.trace.md](001-rooms.trace.md)
  - Value: ZTudolu5eCBq-O9C-AlQtEz_SMuLOadbsFBo7JY6sSE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: bFgtC_3_r6Lv1ZgSKh_ys79oEN7_ZAzuVsnDEQSOExo