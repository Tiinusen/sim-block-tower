# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 17:22:07
  - Trace: [001-1-topics-organization.decision.trace.md](001-1-topics-organization.decision.trace.md)
  - Origin:
    - [relative](001-1-topics-organization.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 18:13:54
  - Authors: Forge (ChatGPT)
  - Why: Apply Sigma’s placement and qualified feedback-format requirements
  - Summary: Separate game characters from Tiinex party roles
  - Status: ready/local

---

# Character specification placement

## Decision

- Reserve `.topics/roles/` for actual project/Tiinex parties and their governing role lineage. Maintain game-character descriptions as product specification Topics under `.topics/specification/characters/`; they do not represent Tiinex assignments. The [character topic](../characters/001-game-roles.trace.md) has Project as its Parent and retains the twenty independently meaningful NPC and player descriptions as children.
- This supersedes the earlier `roles/game/` placement only. Preserve the existing game-rule authorities, character semantics and historical material. Do not invent Party Role assignments merely for schema uniformity.
- The [tooling-feedback Report transition](../../processes/tiinex-tooling-feedback/001-1-1-1-report.transition.trace.md) now requires the qualified Feedback artifact itself and necessary context as the report of record; a chat summary is not a second feedback format. Its Receive child is requalified. Existing pending feedback remains in its actual lineage; no delivery to Anchor is asserted.

## Basis

Sigma explicitly requested that domain descriptions not using Party Role be placed within specification and future feedback be delivered in Tiinex format. The existing [temporary representation decision](../../work/tasks/tiinex-tooling-feedback/001-1-1-temporary-game-role-representation.decision.trace.md) retains its historical reasoning. [Relocation and revision receipt](../../work/tasks/workspace-organization/001-2-character-relocation.json) records the exact changes.

## Consequences

The five top-level directories remain unchanged. The obsolete game subdirectory is removed; role governance artifacts remain with their actual project role lineages. No changes to product behavior, schema authority, code or test results. Older artifact prose and original source receipts remain historical records.

## Review Conditions

Review if a qualified and appropriate character-specific schema becomes available, a new character role is supported by actual domain rules, or Anchor resolves a recorded tooling limitation. Do not change format or move artifacts merely to obtain a green validation result.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-topics-organization.decision.trace.md](001-1-topics-organization.decision.trace.md)
  - Value: -4OF83MI1YG9tdYvxqGTWuATUckdTdY0Y3qgX6nYWSQ

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 7rdL6ct5KgXN7KeUMJ7v06I1e6lqOGZDGseFdy3yrHU