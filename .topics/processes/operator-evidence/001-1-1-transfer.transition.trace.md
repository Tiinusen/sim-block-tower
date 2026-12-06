# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.transition.definition.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/transition/definition/tiinex.transition.definition.v1.schema.md)
  - Created At: 2026-12-06 01:27:30
  - Trace: [001-1-prepare.transition.trace.md](001-1-prepare.transition.trace.md)
  - Origin:
    - [relative](001-1-prepare.transition.trace.md)
- Current
  - Current Schema: [tiinex.transition.definition.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/transition/definition/tiinex.transition.definition.v1.schema.md)
  - Created At: 2026-12-06 01:27:32
  - Authors: Forge (ChatGPT)
  - Why: Establish independently re-groundable operator workflow boundaries after Sigma audit
  - Summary: Bind and deliver actual operator Handoff
  - Status: ready/local

---

# Bind and deliver actual operator Handoff

## Transition Identity

- Name: Bind and deliver actual operator Handoff
- Version: 1
- Canonical Identifier: sim-block-tower.process.operator-evidence.transfer.v1
- Transition Family: operator-evidence
- Human Label: Bind and deliver actual operator Handoff

## Purpose And Scope

- Purpose: Forge defines the actual responsibility shift, selects the process, qualifies the Handoff and manufactures a route-bearing carrier.
- Semantic Boundary: Reusable position in the explicitly selected project-local operator process; does not execute or prove an actual transfer, technical success or acceptance.

## Input Roles

- candidate-evidence
  - Meaning: Exact locally prepared candidate Evidence.
  - Minimum Count: 1
  - Maximum Count: 1
  - Target Kind: artifact
  - Schema Constraint: tiinex.evidence.v1
  - Acquisition Policy: invocation-provided

## Output Roles

- handoff
  - Meaning: Bounded Handoff identifying From Forge, To Sigma, exact candidate, instructions, exclusions, retained responsibility and return signal.
  - Minimum Count: 1
  - Maximum Count: 1
  - Target Kind: artifact
  - Schema Constraint: tiinex.handoff.v1
  - Generation Binding: target-schema

## Lifecycle And Continuity Effects

### Lifecycle Effects

- create-handoff
  - Target Binding: handoff
  - Effect: create-new
  - Logical Continuity: new-subject
  - Required Materialization Operation: create

### Parent Effects

- continue-candidate-evidence
  - Output Binding: handoff
  - Parent Binding: candidate-evidence
  - Effect: set

## Relation Effects

- none

## Applicability And Conditions

- Applicability Meaning: An actual bounded responsibility transfer is intended, not a checkpoint. Inspect manufactured carrier route, exact selected Handoff and endpoints, closure, integrity and cold orientation. Use exact Tooling routing text separate from runtime intent. A valid route-less Workspace package is not sufficient.
- Unknown Meaning: A missing input, identity, result, authority or material boundary remains unresolved. Do not infer completion.

## Authoring Bindings

- none

## Placement Intent

### Destination Bindings

- work-directory
  - Meaning: Actual existing owning Work directory in the qualified local project.
  - Required: yes

### Output Placements

- handoff-placement
  - Output Binding: handoff
  - Placement Intent: new-materialization
  - Destination Binding: work-directory
  - Naming Authority: explicit-binding
  - Relative To Binding: candidate-evidence
  - Relative Placement Meaning: Same owning work directory and next truthful causal lineage coordinate.

## Interpretation Limits

- Does Not Prove: actual invocation, execution, transfer, evidence truth, acceptance or closure.
- Must Not Be Inferred: new Role mandate or automated runtime support.
- Execution Boundary: Real work artifacts and observations establish what happened. For multi-turn chat dispatch name first instruction and associated attachments with same lineage stem, e.g. 001-cold-start.md and 001-tiinex-001.handoff-package.zip; response material 001-1-image-1.png etc.; subsequent instruction 001-1-1-continue.md and subsequent response 001-1-1-1-*; pre-name outgoing files so Sigma need not rename them. Keep routing separate from task intent.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-prepare.transition.trace.md](001-1-prepare.transition.trace.md)
  - Value: NfPAdYOMTytjj6BNYGZSJu0cnhRH8QKYnd6Jvs3tCKI

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: arMU0KvQNFOVlcmJBW-DBbL5s7EwJdBPfpz3v4yiuhE