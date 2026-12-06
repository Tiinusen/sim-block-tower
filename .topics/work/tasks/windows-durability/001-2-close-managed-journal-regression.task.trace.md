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
  - Created At: 2026-12-06 05:25:12
  - Authors: Forge (ChatGPT)
  - Why: Bound the implementation to a demonstrated capability rather than a speculative fix
  - Summary: Apply and verify the justified managed-journal correction
  - Status: ready/local

---

# Apply and verify the justified managed-journal correction

## Objective

Implement only the supported owner-local portability change selected by the diagnostic child; close the strict regression boundary or retain an explicit unresolved blocker.

## Done Criteria

- Before writing, qualify diagnostic result and affected durability design; identify exact old/new control and compatibility/recovery boundaries. If no justified correction exists, do not implement.
- Preserve every old fault cutover oracle and add platform-specific positive/negative controls as needed. Run both affected suites and full applicable Foundation/architecture regression against the exact active candidate; record all outcomes.
- Use actual Windows result to verify supported scope; retain Linux comparison and negative evidence. Native client startup remains the proven independent build/start mechanism, not headless durability proof.

## Scope

Owner Forge, HeadlessSave/FileJournal contract. Blocked until diagnostic evidence justifies an implementation; 1–3 local iterations conditional on solution, with actual Windows run separate. No silent skip, fake success, blanket catch or filesystem support promise.

## Dependencies

- [Diagnostic prerequisite](001-1-qualify-platform-capability.task.trace.md)
- [Parent](001-windows-managed-journal-durability.task.trace.md)
- [Strict regression](../source-activation/001-1-build-and-regression.task.trace.md)
- [Durability contract](../../../specification/architecture/001-4-durable-operation.decision.trace.md)

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-windows-managed-journal-durability.task.trace.md](001-windows-managed-journal-durability.task.trace.md)
  - Value: wKp37LH3MNXuZGajBZbF2cLVVe1TwnjMAjh5oMB-yCE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: eB-JJMRhfu81Rs7q6rrouNyBCIvOdZsBbdpBPmDIP3w