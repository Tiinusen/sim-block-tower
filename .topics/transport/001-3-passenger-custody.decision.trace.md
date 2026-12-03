# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:10
  - Trace: [001-transport.trace.md](001-transport.trace.md)
  - Origin:
    - [relative](001-transport.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 16:04:25
  - Authors: Forge (ChatGPT)
  - Why: Correct bounded semantic migration against exact D1 transport clauses; independent review remains pending.
  - Summary: Physical boarding, passenger custody and player safety
  - Status: ready/local

---

# Physical boarding, passenger custody and player safety

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Physical boarding, passenger custody and player safety

- A ticket is not a body. Full AABB physical crossing through safe open doors, original identity and logical seat are required at boarding and exit. During a normal loaded ride the same visible attackable NPC body retains UUID, health, inventory, profession, ticket and individual destination. No despawn/replacement, ghost, timer teleport or fake arrival. Actual carrier moves with the car and releases onto a reachable landing.
- NPC plus player use one capacity budget, regardless of spatial overlap. Inside the car NPCs AND real players may overlap without pushing. More than one real player must ride together with NPCs, safely server/client synchronized; real players never virtualize, duplicate or become shadow NPCs. Real players remain visible, can move appropriately within the moving car, follow it with safe server/client synchronization and physically exit at the correct floor. Ordinary movement must not inflict fall or crush damage. Real-body support, movement, exit, disconnection, death, world reload and interruption require explicit safety rules. Guided-only acceptance does not prove arbitrary player input safety. The v75.1 observed WASD fall is a preserved counterexample, not a reason to discard the three accepted guided rides.
- Own registered NPC pairs may softly overlap in queue, doorway and car under v64.1, preserving genuine world collision and attackability. Do not generalize to foreign entities, or arbitrary player proximity outside a verified car. No global noClip, forced aesthetic regrouping or automatic bypass of world blocks. AABB, order, door and shaft safety remain hard. Distinguish phases: queue, boarding, ride, exit. Earlier wording limiting overlap to own NPCs (including V73 fixture) cannot silently override the explicit later §10 multiplayer rule; exact reconciliation needs independent review.
- Valid compatible tickets may approach multiple door columns during one boarding window, with genuine concurrent movement and FIFO semantics. First riders may spread away from inner threshold; cosmetic distribution must not gate a valid own-NPC ride. Close only after safe window completion, full capacity or decided departure with safe remaining queue. Alighting has priority where paths conflict.
- Use one movement authority. Vanilla AI cannot inject alternative WALK_TARGET during an active order; prefer controlled vanilla navigation and collision-tested actual fallback. No oscillation, clipping, falls or gliding accepted just because a trip completes. Historical v75.3.2 axis-separated Entity.move, physical alignment and measured progress are relevant recipes; consult exact source before modifying the port. A BlockDisplay alone is not a solid support surface. WASD/jump/sneak/dismount and prediction must be negatively tested before broad carrier acceptance.

## Basis

D1 §10, particularly the later owner decisions 2026-11-22 and observed WASD fall after v75.1. A1.12 older collision restriction is preserved as an open reconciliation, not a second operative authority. ZJ proved 20 NPC + one player within its scope; current one-player lane restriction does not satisfy this general rule.

## Consequences

Do not conflate visual interpolation with physical support or durable logical receipt. [Architecture](../architecture/001-architecture.trace.md) governs common durable operation mechanics; [ZJ evidence](../verification/001-3-zj-capacity.evidence.trace.md) is narrower than the product rule.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 355–355.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 363–371.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 385–385.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 403–410.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 417–417.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 451–452.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 355–355.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 403–405.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 411–411.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: iIEYQ3Qgv4pu-CEVvDGq6Yc21LvppQ4AGl3mVDxdXVU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: fzP5yxI6RZZcxGWYjasiTggrFsMCJ5kY9tr8S6hTJdw