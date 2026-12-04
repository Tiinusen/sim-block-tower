# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.project.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/project/tiinex.project.v1.schema.md)
  - Created At: 2026-12-03 13:38:29
  - Trace: [001-sim-block-tower.project.trace.md](../001-sim-block-tower.project.trace.md)
  - Origin:
    - [relative](../001-sim-block-tower.project.trace.md)
- Current
  - Current Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:48:11
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Engineering workspace
  - Status: ready/local

---

# Engineering workspace

## Current Read

One main production source tree and bounded reproducible test package projections support the same game. Source, authored assets, semantic artifacts, reproducible scripts and evidence are distinct from generated files. The repository is intended for local VS Code and later operator-controlled Git publication.

## Design Direction

Use a clean repository root, `.topics/` for maintained Tiinex semantics, `.vscode/` for shared editor configuration, and `dist/` as the sole disposable generated-output root for builds, test packages and generated working products. The [build boundary](001-1-build-output-boundary.decision.trace.md) records the invariant. The code port and native/JVM build adaptation must be completed and verified after the [migration review gate](../verification/001-2-migration-acceptance.condition.trace.md), without silently changing game behavior.

## Maintenance Boundary

Do not create a second source of production truth in a test package. The frozen adoption archive is a local audit source, not an active source tree or committed release build. Preserve evidence selected for durable retention separately from generated output. No automatic remote mutation or publication.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-sim-block-tower.project.trace.md](../001-sim-block-tower.project.trace.md)
  - Value: PHpLyJyVqOdgD198q3EzoJ2dRHEiO6QJpSwIBUpNVLY

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: v-TACm-4ZTebv30SOgk-fyOz64HDJiuSNJ9LOOMOBP8