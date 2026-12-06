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
  - Created At: 2026-12-03 14:11:31
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Multiplayer
  - Status: ready/local

---

# Multiplayer

## Current Read

Several players can manage one tower and multiple towers can coexist. Host/server rules, tower membership, external player access and competitive settings are distinct. Session availability does not own persistent role or entity identity.

## Design Direction

Use shared server identity, authenticated commands, durable events, and normal protection mechanisms. Do not treat installed mods, block permission, or multiplayer configuration as separate simulation authority.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-sim-block-tower.project.trace.md](../../001-sim-block-tower.project.trace.md)
  - Value: zv86zeSCSC6GNhJ2yn77RTuCblZ7LVOHag1ldGChpqk

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: zyyN9lci4kZaPPfOe-JM7z4xU2BIUUcqqc1JpQ5wD8M