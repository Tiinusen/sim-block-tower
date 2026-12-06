# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.process.v1](https://github.com/Tiinex/docs/blob/2262a1c4b35e887d116d0d01a864074a9f1641c2/.topics/.schemas/process/tiinex.process.v1.schema.md)
  - Created At: 2026-12-06 01:26:06
  - Trace: [001-operator-evidence-process.trace.md](001-operator-evidence-process.trace.md)
  - Origin:
    - [relative](001-operator-evidence-process.trace.md)
- Current
  - Current Schema: [tiinex.transition.definition.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/transition/definition/tiinex.transition.definition.v1.schema.md)
  - Created At: 2026-12-06 01:27:30
  - Authors: Forge (ChatGPT)
  - Why: Establish independently re-groundable operator workflow boundaries after Sigma audit
  - Summary: Ground and prepare a bounded operator candidate
  - Status: ready/local

---

# Ground and prepare a bounded operator candidate

## Transition Identity

- Name: Ground and prepare a bounded operator candidate
- Version: 1
- Canonical Identifier: sim-block-tower.process.operator-evidence.prepare.v1
- Transition Family: operator-evidence
- Human Label: Ground and prepare a bounded operator candidate

## Purpose And Scope

- Purpose: Forge identifies the controlling work, checks qualified rules and historical recipes, establishes an explicit Task before new implementation and verifies what can be verified locally.
- Semantic Boundary: Reusable position in the explicitly selected project-local operator process; does not execute or prove an actual transfer, technical success or acceptance.

## Input Roles

- task
  - Meaning: Actual authorized bounded Task.
  - Minimum Count: 1
  - Maximum Count: 1
  - Target Kind: artifact
  - Schema Constraint: tiinex.task.v1
  - Acquisition Policy: invocation-provided

## Output Roles

- candidate-evidence
  - Meaning: Evidence of exact candidate identity, checks, criteria, blockers, user action and expected return.
  - Minimum Count: 1
  - Maximum Count: 1
  - Target Kind: artifact
  - Schema Constraint: tiinex.evidence.v1
  - Generation Binding: target-schema

## Lifecycle And Continuity Effects

### Lifecycle Effects

- create-candidate-evidence
  - Target Binding: candidate-evidence
  - Effect: create-new
  - Logical Continuity: new-subject
  - Required Materialization Operation: create

### Parent Effects

- continue-task
  - Output Binding: candidate-evidence
  - Parent Binding: task
  - Effect: set

## Relation Effects

- none

## Applicability And Conditions

- Applicability Meaning: Use only where operator-only execution is genuinely needed. Identify known failure conditions and collect results at meaningful stages. Ctrl+B remains ordinary Build, Ctrl+V selected automatic Test. Keep generated output disposable under dist. Do not request speculative operator debugging.
- Unknown Meaning: A missing input, identity, result, authority or material boundary remains unresolved. Do not infer completion.

## Authoring Bindings

- none

## Placement Intent

### Destination Bindings

- work-directory
  - Meaning: Actual existing owning Work directory in the qualified local project.
  - Required: yes

### Output Placements

- candidate-evidence-placement
  - Output Binding: candidate-evidence
  - Placement Intent: new-materialization
  - Destination Binding: work-directory
  - Naming Authority: explicit-binding
  - Relative To Binding: task
  - Relative Placement Meaning: Same owning work directory and next truthful causal lineage coordinate.

## Interpretation Limits

- Does Not Prove: actual invocation, execution, transfer, evidence truth, acceptance or closure.
- Must Not Be Inferred: new Role mandate or automated runtime support.
- Execution Boundary: Real work artifacts and observations establish what happened.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-operator-evidence-process.trace.md](001-operator-evidence-process.trace.md)
  - Value: EgEO1i5R9NSr8vI6uBh2FzKamox_xGbOlRvSqxMFzj8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 6r_uDgDOnMeuzbzMn3XDFN_bwoKh7eZevFLE02YaIzw