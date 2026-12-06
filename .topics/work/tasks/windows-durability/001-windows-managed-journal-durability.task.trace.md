# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.milestone.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/milestone/tiinex.milestone.v1.schema.md)
  - Created At: 2026-12-06 05:21:58
  - Trace: [001-1-m1-1-runtime-physical-base.milestone.trace.md](../../plan/sim-block-tower/001-1-1-m1-1-runtime-physical-base.milestone.trace.md)
  - Origin:
    - [relative](../../plan/sim-block-tower/001-1-1-m1-1-runtime-physical-base.milestone.trace.md)
- Current
  - Current Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 05:25:08
  - Authors: Forge (ChatGPT)
  - Why: Materialize the distinct remaining managed-directory portability work without reopening client startup
  - Summary: Close the Windows managed journal durability boundary
  - Status: ready/local

---

# Close the Windows managed journal durability boundary

## Objective

Resolve the remaining two Windows Foundation failures at the managed offline generation-cutover boundary without weakening durability or ordinary runtime guarantees. This is separate from integrated client activation and not an instruction to rewrite the build system.

## Done Criteria

- Qualify what Windows and the supported Java toolchain can actually guarantee for directory metadata synchronization and atomic replacement. Preserve the observed AccessDeniedException and earlier scoped checkpoint correction.
- Choose and justify the narrow supported capability/implementation boundary from actual evidence; retain exclusive ownership, forced candidate and pointer bytes, atomic publication, no fallback on ambiguous CURRENT, fail-closed behavior and verified generation readback.
- Exercise positive and negative controls and all affected strict Foundation invocations, including fault stages and normal reopen, on the actual supported Windows runtime before claiming Windows closure. Keep Linux verification distinct; if the necessary primitive is not available, report precise unsupported capability and an explicit open gate rather than a false PASS.

## Scope

Owner: Forge (technical); durability owner HeadlessSave/FileJournal, not Fleet, client launcher or a second journal implementation. Planned: diagnostic child ready once exact active identities and platform evidence are checked; correction child blocked on a justified design. Size: 1–2 local diagnosis iterations + 1–3 correction/verification iterations if a suitable primitive exists; Windows execution and a possible architecture decision are unbounded dependencies, not promised turns. Preserve v10 launch mechanism. No automatic product support restriction without explicit disposition; no unrelated gameplay changes.

## Dependencies

- [Previous scoped Windows portability Task](../source-activation/001-2-1-1-1-1-1-windows-portability.task.trace.md)
- [Sigma original Windows failures](../source-activation/001-2-1-1-1-1-sigma-client-result.evidence.trace.md)
- [Strict build/regression](../source-activation/001-1-build-and-regression.task.trace.md)
- [Historical portability boundary](../../../specification/engineering/001-3-current-quality.evidence.trace.md)
- [Durable operation](../../../specification/architecture/001-4-durable-operation.decision.trace.md)
- [Planning discipline](../../../specification/engineering/001-2-1-delivery-planning-discipline.decision.trace.md)

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-m1-1-runtime-physical-base.milestone.trace.md](../../plan/sim-block-tower/001-1-1-m1-1-runtime-physical-base.milestone.trace.md)
  - Value: unvOD7GXnGUfa6j6EoLT6HM3KHFnvQWeOgo8nLIDp9A

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: wKp37LH3MNXuZGajBZbF2cLVVe1TwnjMAjh5oMB-yCE