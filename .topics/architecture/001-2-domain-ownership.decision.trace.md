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
  - Created At: 2026-12-03 13:43:47
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Single domain ownership
  - Status: ready/local

---

# Single domain ownership

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Single domain ownership

One authoritative owner per concept; named design components below describe responsibility rather than an instruction to create another class.

| Concept | Design responsibility | Allowed / forbidden boundary |
|---|---|---|
| Global Start, Core allocation and membership | Revision-ordered server lifecycle/Core/tower authority (`TowerRegistry` in the current core) | Serialize first Start, late issue, shovel lifecycle, provisional placement revision and members; no block/item/client authority. |
| Room, floor, roof, shaft AIR, land volume | Dimension-wide SpatialClaimRegistry | Canonical 3D conflict and claim revision; not a world writer. |
| Approved blueprint/diff and work | ConstructionPlan / RoomRegistry | Plan, revise, partial/replan; no direct physical write or overwrite of registered rooms. |
| Actual world cell | WorldMutationGateway | One ordinary writer, compare/write/readback with revision and permission; no new operation on ambiguous or quarantined cell. |
| Short next-step resources | ResourceCoordinator | All-or-none nonblocking acquire of simultaneously safe resources; no short lease while waiting for another domain command. |
| Physical life/fall protection | Scaffold/Fleet/Inventory resource owners and safety fences | Hold until actually safe release; not TTL, closed process or unverified death callback. |
| Person and active body | PersonRegistry + binding adapter | Monotonic generation, PersonId/UUID verification; no duplicate because old chunk is absent. |
| Movement | MovementController for active person; Trip owns purpose | Server-authorized path and physical receipt; no competing vanilla wander or timed ARRIVED. |
| Lift | Fleet dispatch, cabin controller, dock handoff | Fleet grants shaft permits, dispatches and owns capacity/dock safety; request is not grant. |
| Money/cashier | Economy ledger/CashLot and cashier/inventory transfer port | Unique lot, actual transfer and service queue; no credit from animation, paper NBT or future service. |
| Calendar/schedules | CalendarScheduler and domain occurrence keys | Deduplication, sleep barrier and due-index fairness; no `/time` invalidation of idempotence or short leases. |
| Recovery | ReconciliationCoordinator with affected owner | Classify local uncertainty, keep raw observations; no global reset or new truth owner. |

Current implementation uses `SimulationRoot` with 46 frozen modules, accepted predecessor manifest prefixes 6,8,11,15,19,21,25,28,30,33,36,37,40,41,43,44,45; no implicit prefix migration or downgrade guarantee. I0.18zk names actual owner classes in the source map; not every design-named port is already native-complete.

## Basis

A1.12 §2 and IMPLEMENTATION §§1–2. The former gives authority design; the latter records actual implementation at the baseline.

## Consequences

Keep coordination in existing owners. Domain-specific implementation mapping needs further migration and code checks; no duplicate conceptual owner is authorized. Read affected owner and resource contracts before changes.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 11–27.
- `IMPLEMENTATION.md` (historical source locator) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 5–27.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: jOedJA1ULkhtiMMiYooDUTIRtLeOu242d1VdwOMChtE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: ZlTH03l1wMjnBH6wflAwog3XSLBD70JKPTTjkU1OihE