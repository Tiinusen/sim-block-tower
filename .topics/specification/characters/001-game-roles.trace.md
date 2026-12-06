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
  - Created At: 2026-12-06 17:18:08
  - Authors: Forge (ChatGPT)
  - Why: Separate game-role navigation from project actor roles without duplicating domain rules
  - Summary: Game roles
  - Status: ready/local

---

# Game roles

## Current Read

This topic provides the maintained boundary for game actors, not project participants or Tiinex holder assignments. The current game defines roles within domain rules, rather than individual Role-schema artifacts. A player, resident, worker or visitor has a stable identity; a job, membership, physical body and temporary activity are distinct concepts. Project roles Forge and Sigma do not create an in-game identity or authority.

## Design Direction

Use [identity and employment](../people/001-1-identity-and-employment.decision.trace.md) for NPC job/identity rules, [membership](../multiplayer/001-1-membership.decision.trace.md) and [server rules](../multiplayer/001-2-server-rules.decision.trace.md) for player authority, [reception](../reception/001-reception.trace.md) for station duties, [security](../security/001-security.trace.md) for guard responsibilities, and [construction](../construction/001-construction.trace.md) / [services](../services/001-services.trace.md) for work and service profiles. These domain Decisions remain authoritative; this topic does not copy their rules or invent Role-schema assignments. If independently maintained game-role descriptions become useful, qualify them under this topic with the governing domain references and explicit NPC/player scope. Do not move unrelated economic or physical mechanics simply because an actor uses them.

## Next Artifacts

Establish separate game role records only when their responsibilities and reusable independent meaning are grounded in the governing product rules. No new gameplay rule or Role holder is created here.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-sim-block-tower.project.trace.md](../../001-sim-block-tower.project.trace.md)
  - Value: zv86zeSCSC6GNhJ2yn77RTuCblZ7LVOHag1ldGChpqk

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: MzLphtUwDlZ0vXSiCifxjjmjfYPpDbzySVVFbvdgHYg