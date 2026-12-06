# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.project.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/project/tiinex.project.v1.schema.md)
  - Created At: 2026-12-03 13:38:29
  - Trace: [001-sim-block-tower.project.trace.md](../../001-sim-block-tower.project.trace.md)
  - Origin:
    - [relative](../../001-sim-block-tower.project.trace.md)
- Current
  - Current Schema: [tiinex.milestone.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/milestone/tiinex.milestone.v1.schema.md)
  - Created At: 2026-12-06 05:21:10
  - Authors: Forge (ChatGPT)
  - Why: Make the inherited acceptance outcome independently discoverable
  - Summary: M4 — Robust, audited and accepted release
  - Status: ready/local

---

# M4 — Robust, audited and accepted release

## Milestone Identity

- Description: Measure real release robustness and complete technical and human acceptance.
- Boundary: Entry: M3 feature/legitimate play exits; scope-specific robustness work can begin earlier when independent.

## Milestone Meaning

- Description: Actual scale, fault/recovery/retention proof, clause-level technical signoff and legitimate free play/Chaos Monkey acceptance.
- Boundary: Forge owns technical delivery and verification. Sigma owns product direction, experienced quality and explicit human acceptance where required. Technical completion and human acceptance are separate.

## Milestone State

- Description: Planned; not reached. Prior JVM measurements do not satisfy actual native release scale.
- Boundary: This is a planning/coordination marker, not an acceptance receipt. Review state against actual Work and Evidence, not the filename or this artifact's creation status.

## Related Work

- Description: Separate M4.1 scale/retention/faults, M4.2 audit/signoff and M4.3 legitimate normal actor then unrestricted human play.
- Boundary: Related Work links are planning/dependency references; they are not Parent edges, assignments or permission to bypass their actual gates.

## Evidence Or Basis

- Description: [Project](../../001-sim-block-tower.project.trace.md); [Dependency-ordered gates](../../engineering/001-2-dependency-ordered-gates.decision.trace.md); [001-14-release-scale.condition](../../verification/001-14-release-scale.condition.trace.md); [001-13-recovery-conflicts.condition](../../verification/001-13-recovery-conflicts.condition.trace.md).
- Boundary: Inherited rules specify required outcomes; scoped evidence supports only its observed claims.

## Interpretation Limits

- Does Not Prove: Release readiness, native TPS, crash safety, human acceptance or publication.
- Must Not Be Treated As: a new product rule, acceptance, independent implementation authority, or a schedule commitment.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-sim-block-tower.project.trace.md](../../001-sim-block-tower.project.trace.md)
  - Value: ZONxRvxRywNA8oWbUeIxsVK1N2dMbYnsLnrK7KI-aLo

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: ZD5XJYOVoaEmAjHe1EFrrRiWS6QoMZ5h5QwswO1b0DM