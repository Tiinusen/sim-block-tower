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
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Global physical resources and occupancy
  - Status: ready/local

---

# Global physical resources and occupancy

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Global physical resources and occupancy

- Physical exclusivity uses canonical global keys within a world/dimension: `PhysicalCellKey=(serverWorld, dimension, absoluteBlockPos)`, `PhysicalWorkspotKey=(dimension, absolute occupancy volume/sweep time slice)`, `DockVolumeKey=(dimension, canonical shaft/dock/volume identity)`. Do not include TowerId to make one location two resources. TowerId is owner/permission/billing metadata; it may order private data or reports.
- Lifts and builders share spatial/sweep collision checks and normalize routes to the same global keys before lexicographic claim ordering. Spatial claims alone do not prove actual occupancy. Distinct tower IDs cannot permit overlapping exclusive workspots.
- Separate `ReservedNextStep` (short lease) from `CurrentPhysicalOccupancy` (actual body/fence). Release other free/forward reservations during wait, but keep the occupied volume until actual retreat, advance or confirmed absence. An unsafe retreat is a real local blocker, not a lease to erase; do not remove a scaffold just because a previous lease expired.
- Canonical physical keys prevent uncoordinated claims, not legitimate capacity-controlled shared occupancy. [Passenger custody](../transport/001-3-passenger-custody.decision.trace.md) owns the phase-aware body policy; apply its actual cabin and queue/threshold/exit boundaries through Fleet/BodySafety. Canonical keys, actual physical observation, hard world-block collision, protected threshold checks and exclusive builder workspots remain authoritative here. No global noClip or generic physical resource exemption. A1.12 §2.1 is the older narrower NPC recipe; D1 §10 is the later explicit passenger rule. Multiple real players remain an implementation/verification gap.

## Basis

A1.12 §§2.1–2.2, D1 §10 line 403, prior grounding-review (scope clarification, not fresh native proof). The two-tower BlockPos(10,64,2) example is a design counterexample rather than observed Minecraft failure.

## Consequences

When bodies or geometry disagree, preserve actual safety fences and relevant blockers. The architecture owns physical exclusivity, not a second passenger-collision policy. The shared policy interpretation remains subject to independent review.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 28–44.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 403–403.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: jOedJA1ULkhtiMMiYooDUTIRtLeOu242d1VdwOMChtE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: Wzgbe3HesAbLucq32ovXtLEK4w2oil5Fr1IL6JkTspU