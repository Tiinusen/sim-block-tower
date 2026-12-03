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
  - Created At: 2026-12-03 13:43:49
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Global physical resources and occupancy
  - Status: ready/local

---

# Global physical resources and occupancy

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Global physical resources and occupancy

- Physical exclusivity uses canonical global keys within a world/dimension: `PhysicalCellKey=(serverWorld, dimension, absoluteBlockPos)`, `PhysicalWorkspotKey=(dimension, absolute occupancy volume/sweep time slice)`, `DockVolumeKey=(dimension, canonical shaft/dock/volume identity)`. Do not include TowerId to make one location two resources. TowerId is owner/permission/billing metadata; it may order private data or reports.
- Lifts and builders share spatial/sweep collision checks and normalize routes to the same global keys before lexicographic claim ordering. Spatial claims alone do not prove actual occupancy. Distinct tower IDs cannot permit overlapping exclusive workspots.
- Separate `ReservedNextStep` (short lease) from `CurrentPhysicalOccupancy` (actual body/fence). Release other free/forward reservations during wait, but keep the occupied volume until actual retreat, advance or confirmed absence. An unsafe retreat is a real local blocker, not a lease to erase; do not remove a scaffold just because a previous lease expired.
- Canonical physical keys prevent uncoordinated claims, not legitimate capacity-controlled shared occupancy. The accepted NPC soft-collision exception is scoped to verified bodies and actual transport policy; no global noClip, hard worldblock bypass, foreign-body bypass or builder-workspot exemption.
- Source conflict to resolve explicitly: A1.12 §2.1 says its stated soft-collision exception must not apply to players, whereas D1 §10 explicitly allows NPCs and players to overlap inside the cabin and requires multiple real players. The approved technical handover already identifies the one-player restriction as an implementation gap. Treat the older NPC-specific recipe as scoped, not as a prohibition on the required passenger feature. Do not infer a broad player-collision exception outside the cabin; complete transport migration must retain both D1's rule and safety at thresholds, queues and exits.

## Basis

A1.12 §§2.1–2.2, D1 §10 line 403, prior grounding-review (scope clarification, not fresh native proof). The two-tower BlockPos(10,64,2) example is a design counterexample rather than observed Minecraft failure.

## Consequences

When bodies or geometry disagree, preserve actual safety fences and relevant blockers. Explicitly review the collision-policy relation during transport migration; do not silently make an older test limitation normative.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [TEKNISK-DESIGN.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 28–44.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 403–403.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: X1k_5w5bz3P6IelC6_TIWvdo-mPDAGwSPAExg7nXnxo

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: j1JePUSOTDPLi9Ftkjf-iUXhOktkdZjmotWGUCX2BXw