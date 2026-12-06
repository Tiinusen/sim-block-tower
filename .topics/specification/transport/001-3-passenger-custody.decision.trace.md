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
  - Why: Preserve the explicit inherited concurrent alighting UX and scoped independent collision interpretation; no new native claim.
  - Summary: Physical boarding, passenger custody and player safety
  - Status: ready/local

---

# Physical boarding, passenger custody and player safety

## Decision

- State: inherited rule
- Subject: Physical boarding, passenger custody and player safety

- A ticket is not a body. Full AABB physical crossing through safe open doors, original identity and logical seat are required at boarding and exit. During a normal loaded ride the same visible attackable NPC body retains UUID, health, inventory, profession, ticket and individual destination. No despawn/replacement, ghost, timer teleport or fake arrival. Actual carrier moves with the car and releases onto a reachable landing.
- NPC plus player use one capacity budget, regardless of spatial overlap. Inside the car NPCs AND real players may overlap without pushing. More than one real player must ride together with NPCs, safely server/client synchronized; real players never virtualize, duplicate or become shadow NPCs. Real players remain visible, can move appropriately within the moving car, follow it with safe server/client synchronization and physically exit at the correct floor. Ordinary movement must not inflict fall or crush damage. Real-body support, movement, exit, disconnection, death, world reload and interruption require explicit safety rules. Guided-only acceptance does not prove arbitrary player input safety. The v75.1 observed WASD fall is a preserved counterexample, not a reason to discard the three accepted guided rides.
- Phase-aware operative body policy (D1 §10, final clarification 2026-11-22): outside the car (queue, doorway crossing, landing and exit) preserve physical FIFO, safe walking, world-block collision and player/foreign safety; only pairs of own registered NPCs may use the controlled v64 soft-overlap policy where those conditions remain true. In the actual cabin envelope, after full-body verified boarding, own NPCs and real players may overlap without pushing, governed by Fleet/BodySafety and the single NPC-plus-player capacity budget. No player or foreign-body exemption is inferred outside the cabin; builders’ exclusive workspots and protected threshold/swept-volume checks remain hard. A1.12 §2.1 describes the older narrower own-NPC cabin exception, not the later required multiplayer behavior. No global noClip, forced cosmetic regrouping or world-block bypass. This is a reconciliation of the inherited scope, not implementation or native verification of multiplayer.
- Valid compatible tickets may approach multiple door columns during one boarding window, with genuine concurrent movement and FIFO semantics. First riders may spread away from inner threshold; cosmetic distribution must not gate a valid own-NPC ride. Close only after safe window completion, full capacity or decided departure with safe remaining queue. Alighting has priority where paths conflict.
- Coordinate physical alighting within the same open door session: riders entitled to exit at that floor may start concurrent actual egress routes as safe body/door lanes and distinct landing reservations become available, without waiting for a previous rider to finish distant destination parking. Close only after all intended exits have cleared the door plane (or an explicit safe abort/recovery); final ticket/destination proof is separate. This does not require simultaneous use of an occupied door column or weaken any physical fence. V53's sequential WAIT_EXIT-until-exitGoal is a historical limitation, not the desired UX. Distinguish genuine threshold concurrency from overlapping movement after a rider has cleared the door; the [physical approach counterexamples](001-11-physical-approach-counterexamples.evidence.trace.md) own that test evidence.
- Use one movement authority. Vanilla AI cannot inject alternative WALK_TARGET during an active order; prefer controlled vanilla navigation and collision-tested actual fallback. No oscillation, clipping, falls or gliding accepted just because a trip completes. Historical v75.3.2 axis-separated Entity.move, physical alignment and measured progress are relevant recipes: for the later scoped STANDARD NPC doorway, .18 maximum step, .625 column center, alignment within 1/64 and whole swept AABB, with original identity, ticket and open dock. Use the preserved experiment for reproduction, not as the only description of the method. A BlockDisplay alone is not a solid support surface. WASD/jump/sneak/dismount and prediction must be negatively tested before broad carrier acceptance.

## Basis

D1 §10, particularly the later owner decisions 2026-11-22 and observed WASD fall after v75.1. A1.12’s older collision restriction is a scoped historical recipe; the later explicit D1 design controls actual cabin passenger policy. The previous development architect’s independent migration audit 9 (9b99ac0209cc5dd224f4dc8356b46dad44f6b9f5) directly checked original A1.12 and D1 lines 403/410; the same reviewer’s Final independent migration audit of 02609e0dae727b11dfd527efffb565e9363be36e confirms the later in-cabin multiplayer overlap requirement and v53 concurrent-alighting obligation. This is scoped inherited-requirement reconciliation, not native multiplayer or migration acceptance. ZJ proved 20 NPC + one player within its scope; current one-player lane restriction does not satisfy this general rule.

## Consequences

Do not conflate visual interpolation with physical support or durable logical receipt. [Architecture](../architecture/001-architecture.trace.md) governs common durable operation mechanics; [ZJ evidence](../../work/verification-of-historical-evidence/001-3-zj-capacity.evidence.trace.md) is narrower than the product rule.


## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 355–355.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 363–371.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 385–385.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 403–410.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 417–417.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 451–452.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 355–355.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 403–405.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 411–411.

- Historical v53 `D1-BASLINJE/OVERLAMNING.md`, SHA-256 `baab769a07730d672618571f03c2493fd3a125f46661bdbe168039a3e0409008`, lines 31 and 37 (explicit product experience requirement and historical serial exit limitation); [source identity](../../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: k4MBkYA_kiS540T0KqJ6lU0utOMhGV-KMLJDWHmxu7s

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: LStbWnaCM3HYaNq03y0pK5ERyWrP4iHr0-XWyK8tUoY