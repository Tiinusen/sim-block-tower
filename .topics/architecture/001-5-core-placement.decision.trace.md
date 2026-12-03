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
  - Created At: 2026-12-03 13:43:52
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Core placement technical contract
  - Status: ready/local

---

# Core placement technical contract

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Core placement technical contract

- `TowerRegistry` remains the sole CoreIssueId/activation authority and retains all-issued Autostart. Authenticate right-click operation with CoreIssueId, expected revision, actor and canonical global target cell. Verify site, claim and permission; save exact restorable prior blockstate and necessary data before the WorldMutationGateway attempt. No separate vanilla break/drop.
- Bind the verified marker and immediately opened dialog to the same operation/revision. Confirmation registers only verified placement; stale dialogs are rejected. Cancellation leaves only a recoverable provisional marker, not active economy.
- Relocation is a durable saga restoring the old cell and creating the new marker, protecting both physical claims. Never treat two markers as authority. Restore only if marker, ownership and revision match and exact source data can materialize without duplication; uncertain block-entity/custody or foreign edit is a local conflict, not blind restore.
- Autostart or host Start cannot activate a Core with unresolved physical move. On manual Start safely unwind unregistered/cancelled establishment without permanently locking other legitimate towers. After verified registration/activation, consume or invalidate the item ID according to the product phase, remove reachable copies and deny/remove remaining copies upon access. Reload, unknown outcome and duplicate click rebind the same operation without duplicate tower/block/drop.
- This technical contract is an open product adapter boundary in the baseline, not a new implementation or native acceptance.

## Basis

A1.12 §3's specific foundation-shovel contract applies D1 §2. [Provisional placement](../tower/001-2-provisional-placement.decision.trace.md), [Global Start](../tower/001-3-global-start.decision.trace.md) and [late tower rules](../tower/001-4-late-towers.decision.trace.md) own product behavior.

## Consequences

Reuse the existing journal, claims, world mutation and TowerRegistry owners. Exact end-to-end verification is still open; do not create an alternate Core identity model.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [TEKNISK-DESIGN.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 64–65.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 83–111.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: X1k_5w5bz3P6IelC6_TIWvdo-mPDAGwSPAExg7nXnxo

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 4D8XV1fHf-yW9EcGQNOPtweYhvnH9G0pAwSQRlSyy_0