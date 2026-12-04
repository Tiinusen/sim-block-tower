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
  - Created At: 2026-12-03 14:07:40
  - Authors: Forge (ChatGPT)
  - Why: Complete exact source-delta review and maintain one semantic owner; preserve historical limitations without implementation.
  - Summary: Manager CashLot transport and serialized cashier service
  - Status: ready/local

---

# Manager CashLot transport and serialized cashier service

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Manager CashLot transport and serialized cashier service

- CashLot binds unique lot/revenue IDs, tower, room/contract, exact currency value, due, carrier PersonId, transport/service ID, revision and durable state. Earned/Due → AssignedToManager → Carried → ReceptionQueue → CashierProcessing → Deposited, or DroppedOnDeath → RecoveredOrLost/reconcile. One authorized representation/custodian at a time; original amount equals received + outstanding/lost disposition. Uncollected lot remains local pending, not drop from manager who never collected it. Active authorized living manager travels using common Trip/Movement/Lift and real queue, not cash AI. Arrival at F0 is not cashier arrival.
- One service position, at most one active manager visit, about 3–4 REAL active server seconds per visit, can combine own lots, not other people. Actual F0 queue, fair access with player trades, no second service capacity or open-menu indefinite mutex. Dead/missing/busy cashier, full chest or route blockage → visible wait and no free credit; no warp/sleep shortcut or hardcoded ticks as new rule. Persist acknowledged active elapsed service across restarts; measure lag in actual engine. Theoretical 300–400 visits per 20-minute Minecraft day before movements/trades/lag is arithmetic, not measured throughput or final schedule. Stagger periods or consolidate legitimate lots, never instant phantom cashier.
- Pre-final-receipt genuine death on journey, in queue or during service creates one pending actual cash drop at death location for carried outstanding value; key is separate. Postreceipt death cannot drop same lot. Unload, relocation, manager change, Disable, login/logout not death. Unsafe world/item observation retains durable DropPending; unknown commit fenced. Simultaneous service/death serialized by same lot revision, exactly one winner. Interrupted nondeath service returns to defined waiting phase.
- Validate actual stack transfer and consume transport claim at one unique durable receipt; no assumption of atomic cross-storage commit. Inject failures before/after pickup, start, death midservice, credit before consume, consume before durable commit, unload/restart. Unknown → PendingReconciliation. NeoForge LivingDropsEvent bug fixed 26.3.0.21-beta; 26.3.0.103 does not prove own inventory/CashLot drops. Need real killed NPC and exact item evidence.
- Computer distinguishes earned/uncollected, carried, queued, processing, deposited/spendable, lost/reconcile and explains route/staff blockers. Optional short nonpickable coin flight/sound after unique verified transfer, not effect owner, can be absent offscreen. Free physical money on ground may be picked up and spent, no hidden owner; voluntary later return is new actual deposit, never automatic income.

- Historical OfficeCollector source variants distinguished the pickup from the later delivery/service state and checked original manager/job-generation custody before advancement. Reuse this separation through the shared collector, not a second office-specific trip owner. A manager with uncollected or non-spendable local value is not proof of carried coins; wait/reconcile on missing or stale authority, and never round a sub-denomination amount into a new physical payment. Final transfer and remainder semantics remain owned by [currency transfer](001-3-currency-transfer.decision.trace.md).

- Historical collector selection makes an active office's next authorized microstep, not another income source. An office leaving the active index still has its existing cash, key and recovery obligations; the selection index may not erase them. A transient selection cursor is not a claim. PROCESSING after restart or participant/observation invalidation has no valid old live service window: explicit no-transfer reconciliation and a new legitimate service interval are required. A local domain refusal is WAIT with cause, not success; unknown errors are not swallowed. A service-window query is readiness only. Carry the original lot and transfer identity through the ordinary settlement boundary.

- Frozen collector adds closed-lot recovery to the shared cash chain: no new pickup on a closed source; ASSIGNED can cancel only with no-transfer proof, CARRIED/QUEUED can continue legitimate settlement, PROCESSING needs a fresh service window, DROP_PENDING/RECONCILIATION retain recovery ownership. Current carrier/job authority and actual body are required even if the room closed. Earlier Office-only source is not an alternate collector for services.

## Basis

D1 §§18,18.4–18.5, §11; A1.12 §§4,5D,10.3,10.6. `ManagerCash`, `OfficeCollector`, `TreasuryRecord/Access` current core uses 70 ordinary ticks, not native real-duration proof (IMPLEMENTATION §6).

## Consequences

Physical transport/actual service cannot be optimized away. [Treasury](001-4-treasury-rebind.decision.trace.md) controls loaded and qualified offscreen receipt. Manager death and key loss preserve separate asset lifecycles.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 857–865.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 930–934.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 939–943.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 960–976.
- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 217–224.
- `IMPLEMENTATION.md` (historical source locator) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 74–76.
- Historical `I0.5b-DOMANKONTRAKT.md` — SHA-256 `7cac177baf8ad7bbb8b9aec0c9558c3239619a3621b602127fe955d2151175ac`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `I0.8a-DOMANKONTRAKT.md` — SHA-256 `24f1367d5b47b74b907709aeedfc82e114512b32f48c21199958e4e8769ee2bb`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `I0.8b-DOMANKONTRAKT.md` — SHA-256 `47954059117f4d6bb6655efe0122bb5b2d03b932b518e2e781386738dc9153da`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `OfficeCollector.java` — SHA-256 `49aeef959964872bb5d800fad48b3b214b56df6c8a258a80576bd27426677f99`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `OfficeCollector.java` — SHA-256 `d5508426da8fd4bfe59daf02879e3ea61dc6902f3e82be162f8776daf8b0db57`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-economy.trace.md](001-economy.trace.md)
  - Value: _-4sUlTScGSw5LO_LeBWtVVtX3ToKj7IKScNRUG872w

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: zm0K-qrg46y2_jFikKD9PMGh8DdYmNUy7aYo5Z0MsSY