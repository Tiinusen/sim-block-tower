# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Current
  - Current Schema: [tiinex.project.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/project/tiinex.project.v1.schema.md)
  - Created At: 2026-12-03 13:38:29
  - Authors: Forge (ChatGPT)
  - Why: Correct unintended Parent cycle in unaccepted migration candidate; preserve project identity and body.
  - Summary: SimBlockTower
  - Status: ready/local

---

# SimBlockTower

## Project Identity

- Description: A Minecraft mod implementing a coherent tower-management simulation inspired primarily by SimTower. The player manages a tower and participates physically in the same three-dimensional simulated world.
- Boundary: One existing game project, not a new proof of concept or architecture phase. The product vision and established rules are inherited from D1 and later explicit owner decisions. Tower Havoc supplies structural inspiration only, not game rules.

## Project Purpose And Scope

- Description: Deliver a playable, cohesive and maintainable product in which building, people, travel, businesses, access, time, economy and progression interact. Real bodies and Minecraft interactions coexist with durable logical state. The goal is legitimate gameplay and observable cause and effect, not merely isolated technical passes.
- Boundary: Preserve all normative rules, technical contracts and applicable historical learning while extracting their current meaning into linked, English Tiinex artifacts. The [migration acceptance lineage](verification/001-2-migration-acceptance.condition.trace.md) governs adoption of this semantic representation, retirement of inherited documents and permission to begin product work. Do not maintain parallel semantic authorities. The Project identity and purpose do not change with milestone progress.

## Parties And Resources

- Relevant Parties: [Sigma](roles/001-1-sigma.role.trace.md) supplies product vision, priorities, balance, real play observations and human acceptance; [Forge](roles/001-2-forge.role.trace.md) owns technical architecture, development, verification, integration, planning and continuity within the approved boundary. Role identity is separate from holder assignment.
- Relevant Resources: [Historical source and preservation policy](engineering/001-7-historical-reference-recovery.decision.trace.md) owns provenance and archive retirement. [Engineering baseline and subsequent state lineage](engineering/001-3-current-quality.evidence.trace.md) records bounded implementation and acceptance observations. [Tower Havoc](https://github.com/Tiinusen/boardgame-tower-havoc) is an orientation reference, not normative or a Parent.

## Coordination State

- Description: Use the qualified current state in the migration-acceptance and engineering evidence lineages, not the creation date, textual status or mere leaf topology. Record actual acceptance or supersession explicitly in qualified continuation; do not rewrite this Project when a milestone changes.
- Boundary: Product work is subject to the applicable acceptance gate and operator authorization. Role, Task lifecycle, currentness, publication and transport are separate axes. Record bounded progress in work artifacts after migration approval, without creating an alternate product authority.

## Milestones And Outcomes

- Description: Retain the accepted planning order as project context, not active Tasks: M1 playable foundation chain (M1.1 runtime/physical base; M1.2 body, movement, transport and builder access; M1.3 physical economy and keys; M1.4 legitimate construction; M1.5 coherent business operation), M2 general chunk continuity, M3 breadth of gameplay, M4 robustness and final acceptance.
- Boundary: M1.2 covers common physical transport mechanics, multiple players and NPCs, representative intermediate-floor exchange, ordinary local recovery, representative profile compatibility, scaffold and cadence. Full construction belongs to M1.4, general chunk parity to M2, full variant catalogue to M3, extreme robustness to M4. This is the approved technical planning distinction, not a relaxation of rules. Subject to the migration gate, organize current epics/milestones and their bounded Tasks under `work/` with direct or transitive Project ancestry. Consolidate finished work through qualified reduction; do not make a directory for every Task.

## Interpretation Limits

- Does Not Prove: Full migration coverage, completed product, any milestone acceptance, performance, general chunk continuity, full historical reproduction, or human acceptance of newly proposed changes.
- Must Not Be Treated As: An acceptance receipt, permanent holder assignment, permission to implement outside qualified scope, remote mutation or publication authorization. The preservation policy controls source disposition.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: PHpLyJyVqOdgD198q3EzoJ2dRHEiO6QJpSwIBUpNVLY