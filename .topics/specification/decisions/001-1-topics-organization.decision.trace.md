# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-05 17:08:51
  - Trace: [001-project-lineage-structure.decision.trace.md](001-project-lineage-structure.decision.trace.md)
  - Origin:
    - [relative](001-project-lineage-structure.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 17:22:07
  - Authors: Forge (ChatGPT)
  - Why: Adopt Sigma-requested structure while preserving causal history
  - Summary: Semantic Topics organization
  - Status: ready/local

---

# Organize Topics by semantic responsibility

## Decision

- State: operative local organization convention for the continued SimBlockTower Workspace, based on Sigma's explicit structural direction. Supersedes only the placement and work-root conventions of the Parent Decision where they differ; does not supersede product rules, acceptance conditions, technical ownership or historical facts.
- Subject: Stable top-level surfaces for processes, specification, roles and delivery work.
- Decision: Keep one Project artifact at the Topics root and the qualified Workspace identity in `.workspaces/`. Use `specification/<domain>/` for existing product and technical topics, governing Decisions and Conditions, including verification obligations; retain domain-local lineages and distinct authorities. Use `processes/` for reusable procedures and `processes/retired/` for superseded versions still required by historical ancestry. Use `roles/` for project parties and `roles/game/` for grounded, independently meaningful in-game actor knowledge. No individual NPC or player Role-schema artifacts existed at this migration boundary; the new game-role Topic navigates the governing domain Decisions instead of inventing roles or assignments.
- Plan: [Maintained delivery plan](../../work/plan/sim-block-tower/001-delivery-plan.trace.md) is a Topic because the carried composition has no qualified dedicated Plan schema and this subject requires ongoing stewardship rather than a one-off execution. Its Parent is Project. Existing major Milestones M1–M4 are direct children, their existing submilestones remain children of their respective major. Keep the qualified Milestone schema. `work/plan/<plan-handle>/` holds plan and milestone lineages; `work/tasks/<work-handle>/` holds bounded task lineages. For new product work anchor each independent root Task to its applicable Milestone; use its own local numeric coordinate and preserve its actual child ancestry. For governance or cross-cutting work not advancing a particular product milestone, retain the truthful controlling Project, Process, Decision or prior Task Parent. Do not invent a Milestone just to satisfy a directory pattern.
- History: Existing source activation and transport-stability root Tasks are explicitly re-anchored to M1.1 and M1.2 respectively. Four major Milestones are explicitly re-anchored to the new plan. All other existing Parent identities are retained; no fake historic handoffs or reset of failed attempts. Original carrier and exact relocation manifest retain old paths and digests. Relocation changes path references and recursively propagated integrity seals, not historical claims. Preserve original raw receipts' recorded paths and hashes as historical facts. The 16 prior Evidence records from the verification topic now reside in `work/verification-of-historical-evidence/`; normative verification Conditions and Decisions remain in `specification/verification/`. Historical evidence is not a new active work backlog; new tests/results belong in the controlling Task lineage.
- Maintenance: Future movement must establish complete material coverage, explicit destination and Parent disposition, compare all affected links and verify the resulting local graph/seals and preserved inputs. Prefer qualified Core maintenance operations; when their current contract cannot express a multi-destination cross-directory Parent migration, use an isolated, reviewed exact projection and independent verification rather than falsely claim a transactional Core Apply. Never mutate the predecessor carrier, publish remotely, or reduce unpublished history merely for cosmetic reasons.

## Basis

[Workspace organization Task](../../work/tasks/workspace-organization/001-topics-reorganization.task.trace.md); Sigma's explicit request for five stable top-level directories and Project-rooted plan; the Parent lineage convention and [rolling delivery planning](../engineering/001-2-1-delivery-planning-discipline.decision.trace.md). Existing product scope, plan ordering and verification history remain in their corresponding moved artifacts.

## Consequences

The active Work frontier is distinguishable from maintained specification and historical evidence. Historical operational workflow and planning Tasks remain traceable under their actual causal Parents, even where that differs from product work. Do not infer completion or acceptance from movement, changed filenames, or new digests. No gameplay, test runner, production or candidate source change is authorized by this structural Decision.

## Review Conditions

Review if a new plan or independently meaningful game role is needed, a genuinely new artifact type becomes qualified, or relocation breaks a verified reference or recovery boundary. Keep product status and estimate reviews in plan/task lineage instead of parallel administration.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-project-lineage-structure.decision.trace.md](001-project-lineage-structure.decision.trace.md)
  - Value: Q4JhkoRrRzmlDYO3R0p2yFw-REP-Eykm2DNkZLCENLM

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: -4OF83MI1YG9tdYvxqGTWuATUckdTdY0Y3qgX6nYWSQ