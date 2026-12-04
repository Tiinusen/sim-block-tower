# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:29
  - Trace: [001-construction.trace.md](001-construction.trace.md)
  - Origin:
    - [relative](001-construction.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:41:25
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Order-independent spatial plan composition
  - Status: ready/local

---

# Order-independent spatial plan composition

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Order-independent spatial plan composition

- SpatialClaimRegistry owns canonical 3D intended material, explicit required AIR, transit/door/sweep/egress/service volumes and support edges. Workspot is temporary; actual ScaffoldSupport has own revision and users; structural dependencies are neither cosmetic nor satisfied merely by a planned floor. Include dimension, TowerId, plan/revision, claim kind, bounds/cells, material/AIR, expected revision, policy and protection. Global overlap checks across towers; no TowerId trick to create two claims on one cell.
- Quote/Project → Paid/Planned → committed reservation → ready or blocked dependency → leased microstep → physically verified → completed. Validate reservation/protection/material diff before payment; persist PlanId/OperationId and claims before action, check permit/revision/body/ownership before write and read back; unknown commit fenced. Later changes are explicit compensation/diff, not ledger edits. A room can be planned before roof; operation requires actual functioning room/route.
- New valid room/transit supersedes only affected planned shell cells; later general shell cannot fill protected air, service, doorway, corridor, occupied/egress or shaft volumes. Previously BUILT material requires approved demolition/change with cost; no silent AIR replacement. Old plan loses write rights only for superseded cells; remaining legitimate work continues. Reuse correct material when switching partially demolished Office to Condo; keep RoomId/Lease lifecycle separate.
- Acceptance: roof then room before completion, room then roof, roof then lift, lift then roof, room vs room/stair/escalator based on real disjoint 3D volumes not only X, authorized actual matching player cell vs external divergence, partially demolished room type switch, restart mid-roof/shaft. Check shared walls, actual support, ingress and independent crews. PoC R7.79 only proves its roof/lift cases; generalized native product composition remains open.

## Basis

A1.1/12 and D1 §§6–10,21.3/21.14. [Order ownership](001-3-order-cell-ownership.decision.trace.md) governs order lifecycle; [physical resources](../architecture/001-3-physical-resources.decision.trace.md) governs global keys.

## Consequences

Treat planned volume, authorized order and actually built cell as distinct facts. Avoid latest-order-wins global policy; never overwrite unfamiliar inventory or active cabin.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `12-ORDEROBEROENDE-RUM-TAK-TRANSIT.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/12-ORDEROBEROENDE-RUM-TAK-TRANSIT.md`, lines 1–40.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1379–1390.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1675–1694.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-construction.trace.md](001-construction.trace.md)
  - Value: M_xOzYEDlpepoV7G6oR7mcVkmz16vWVqmFLjZYyl0GE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: WJ51-z-Q08X5pAxnqVtG1aMYliDfm7nS1uHGj66vcFU