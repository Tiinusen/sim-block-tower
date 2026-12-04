# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 16:23:47
  - Trace: [001-3-currency-transfer.decision.trace.md](001-3-currency-transfer.decision.trace.md)
  - Origin:
    - [relative](001-3-currency-transfer.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 19:38:17
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Cash transfer intent and independent save epochs
  - Status: ready/local

---

# Cash transfer intent and independent save epochs

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Cash transfer intent and independent save epochs

- Before transfer, reserve exact value and source/destination revisions under a durable CashTransferIntent: transferId, optional lotId, container identities, denomination and amount, actor, ledgerClaimId, phase and evidence chain. A competing operation cannot spend the reserved claim. Same ID and payload replay recorded result; changed payload CONFLICT. Verify source and destination against expected actual change and legal entitlement before spendable balance changes.
- Recover by observing journal plus each reachable inventory, classifying ObservedPre, ObservedPost, Mixed/Quarantined or Unknown/WaitForCarrier. Pre does not authorize reminting, post does not authorize paying again; never infer missing offline contents, force-load to settle, or credit an unverified physical copy. Scope fence to affected claim/container. Local ResourceHandler rollback/commit is not atomic disk persistence across inventory, chunk and journal.
- Test destruction/despawn, hopper, full chest, split/merge, shift click, death/drop/pickup, logged-out recipient and external mod paths with actual identities and conservation. Preserve free possession; no blanket tracking or block protection. Compare candidate A controlled treasury, B claim/token with split/merge, C hybrid against actual adapter evidence. The later [exclusive backend](001-4-treasury-rebind.decision.trace.md) selects the registered-content method; these comparisons are design history, not three current competing implementations.
- D1 model counterexample: 3 amounts × 8 independently saved source/destination/journal snapshots = 24, 12 duplicated or lost physical value; all 12 QUARANTINE. Not a NeoForge bug measurement. Keep that falsification distinct from an actual abrupt crash. A1.8’s separate treasury durability counterexample (`VERIFIERING/A1.8-treasury-durability-counterexample.py`) demonstrates that two separate persistence surfaces can each look consistent while the player already has the withdrawn money. A1/A2 private-treasury raw exports were not independently preserved in A1.12; their reported ordinary menu/hopper results do not prove offscreen G-U5. Full abrupt process-kill evidence follows normal unload/rejoin unless the adapter already leaks in normal reload. Denomination/rest and alarm semantics remain in [currency transfer](001-3-currency-transfer.decision.trace.md).

## Basis

D1 §§21.19,21.23 and A1.12 §§10,12,13.4. Later exclusive rebind decision controls the implementation candidate. The original model and its assumptions remain preserved.

## Consequences

No extra ledger or physical inventory authority; journal and treasury owner must compose with actual carrier observations. Do not claim crash-safe payment from local handler transactions or normal save/reload.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1767–1782.
- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 174–177.
- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 328–336.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-3-currency-transfer.decision.trace.md](001-3-currency-transfer.decision.trace.md)
  - Value: Nqss-tS8Dds9sBcL2qxX_ZxTe0Iy9c7aSSd02HWsLxo

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: AJ_SD-2nRMoWMaP8nrQ-7yRxeKKcODBp1wXtBN4R6Nw