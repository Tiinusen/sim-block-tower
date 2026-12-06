# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.project.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/project/tiinex.project.v1.schema.md)
  - Created At: 2026-12-03 13:38:29
  - Trace: [001-sim-block-tower.project.trace.md](../../001-sim-block-tower.project.trace.md)
  - Origin:
    - [relative](../../001-sim-block-tower.project.trace.md)
- Current
  - Current Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:43:44
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Architecture
  - Status: ready/local

---

# Architecture

## Current Read

One durable server simulation owns decisions and logical state; the physical Minecraft world is real, observable and capable of blocking effects. The architecture must protect both safety and liveness, not merely keep a model internally consistent. One core per save, no parallel per-chunk simulation, no generic restart or emergency teleport to hide failures.

## Design Direction

The shared contracts below are reused by every gameplay domain. Domain-specific rules and exceptions remain in their corresponding gameplay branch; reference them rather than duplicating authority. The Decisions in this branch express the inherited technical contracts. A1.12 and the I0.18zk source are provenance and implementation references; old design names are not automatically new classes. Use Engineering and affected domain Evidence for actual implementation limits. The [physical tower gameplay decision](../gameplay/001-1-physical-tower-simulation.decision.trace.md) is the governing product context.

## Maintenance Boundary

Architecture owns reusable cross-domain contracts, not individual gameplay policy or implementation acceptance. No design, local model or status label proves native product acceptance.

## References

- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 1–10.
- `IMPLEMENTATION.md` (historical source locator) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 22–27.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-sim-block-tower.project.trace.md](../../001-sim-block-tower.project.trace.md)
  - Value: zv86zeSCSC6GNhJ2yn77RTuCblZ7LVOHag1ldGChpqk

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: PHj2I_DUd_nrGJb5byrzTnkxb5glRlsMlEmhHfJQta0