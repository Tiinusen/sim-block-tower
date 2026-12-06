# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Current
  - Current Schema: [tiinex.project.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/project/tiinex.project.v1.schema.md)
  - Created At: 2026-12-03 13:38:29
  - Authors: Forge (ChatGPT)
  - Why: Record actual adoption of the current semantic model while preserving Project identity
  - Summary: SimBlockTower
  - Status: ready/local

---

# SimBlockTower

## Project Identity

- Description: A Minecraft mod implementing a coherent tower-management simulation inspired primarily by SimTower. The player manages a tower and participates physically in the same three-dimensional simulated world.
- Boundary: One existing game project, not a new proof of concept or architecture phase. The product vision and established rules are inherited from D1 and later explicit owner decisions. Tower Havoc supplies structural inspiration only, not game rules.

## Project Purpose And Scope

- Description: Deliver a playable, cohesive and maintainable product in which building, people, travel, businesses, access, time, economy and progression interact. Real bodies and Minecraft interactions coexist with durable logical state. The goal is legitimate gameplay and observable cause and effect, not merely isolated technical passes.
- Boundary: The qualified domain artifacts in `.topics` are the sole active semantic model within the [satisfied migration acceptance condition](specification/verification/001-2-migration-acceptance.condition.trace.md) and [Sigma adoption Decision](specification/verification/001-2-1-1-sigma-adoption.decision.trace.md). Inherited Decisions specify operative rules, not independent evidence of implementation or milestone acceptance. Topics own stable subject boundaries; Decisions own actual rules and technical contracts; Conditions own gates; Evidence owns observations and their limits. Historical documents provide provenance and comparison, not a second operative specification after adoption. No generic date, status, filename or leaf ranking establishes currentness. The Project identity and purpose do not change with milestone progress.

## Parties And Resources

- Relevant Parties: [Sigma](roles/001-1-sigma.role.trace.md) supplies product vision, priorities, balance, real play observations and human acceptance; [Forge](roles/001-2-forge.role.trace.md) owns technical architecture, development, verification, integration, planning and continuity within the approved boundary. Role identity is separate from holder assignment.
- Relevant Resources: Begin with [Gameplay](specification/gameplay/001-gameplay.trace.md), including the physical tower simulation Decision and its original SimTower manual reference; [Architecture](specification/architecture/001-architecture.trace.md) supplies the common runtime contracts. [Engineering](specification/engineering/001-engineering.trace.md) owns delivery and implementation boundaries; [Verification](specification/verification/001-verification.trace.md) owns evidence discipline and acceptance conditions.
- Product domains: [Tower establishment](specification/tower/001-tower.trace.md), [multiplayer](specification/multiplayer/001-multiplayer.trace.md), [reception](specification/reception/001-reception.trace.md), [calendar](specification/time/001-time.trace.md), [construction](specification/construction/001-construction.trace.md), [transport](specification/transport/001-transport.trace.md), [people](specification/people/001-people.trace.md), [rooms](specification/rooms/001-rooms.trace.md), [services](specification/services/001-services.trace.md), [economy](specification/economy/001-economy.trace.md), [security](specification/security/001-security.trace.md), [progression](specification/progression/001-progression.trace.md). Read the relevant domain contracts and scoped Evidence for the actual work, rather than reconstructing chronological delivery history.
- Historical resources: [Historical source and preservation policy](specification/engineering/001-7-historical-reference-recovery.decision.trace.md) owns provenance and archive retirement. Tower Havoc supplies structural inspiration only.

## Coordination State

- Description: Establish the applicable gate from the migration acceptance condition and the actual implementation/acceptance frontier from the [engineering baseline and subsequent state lineage](specification/engineering/001-3-current-quality.evidence.trace.md). Their exact bounded claims, together with relevant domain Evidence, control continuation; do not infer acceptance from a later PASS in another scope. Follow the [project-local lineage convention](specification/decisions/001-project-lineage-structure.decision.trace.md) and qualified current `work/` frontier. Record actual acceptance or supersession explicitly in qualified continuity, rather than updating this Project on every milestone change.
- Boundary: Product work is subject to the applicable acceptance gate and operator authorization. Role, Task lifecycle, currentness, publication and transport are separate axes. Record bounded progress in work artifacts, without creating an alternate product authority.

## Milestones And Outcomes

- Description: The [dependency-ordered product acceptance Decision](specification/engineering/001-2-dependency-ordered-gates.decision.trace.md) owns milestone scope, order and exit boundaries. The intended outcome is first a real playable foundation, then equivalent chunk-independent operation, complete gameplay and final robustness.
- Boundary: Milestone order is not a relaxation of product rules or itself a backlog. Within the accepted project boundary, organize current epics/milestones and their bounded Tasks under `work/` with direct or transitive Project ancestry. Consolidate finished work through qualified reduction; do not make a directory for every Task.

## Interpretation Limits

- Does Not Prove: Full migration coverage, completed product, any milestone acceptance, performance, general chunk continuity, full historical reproduction, or human acceptance of newly proposed changes.
- Must Not Be Treated As: An acceptance receipt, permanent holder assignment, permission to implement outside qualified scope, remote mutation or publication authorization. The preservation policy controls source disposition.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: zv86zeSCSC6GNhJ2yn77RTuCblZ7LVOHag1ldGChpqk