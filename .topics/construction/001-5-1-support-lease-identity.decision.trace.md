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
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Temporary support lease identity and retirement
  - Status: ready/local

---

# Temporary support lease identity and retirement

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Temporary support lease identity and retirement

- The existing [temporary support contract](001-5-temporary-support.decision.trace.md) defines native material and physical safety. Reservation of the complete intended route creates zero world scaffold blocks before the actual need point. The actor obtains a support obligation identified by `(WorkOrderId, PersonId, Segment)`; every sharing crew has its own obligation on one physical support. Acquire requires current block/plan/owner revision, loaded server chunk, safe body and a valid route. Place only if no legitimate permanent floor or already-owned support is available; verify state before real movement. Do not prebuild the whole route.
- If a permanent floor is required on the same cell, safely build it directly or explicitly transfer the existing support obligations to the permanent floor; never remove scaffold into air before verified replacement. Logical reference release is separate from physical removal. Preserve remaining or returning builders' dependencies, including a lost builder obligation pending explicit recovery. A cancellation removes only that actor/work obligation, not the shared physical support.
- Physical retirement requires zero relevant leases, no body relying on the cell, no planned returning user, no unresolved floor takeover, exact same-owned block snapshot and no foreign edit. Remove one support at a time near the retreating worker, no drops. A foreign edit is not owned scaffold. Report verified normal retirement before emergency fixture cleanup. Avoid fixed timeout as a release proof.

## Basis

Historical canonical G1/G2 support contract; current owner remains ScaffoldSupportRegistry within [global resources](../architecture/001-3-physical-resources.decision.trace.md), WorldMutationGateway for world writes, WorksiteBook for mandate and Fleet for safe shaft access. Exact historical pseudocode is a design example, not production API.

## Consequences

Reuse [historical scaffold evidence](001-9-historical-scaffold.evidence.trace.md). Native ZC FS4 and ZK local shared takeover are distinct scopes, neither establishes all legitimate paid construction or full active shaft-work integration.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HISSSCHAKT-SCAFFOLD-KONTRAKT.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/HISSSCHAKT-SCAFFOLD-KONTRAKT.md`, lines 5–31.
- [HISSSCHAKT-SCAFFOLD-KONTRAKT.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/HISSSCHAKT-SCAFFOLD-KONTRAKT.md`, lines 42–44.

---

# Continuity Integrity

- sha256-base64url-c14n-v2
  - Towards: [001-5-temporary-support.decision.trace.md](001-5-temporary-support.decision.trace.md)
  - Value: 22NOYS-xpv-IUm3TPXtO9WnhkQJkt5cMpo4L6kMXS8E

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: TSxV-EGJSlkEbfQUsVqqirYnqkK_eZP3dX6E2coy7gU