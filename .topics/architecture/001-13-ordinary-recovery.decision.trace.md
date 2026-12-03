# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:43:44
  - Trace: [001-architecture.trace.md](001-architecture.trace.md)
  - Origin:
    - [relative](001-architecture.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:24:14
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Safety, liveness and recovery ownership
  - Status: ready/local

---

# Safety, liveness and recovery ownership

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Safety, liveness and recovery ownership

- Restart verifies schema/operation ID and owner revision, identifies pending effects, reacquires exclusive safety conditions. Observe actual world only when qualified. Retry original effect only on safe comparison, else local Blocked/NeedsReconciliation. Resume next domain step only on actual receipt or expressly permitted certified logical outcome. No timeout, rendering, schedule or intended state as physical proof.
- Safety and liveness separate: quarantine can prevent a duplicate but permanently block progress. Record affected resource, actual reason, responsible owner and reproducible reevaluation condition; human intervention if genuinely necessary explicit, not hidden in infinite retry. Independent resources/towers continue.
- Same resource identity and generation for body, key, lot, car, cell. Durable safety fence remains until positively safe release, not expiration of short scheduling lease or lost callback. Fresh observation after async ACK; vanilla external callbacks not broad bypass. Never issue new operation to make ambiguous original disappear.
- No ACID claim over SavedData, entity/inventory, BE and chunk saves. Native inventory transaction commit not cross-disk commit. External freely copyable item/unsupported transfer can exceed adapter guarantee; qualify limits, block unsafe path or escalate genuine product tradeoff. Protect registered treasury before access after rebind; no blanket crash guarantee.
- Preserve positive and negative cross-domain scenarios as scoped acceptance, not one model per table row. [Physical resource contract](001-3-physical-resources.decision.trace.md) governs permits.

## Basis

D1 §§21.0d–h,21.12, A1.12 §§6–8,12,16; earlier design review not runtime evidence. A1.11 chose record/marker method within scoped evidence, not universal crash safety.

## Consequences

Technical recovery retains actual owner and original obligations. If safe stop cannot be recovered it remains an open product defect.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1171–1198.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1234–1254.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1612–1647.
- [TEKNISK-DESIGN.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 94–127.
- [TEKNISK-DESIGN.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 328–336.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: X1k_5w5bz3P6IelC6_TIWvdo-mPDAGwSPAExg7nXnxo

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: nzz1Pe-WvNJ9DRfOhqBY7zZlJ0PyORrb6z4o57aBpiA