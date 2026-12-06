# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:26:28
  - Trace: [001-2-dependency-ordered-gates.decision.trace.md](001-2-dependency-ordered-gates.decision.trace.md)
  - Origin:
    - [relative](001-2-dependency-ordered-gates.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 05:20:44
  - Authors: Forge (ChatGPT)
  - Why: Make the existing gate plan independently navigable and bounded before new implementation
  - Summary: Dependency-qualified rolling delivery planning
  - Status: ready/local

---

# Dependency-qualified rolling delivery planning

## Decision

- State: operative local technical planning convention under Forge's existing planning mandate; subject to review by Sigma. Sigma requested explicit milestones, work-area ownership, decomposition and estimates before further code; this does not express a new product acceptance or gameplay rule.
- Subject: How the existing dependency-ordered acceptance boundaries become a useful executable Work frontier.
- Decision: Retain the M1–M4 and subgate acceptance obligations and dependency order in the Parent Decision. Use independently identifiable Milestone artifacts for the meaningful outcome markers, and bounded Task lineages for actual work. An epic is a human planning grouping, not a new local schema. The [Project](../../001-sim-block-tower.project.trace.md) remains the single product root; domain Topics/Decisions continue to own product and architecture rules. Use the existing [lineage convention](../decisions/001-project-lineage-structure.decision.trace.md) and Work scaffold, not a parallel index or new source of product truth.
- Planning delta relative to Parent: materialize dependency-qualified, **planned/blocked** near-horizon Tasks when their deliverable, owner, prerequisites, known sources and falsifiable completion boundary are already determinate. Do not equate their authoring with permission to execute or fabricate readiness. This refines the Parent's earlier delayed Task-materialization rule for planning visibility only. Farther horizons retain milestones, candidate work slices and real entry gates; instantiate individual Tasks after source and scope review, not a speculative full backlog.
- Ownership: [Forge](../../roles/001-2-forge.role.trace.md) owns delivery planning, technical decisions, implementation, review and test evidence. [Sigma](../../roles/001-1-sigma.role.trace.md) owns product priorities, genuine product-rule/balance trade-offs and actual human acceptance. For each Task specify the authoritative domain/component boundary in the [existing domain ownership](../architecture/001-2-domain-ownership.decision.trace.md) model and any cross-owner dependencies; do not infer new holder assignments or create fictional specialist roles. Separate control-plane owner from code/state owner. Work may be independent without claiming separate parallel agents.
- Work readiness: a bounded Task has a demonstrable outcome and done criteria; known controlling artifacts and applicable actual source/evidence; dependency and blocker disposition; scope/non-goals; owner; appropriate verification and an initial effort range or reason not estimable. Ground actual class bodies and prior test results before design. Never implement from a milestone description alone. Preserve the controlling Task's original gate; a genuinely independent diagnostic may be explicitly scoped without declaring an unresolved wider gate closed.
- Discovery / experiment: first ask what consequential uncertainty remains after exact prior evidence. Reuse retained recipes and existing results when applicable. When an unresolved question could change the design, establish a bounded Task or child with competing hypotheses, observation/falsifier, fixed inputs, cost/stop budget, and disposition after result. Keep experiment code test-only and select only the relevant Ctrl+V scenario. A negative/unknown result is not a license to guess a fix. Do not rerun already proven scopes unless identities, scope or a real question warrant it.
- Delivery: decide the design against evidence, implement only the justified slice, compare old/new or positive/negative controls as applicable, review contracts, verify on actual target where needed, preserve observed Evidence and use real routed Handoff only when operator participation is necessary. Separate model/JVM/native and human acceptance. Preserve the functioning v9/v10 launch path; strict verification and selected experiment remain separate.
- Estimates: initially estimate in focused local analysis/change/check iterations, not calendar deadlines or guaranteed turns. Record ranges and uncertainty, independently mark native availability, two-client needs and operator gates. Re-estimate after the first actual diagnostic or integration evidence; split a repeatedly expanding scope by a tested interface or report the blocker. Track observable gate progress and failed/corrective lineages, not invented percentages or shortened history. No project-total duration without measured product throughput.
- After each bounded outcome: compare actual results to done criteria, update the applicable milestone with a subsequent qualified observation/disposition when needed, reevaluate dependencies, and prepare the next Task only when justified. Preserve older source/activation history and unresolved obligations; use the qualified Reduction process only when publication/recovery/ref closure actually permit it.

## Basis

[Planning Task](../../work/tasks/delivery-planning/001-delivery-plan.task.trace.md) records the new operator intent. The Parent already owns the real milestone order and first near-term work sizes. [Historical baseline](001-3-current-quality.evidence.trace.md) records M1.1 acceptance within historical verified scope, M1.2 open and ZK local limitations. v9/v10 client outcomes are additional scoped evidence, not release acceptance. The prior lengthy activation lineage and repeated Sigma interruptions demonstrate why readiness, planned gates and method reassessment matter.

## Consequences

The Work roadmap is the navigable coordination representation of existing goals, not a duplicate product spec. Existing Task and Evidence paths remain intact and linked. Do not rewrite prior history or create synthetic handoffs. No production/source changes or Sigma test request in this planning iteration.

## Review Conditions

Review after first actual M1.2 diagnostic and next native integration; when a scope crosses ownership boundaries, its estimate repeatedly expands, or operator burden becomes disproportionate. Do not impose a file-count, lineage-length, or estimation metric as a quality goal.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-dependency-ordered-gates.decision.trace.md](001-2-dependency-ordered-gates.decision.trace.md)
  - Value: w6ckzFuEBum0q9VW4mE_f0gU5xdV7KUcGMQu84Vkw7g

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: nkjtw3eL3vwY6yAyUt0s0cYaT9vpTuhaFYwTWdeDnO8