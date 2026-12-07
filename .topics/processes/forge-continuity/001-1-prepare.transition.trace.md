# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.process.v1](https://github.com/Tiinex/docs/blob/2262a1c4b35e887d116d0d01a864074a9f1641c2/.topics/.schemas/process/tiinex.process.v1.schema.md)
  - Created At: 2026-12-07 14:47:47
  - Trace: [001-forge-continuity-process.trace.md](001-forge-continuity-process.trace.md)
  - Origin:
    - [relative](001-forge-continuity-process.trace.md)
- Current
  - Current Schema: [tiinex.transition.definition.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/transition/definition/tiinex.transition.definition.v1.schema.md)
  - Created At: 2026-12-07 14:47:50
  - Authors: Forge (ChatGPT)
  - Why: Make the distinct reusable holder transfer boundary explicitly qualified
  - Summary: Forge holder transfer: prepare
  - Status: ready/local

---

# Prepare the exact bounded continuation

## Transition Identity

- Name: Prepare the exact bounded continuation
- Version: 1
- Canonical Identifier: sim-block-tower.process.forge-continuity.prepare.v1
- Transition Family: forge-continuity
- Human Label: Prepare the exact bounded continuation

## Purpose And Scope

- Purpose: Outgoing Forge selects actual next holder and controls, consolidates current product and operational grounding, records verified and negative findings, and makes unfinished work safely recoverable.
- Semantic Boundary: Reusable position in the explicitly selected Forge continuity Process; no proof of actual invocation or independent authority.

## Input Roles

- work
  - Meaning: The actual controlling Task, or explicitly authorized bounded work artifact; identity and currentness must qualify.
  - Minimum Count: 1
  - Maximum Count: 1
  - Target Kind: artifact
  - Acquisition Policy: invocation-provided

- current-material
  - Meaning: Applicable qualified Role, Decisions, plan, acceptance conditions, evidence, current-source identities, remaining gates and prior Handoff where applicable.
  - Minimum Count: 1
  - Maximum Count: unbounded
  - Target Kind: artifact
  - Acquisition Policy: invocation-provided

- transfer-intent
  - Meaning: Actual Sigma-authorized holder-change intent, target context and any explicitly requested review.
  - Minimum Count: 1
  - Maximum Count: 1
  - Target Kind: non-artifact
  - Acquisition Policy: invocation-provided

## Output Roles

- prepared-context
  - Meaning: Bounded outgoing continuation context, exact controlling work/material identities, open questions, costs/estimates, and explicit next actor/retained responsibility.
  - Minimum Count: 1
  - Maximum Count: 1
  - Target Kind: non-artifact

## Lifecycle And Continuity Effects

### Lifecycle Effects

- create-prepared-context
  - Target Binding: prepared-context
  - Effect: create-new
  - Logical Continuity: no-subject-effect

### Parent Effects

- none

## Relation Effects

- none

## Applicability And Conditions

- Applicability Meaning: Only for an actual intended Forge holder change. Compare against the latest qualified Workspace and any real returned work; do not omit negative evidence, stale assumptions, unlanded recipes, unresolved host dependencies or actual work costs. Record where large external evidence is retained and exactly how to retrieve it. Reconcile divergent branches only via an explicitly qualified merge/reconciliation; preserve original material. If no holder change is intended, stop this process and use ordinary material-turn checkpoint (or actual governing result return) rather than invent a Handoff. Do not select a Major solely because of a new holder.
- Unknown Meaning: A missing input, identity, result, authority or material boundary remains unresolved; preserve exact material and report the blocker rather than manufacture success.

## Authoring Bindings

- none

## Placement Intent

### Destination Bindings

- none

### Output Placements

- prepared-context-placement
  - Output Binding: prepared-context
  - Placement Intent: no-materialization

## Interpretation Limits

- Does Not Prove: actual invocation, execution, transfer, evidence truth, acceptance or closure.
- Must Not Be Inferred: new Role mandate or automated runtime support.
- Execution Boundary: Prefer small current artifacts and qualified pointers to raw or historical material; no unnecessary repetition. Unfinished work is a legitimate transfer with open gates, not a completed Task. No recipient review has yet occurred.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-forge-continuity-process.trace.md](001-forge-continuity-process.trace.md)
  - Value: QwN5NZ5dMu1mv6onAzkasWWtUDc92SKl59oz0ta3dIg

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: dWY8sjQrKIXQWbPYExIZ6sZ0pJcaA8UCk1E7nRFwnl8