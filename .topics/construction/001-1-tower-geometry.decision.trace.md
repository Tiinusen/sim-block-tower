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
  - Created At: 2026-12-03 14:00:30
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Tower geometry, floor bounds and land preparation
  - Status: ready/local

---

# Tower geometry, floor bounds and land preparation

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Tower geometry, floor bounds and land preparation

- Fixed corridor orientation and opposite observation facade; floor shapes/heights may vary. Each tower has own origin, Core, F0 Minecraft Y and actual reachable external entrance. Different towers need not share Y/orientation or flat terrain. Logical geometry owns inside/outside, boundaries, corridor, support and connections; not a scan of unfinished blocks. Build zone governs ownership and known links, not invisible physical walls. Multiple anchored tower bodies with skybridges allowed; no blanket equal floor length. No free-floating ordinary rooms, but stairs/bridges may be laterally anchored. All blocks must lie in authorized zone. Rooms, corridor, facade, floors/roofs and openings remain separate logical components even with shared cells; floor survives partial damage/remodel.
- On verified purchase, prepare only newly acquired footprint across full registered template width, from one floor step below currently lowest floor to one above highest. Below F0 approved volume becomes dirt; from F0 approved volume becomes air. Actual diff only. No bedrock, dimension limits, protected builds, inventories, active lifts, other claim overwrite; present conflict and refuse or require separate explicit authorization. Natural hills/vegetation/caves in allowed volume may be normalized. Outside/deeper/higher unaffected. Prepared state is durable; subsequent room purchase, edits or reload never reset earlier cells. Later adjacent new floor band may be prepared once on already-owned land, not repeat purchase preparation.
- Purchase/zone first, preparation second, hidden treasure placement third (never erase new chest). Stable operation ID, finance and bounded world writes/readback/recovery. PoC 17 Z depth, 5-block floor step, 3-block room clearance, X length, F0 lobby are references only; actual template and dimension limits determine height; 100 floors is a site-probe comparison, not startup minimum. Open: precise final band geometry, order coordination, exception UX and pending preparation display.

## Basis

D1 §§5–5.1 and tower startup rules; [tower establishment](../tower/001-tower.trace.md).

## Consequences

Use template-derived geometry and world mutation authority. Treasure rules belong to service/treasure subject; do not implicitly normalize the full world height.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 193–235.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-construction.trace.md](001-construction.trace.md)
  - Value: diI2uFZHOwlWx8ta8OiL_SjkhsrEt4xLpaHdOuxifFM

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: d0DhzhiSOpE_P4qzLVO1kK9C8vs5k96k1ZaznweY_WE