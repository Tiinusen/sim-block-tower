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
  - Created At: 2026-12-03 14:07:43
  - Authors: Forge (ChatGPT)
  - Why: Consolidate exact historical source-body comparison into the existing domain boundary; no new implementation.
  - Summary: Exclusive treasury record and physical rebind protocol
  - Status: ready/local

---

# Exclusive treasury record and physical rebind protocol

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Exclusive treasury record and physical rebind protocol

- A1.12 chose TreasuryContainerRecord as sole valid inventory backend across loaded/unloaded; identity/presentation marker BE must not serialize a second spendable inventory. EconomyLedger owns unique claims, RevenueEvent/CashLot/deposit and reconciliation; inventory adapter owns current physical transfer, Security consumes actual outsider event. ContainerId global (serverWorld,dimension,registeredPhysicalPos,registrationEpoch), tower is ownership metadata, not distinct key for same physical position. Monotonic record revision separate from materialization generation. One active TransferId per relevant lot/container revision; short leases released when safe, uncertain physical treasury fence retained locally.
- REGISTERED_UNBOUND → OFFSCREEN_AUTHORIZED if actually absent/qualified, or REBINDING_BLOCKED on load. Rejoin closes ALL menu/hopper/automation paths before access, no new record transfers; valid readback/generation/lot-ledger/marker → LOADED_EXCLUSIVE; unknown stacks/ACK/access bypass → RECONCILIATION_REQUIRED. No older BE snapshot overwrites current record, no blind rewrite of unknown physical stack. Unload close transfers/drain or reconcile in-flight then checkpoint before offscreen. Old menus/events/capability cannot act; same generation/attempt checks. No assumption on onLoad before hopper/other mod. Fail closed from constructor/access path, queue observations for safe tick. Other towers proceed.
- Offscreen deposit only after legitimate logical manager trip, real service, capacity and exclusive method qualification; TreasuryRecordReceipt is separate from loaded physical inventory receipt but same one CashLotDeposited. Before production acceptance, pending/reconcile (no credit while old copy spendable). Full chest same BLOCKED_CAPACITY; death and service competing same revision. Early callback/unknown save ordering, old BE newer record and reverse, stale response, destroyed chest, cursor/withdraw interrupted and outsider alarm require explicit cases. No force load or common mutex over open menu.
- NeoForge 26.3 ResourceHandler<ItemResource>, Capabilities.Item.BLOCK, RegisterCapabilitiesEvent, invalidation and AbstractContainerMenu/Container are version-specific integration leads, not proof all paths closed. Prior A2 PrivateTreasuryBE avoided Container/capability and used ObservedChestMenu; old saveAdditional saved emeralds, do not port that second backend. A1.11 central session record/marker and actual shift click/hoppers proved bounded normal unload/rejoin only. Current native currency, actual manager and all real menus/death/save/restart/two client/full chest/destruction not proven; M1.3 loaded chain, M2 normal offscreen, later abrupt crash separately. If any legitimate transfer path cannot be safely reconciled, method fails; escalate genuine product/design tradeoff rather than events workaround.

- Frozen `TreasuryRecord` source comparison: separate exact withdrawal, lot-credit and housing-settlement events from generic transfers. A withdrawal selects actual server-owned slot counts at the expected inventory revision (old receipt identity is not a new transfer), rejects duplicate/invalid/insufficient selections, and validates recomputed amount during replay. The generic transfer event cannot stand in for exact withdrawal. Access guard is installed once by the owning composition; an old default-allow or pre-guard candidate is not permission to bypass quarantine. Lot credit must be paired with the original lot's terminal settlement, housing adjustment with the matching household/generation transition, and outsider withdrawal with the matching actor/marker/security effect in the same frame. `TreasuryAccess.alarm` was exposed for composition, not a second alarm authority. These are local record/transaction facts, not actual player inventory or native transfer acceptance.

## Basis

A1.12 §§5D,10.1–10.7,13.4,15.2; supersedes earlier blanket physical-only deposit hypothesis. [A1.11 evidence](../verification/001-6-a111-method.evidence.trace.md).

## Consequences

No duplicate storage authority. [Currency transfer](001-3-currency-transfer.decision.trace.md) defines product semantics. No final production activation claim from session probe.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 90–90.
- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 178–260.
- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 370–376.
- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 406–408.
- `IMPLEMENTATION.md` (historical source locator) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 74–76.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-economy.trace.md](001-economy.trace.md)
  - Value: _-4sUlTScGSw5LO_LeBWtVVtX3ToKj7IKScNRUG872w

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: Z_9PfHIN-KzQnzr4mImLVxVdbE4j9Fu_k-xS0Z3nlSk