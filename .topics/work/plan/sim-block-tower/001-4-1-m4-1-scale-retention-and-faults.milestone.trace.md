# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.milestone.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/milestone/tiinex.milestone.v1.schema.md)
  - Created At: 2026-12-06 05:21:10
  - Trace: [004-m4-release-robustness.milestone.trace.md](001-4-m4-release-robustness.milestone.trace.md)
  - Origin:
    - [relative](001-4-m4-release-robustness.milestone.trace.md)
- Current
  - Current Schema: [tiinex.milestone.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/milestone/tiinex.milestone.v1.schema.md)
  - Created At: 2026-12-06 05:23:13
  - Authors: Forge (ChatGPT)
  - Why: Materialize the distinct inherited acceptance gate without changing its criteria
  - Summary: M4.1 — Scale, retention and fault robustness
  - Status: ready/local

---

# M4.1 — Scale, retention and fault robustness

## Milestone Identity

- Description: Demonstrate actual scale and durable bounded operation under realistic multi-tower loads and disruptions.
- Boundary: Entry: representative legitimate product and profile gates; independent durability measurements may occur earlier.

## Milestone Meaning

- Description: Actual dedicated JDK25/NeoForge 26.3 server, >=5 simultaneous ~100-floor towers, >=10 players or allowed equivalent logical data; measured tick/lag/queue/fairness/memory/chunks/world-write/retention, disk/crash/late ACK controls and original recovery.
- Boundary: Forge owns technical delivery and verification. Sigma owns product direction, experienced quality and explicit human acceptance where required. Technical completion and human acceptance are separate.

## Milestone State

- Description: Planned; historical JVM stress/retention are narrower, not native scale or hard-crash proof.
- Boundary: This is a planning/coordination marker, not an acceptance receipt. Review state against actual Work and Evidence, not the filename or this artifact's creation status.

## Related Work

- Description: Candidate slices: qualify workload/measurement oracle; native multi-tower scale and fairness; retention and bounded state; crash/disk/reconciliation negative controls; evidence-based performance correction. Re-estimate from actual product throughput and resources.
- Boundary: Related Work links are planning/dependency references; they are not Parent edges, assignments or permission to bypass their actual gates.

## Evidence Or Basis

- Description: [Dependency-ordered gates](../../../specification/engineering/001-2-dependency-ordered-gates.decision.trace.md); [001-14-release-scale.condition](../../../specification/verification/001-14-release-scale.condition.trace.md); [001-13-recovery-conflicts.condition](../../../specification/verification/001-13-recovery-conflicts.condition.trace.md); [001-12-budgeted-execution.decision](../../../specification/architecture/001-12-budgeted-execution.decision.trace.md); [001-4-durable-operation.decision](../../../specification/architecture/001-4-durable-operation.decision.trace.md); [001-3-current-quality.evidence](../../../specification/engineering/001-3-current-quality.evidence.trace.md).
- Boundary: Inherited rules specify required outcomes; scoped evidence supports only its observed claims.

## Interpretation Limits

- Does Not Prove: Measured actual native scale, crash safety or release readiness.
- Must Not Be Treated As: a new product rule, acceptance, independent implementation authority, or a schedule commitment.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [004-m4-release-robustness.milestone.trace.md](001-4-m4-release-robustness.milestone.trace.md)
  - Value: 3bUddosHdghPcP7GKoC7df7GhRLqQ1iZF62v4tEK02o

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 5U0vkj-I_vmbaNKaj-z0FKp9rpIVWlerWOsWul6klgU