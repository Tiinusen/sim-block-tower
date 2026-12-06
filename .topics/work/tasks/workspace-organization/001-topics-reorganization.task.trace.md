# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-05 17:08:51
  - Trace: [001-project-lineage-structure.decision.trace.md](../../../specification/decisions/001-project-lineage-structure.decision.trace.md)
  - Origin:
    - [relative](../../../specification/decisions/001-project-lineage-structure.decision.trace.md)
- Current
  - Current Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 17:18:05
  - Authors: Forge (ChatGPT)
  - Why: Sigma requests a smaller, clearer artifact hierarchy
  - Summary: Organize Topics workspace
  - Status: ready/local

---

# Organize the Topics workspace into stable semantic surfaces

## Objective

At Sigma's request, reduce the top-level Topics directories, make the delivery plan and its milestone/Task hierarchy navigable, consolidate processes, and distinguish project parties from game roles. Preserve the actual product and historical work evidence.

## Done Criteria

- Use a single Project-rooted maintained delivery plan with four major milestones and their existing submilestones; link substantive product work roots to their corresponding milestone without losing existing child lineage or original causal context.
- Organize specification, processes, work plans, work tasks and roles by meaning. Preserve the old process version and historical evidence, not as active duplicate procedures. Do not invent player/NPC Role artifacts where product rules currently own those concepts.
- Project all path and explicit Parent changes over the complete carried Workspace, rebase local links and regenerate affected seals and Parent digests. Preserve exact prior source identities in a reversible mapping, distinguish approved Parent changes from ordinary path moves, and check links, graph, schemas and recovery.
- Preserve product, candidate, test and historical evidence bytes; only change necessary live navigation or maintenance material. No new gameplay implementation or operator test.

## Scope

Forge owns local structural maintenance. Sigma explicitly requested this organization and authorized a Project-rooted plan; no remote Git publication, removal of historic sources or altered acceptance criteria. Use the existing exact predecessor carrier as recovery source. If tooling cannot safely express a move or Parent change, record the limitation and qualify a separate local candidate before delivery.

## Dependencies

- [Project](../../../001-sim-block-tower.project.trace.md)
- [Previous lineage convention](../../../specification/decisions/001-project-lineage-structure.decision.trace.md)
- [Planning discipline](../../../specification/engineering/001-2-1-delivery-planning-discipline.decision.trace.md)

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-project-lineage-structure.decision.trace.md](../../../specification/decisions/001-project-lineage-structure.decision.trace.md)
  - Value: Q4JhkoRrRzmlDYO3R0p2yFw-REP-Eykm2DNkZLCENLM

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 29QYtwEgxcP6UYiPDDa6JqvXtSqpaxOmXQkUIo32RXI