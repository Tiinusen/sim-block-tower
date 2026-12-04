# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:00:37
  - Trace: [001-5-temporary-support.decision.trace.md](001-5-temporary-support.decision.trace.md)
  - Origin:
    - [relative](001-5-temporary-support.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 15:33:05
  - Authors: Forge (ChatGPT)
  - Why: Consolidate exact early historical domain contracts at their existing owner; preserve source and scope without introducing new implementation or balance rules.
  - Summary: Temporary support lease identity and retirement
  - Status: ready/local

---

# Temporary support lease identity and retirement

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Temporary support lease identity and retirement

- The existing [temporary support contract](001-5-temporary-support.decision.trace.md) defines native material and physical safety. Reservation of the complete intended route creates zero world scaffold blocks before the actual need point. The actor obtains a support obligation identified by `(WorkOrderId, PersonId, Segment)`; every sharing crew has its own obligation on one physical support. Acquire requires current block/plan/owner revision, loaded server chunk, safe body and a valid route. Place only if no legitimate permanent floor or already-owned support is available; verify state before real movement. Do not prebuild the whole route.
- If a permanent floor is required on the same cell, safely build it directly or explicitly transfer the existing support obligations to the permanent floor; never remove scaffold into air before verified replacement. Logical reference release is separate from physical removal. Preserve remaining or returning builders' dependencies, including a lost builder obligation pending explicit recovery. A cancellation removes only that actor/work obligation, not the shared physical support.
- Physical retirement requires zero relevant leases, no body relying on the cell, no planned returning user, no unresolved floor takeover, exact same-owned block snapshot and no foreign edit. Remove one support at a time near the retreating worker, no drops. A foreign edit is not owned scaffold. Report verified normal retirement before emergency fixture cleanup. Avoid fixed timeout as a release proof.

- A last-user cancellation is different before and after the first actual support write. The early model allowed an unspent durable attempt to be withdrawn only in the same live boot, with exact proof that compare/write had not been invoked; a restart loses that proof. Do not generalize this exception to ordinary room replacement or an unknown attempt. When support has actually been installed, confirm that fact and retire safely rather than creating another support write. In an occupied floor handoff, the later model used a stable support/section/handoff generation, exact narrow fence-use authority, direct compatible replacement without an air gap, separate fresh readback and joint permanent/build completion. Old use obligations survive that replacement; cleanup must not remove the permanent floor even after a later edit. Recovery must distinguish a recorded verified replacement from an orphan attempt; see [ordinary recovery](../architecture/001-13-ordinary-recovery.decision.trace.md). Native acceptance remains separate.

## Basis

Historical canonical G1/G2 support contract; current owner remains ScaffoldSupportRegistry within [global resources](../architecture/001-3-physical-resources.decision.trace.md), WorldMutationGateway for world writes, WorksiteBook for mandate and Fleet for safe shaft access. Exact historical pseudocode is a design example, not production API.

## Consequences

Reuse [historical scaffold evidence](001-9-historical-scaffold.evidence.trace.md). Native ZC FS4 and ZK local shared takeover are distinct scopes, neither establishes all legitimate paid construction or full active shaft-work integration.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HISSSCHAKT-SCAFFOLD-KONTRAKT.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/HISSSCHAKT-SCAFFOLD-KONTRAKT.md`, lines 5–31.
- `HISSSCHAKT-SCAFFOLD-KONTRAKT.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/HISSSCHAKT-SCAFFOLD-KONTRAKT.md`, lines 42–44.
- Historical `I0.4a-DOMANKONTRAKT.md` — SHA-256 `1601a7c94e925ce12c99f3a420f927321dfb8972c789ec58661c6243c3c191fd`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `I0.9a-DOMANKONTRAKT.md` — SHA-256 `9f11a3efa0e039ce142a5f81254c1d7afb3e4030debf3178294adc4a71992c2c`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-5-temporary-support.decision.trace.md](001-5-temporary-support.decision.trace.md)
  - Value: MZjFwg0tFVxuQrhKctkJS0rE8aS16zp8iwCruMH2gaA

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: r8bTxUuBe5M4_KfEgWE3O0D0TKHh8O7fNpp-P5y-vOw