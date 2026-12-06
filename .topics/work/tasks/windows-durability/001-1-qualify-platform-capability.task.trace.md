# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 05:25:08
  - Trace: [001-windows-managed-journal-durability.task.trace.md](001-windows-managed-journal-durability.task.trace.md)
  - Origin:
    - [relative](001-windows-managed-journal-durability.task.trace.md)
- Current
  - Current Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 05:25:10
  - Authors: Forge (ChatGPT)
  - Why: Establish a bounded answer before a storage design change
  - Summary: Qualify the directory durability capability and falsifier
  - Status: ready/local

---

# Qualify the directory durability capability and falsifier

## Objective

Identify why Windows refuses the managed save directory force and whether a candidate primitive actually preserves the same publication contract.

## Done Criteria

- Inspect exact HeadlessSave forceDirectory/publish/rotate, FileJournal durability and HeadlessSaveSuite/HeadlessIntegrationSuite; compare original failure logs and historical Linux-only rotation scope. Map each required crash boundary and actual current platform capability.
- If source and prior evidence do not establish the needed behavior, define a bounded disposable platform probe for directory force, atomic replacement and reopening; include expected failure/unsupported paths, input identities, observation, timeout and automatic compact evidence. Prefer static/locally repeatable checks before requesting Windows execution; combine one bounded operator batch with other useful qualified work if possible.
- Return a justified design/capability result or precise blocker; do not modify product code in this diagnostic child. Record conditions under which the next child may act.

## Scope

Owner Forge; storage capability only. Initial size 1–2 local iterations, plus only necessary native/Windows probe. No claim that normal process-abort evidence proves power-loss safety, no permission to swallow AccessDeniedException.

## Dependencies

- [Parent](001-windows-managed-journal-durability.task.trace.md)
- [HeadlessSave active source](../../../../src/main/java/com/simblocktower/foundation/HeadlessSave.java)
- [HeadlessSaveSuite](../../../../src/test/java/com/simblocktower/foundation/HeadlessSaveSuite.java)
- [HeadlessIntegrationSuite](../../../../src/test/java/com/simblocktower/foundation/HeadlessIntegrationSuite.java)
- [Original failed run](../source-activation/001-2-1-1-1-1-sigma-client-result.evidence.trace.md)

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-windows-managed-journal-durability.task.trace.md](001-windows-managed-journal-durability.task.trace.md)
  - Value: wKp37LH3MNXuZGajBZbF2cLVVe1TwnjMAjh5oMB-yCE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: U9OaNAfZloFsPIpU8u6E3pGCDm9WFgjIuI2BoMyNY28