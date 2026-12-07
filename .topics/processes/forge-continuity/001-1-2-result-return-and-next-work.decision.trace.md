# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.transition.definition.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/transition/definition/tiinex.transition.definition.v1.schema.md)
  - Created At: 2026-12-07 14:47:50
  - Trace: [001-1-prepare.transition.trace.md](001-1-prepare.transition.trace.md)
  - Origin:
    - [relative](001-1-prepare.transition.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-07 17:01:54
  - Authors: Forge (ChatGPT)
  - Why: Disambiguate prescribed information return from actual continuing work authority
  - Summary: Qualify result recipient, next actor, responsibility and due signal before carrier choice
  - Status: ready/local

---

# Separate result delivery from authority to continue work

## Decision

Apply this selection gate at every material Forge turn termination, before choosing a carrier or invoking any return/transfer manufacture operation. Within the [Forge continuity Process](001-forge-continuity-process.trace.md), this is the governing semantic check at [Prepare](001-1-prepare.transition.trace.md), rechecked at [Qualify](001-1-1-qualify.transition.trace.md) and immediately before [Transfer](001-1-1-1-transfer.transition.trace.md). It does not create a new transition, expand the Process to same-holder work, or require a new artifact merely to answer the check.

Establish four independent facts from current qualified work and actual user intent:

1. Result recipient: who, if anyone, must receive a bounded result now, and why?
2. Next work actor: who actually performs the next concrete action, and does it require a new holder or real human work?
3. Retained responsibility: who continues to own the remaining technical work, product decisions and acceptance? Identify exact governing work, not only a named Role.
4. Existing return expectation: exact incoming Handoff, declared signal and recipient, bounded outcome/trigger that makes it due, and whether that trigger has actually been established. A return protocol describes how a due return is made, not when it is due. No protocol inferred from a routine progress response or mere Tooling availability.

Choose a disposition using these facts:

| Actual condition | Disposition |
| --- | --- |
| Same authorized Forge continues; no declared result return due | Deliver verified pointerless Workspace checkpoint for material work. No Handoff, operator obligation or fresh mandate inferred. |
| Actual incoming Handoff requires a bounded result return now; Sigma only receives information | Qualify that exact return and deliver the required result. Record that Forge retains technical responsibility and its next concrete action. Do not equate return receipt with technical handover, product acceptance, Task closure, or qualification of a new Forge continuation. |
| Actual Forge holder changes | Select the Forge continuity Process with exact actual controlling technical work, recipient Role/holder and indispensable product/operational grounding. The new Handoff must independently qualify the next work authority. |
| Actual Sigma operator task or decision is necessary | Use the applicable qualified operator transfer or other actual bounded decision route; specify exactly what human action and return are needed. Do not assign routine debugging or mere information receipt as operator work. |
| Both a result return and a real holder transfer are due | Honor the exact operative result-return contract and independently qualify the distinct continuing work route. A single information-return route is not both routes; no automatic role binding from its delivered Workspace. Avoid duplicating material or manufacturing an unnecessary transfer. |
| Read-only/conversational response, with no material work or actual due transfer | Answer without inventing a checkpoint, new Task or Handoff. |
| Facts unresolved or conflicting | Preserve material in verified checkpoint when lawful; disclose the exact unresolved authority, result or recipient condition. Do not invent a completion, silently bypass a due return, or manufacture a false transfer. |

When authoring a future actual Forge-to-Forge Handoff, define its Completion Expectation deliberately. Use signal `none` where the intended transfer is continued technical work and no distinct result-return obligation is intended. If an actual `result`, `disposition` or other return signal is needed, identify its precise bounded outcome, when it becomes due, recipient, and limits in Signal Meaning. Ordinary material-turn checkpoint delivery and progress communication are not that completion trigger unless explicitly required by the actual mandate. Do not set `result` reflexively for every new Forge or retroactively rewrite an existing Handoff. If the recipient must perform a distinct human action, represent it as a genuine bounded operator transfer, not a vague technical continuation. The user can authorize a different explicit return boundary.

Before delivery of a real transfer, compare the selected outgoing route's exact endpoints, controlling artifact, signal, Required Context and actual next work with the disposition above. A Forge recipient must have the intended technical Task or other explicitly authorized bounded work selected; a context candidate alone is not that authority. A Sigma information return is allowed to select a non-Task result boundary. A ready route, a verified hash, an available Workspace, or a filename does not establish a different mandate. Independently rehearse exact recipient grounding with the delivered bootstrap and route where possible; state what is still dependent on actual recipient behavior or externally retained material. Follow qualified manufacture, actual delivery and normal emissions guidance; do not claim remote mutation, recipient acceptance or Task closure. Stable Major selection remains independent under the existing convention.

## Basis

[Second recipient review and exact return replay](../../work/tasks/transport-stability/003-2-2-result-return-and-operational-grounding.evidence.trace.md) confirms the 007-1 incoming result signal and actual 007-1-1 information-return route. The next technical Task was context only, which is correct for that return but insufficient as a new Forge mandate. Existing [operational continuity decision](../../roles/001-2-2-operational-continuity-and-transfer.decision.trace.md) and [role-bound process selection](../../roles/001-2-2-1-forge-holder-continuity-process.decision.trace.md) already distinguish true transfer and checkpoints; this decision resolves the ambiguity around prescribed results and return timing without invalidating the recorded return or weakening any Tooling protocol. Sigma authorized this refinement.

## Consequences

The existing six Transition Definitions remain the single process. This decision adds a conditional pre-manufacture selection check, not another parallel process, extra obligatory result, or new mandatory human review. Recover it as operational context from the role and at the relevant Process positions; include its exact qualified reference in future actual Forge holder transfer Required Context. A valid information return can be finished without delegating technical work or requiring Sigma to debug; a later holder change still needs its own qualified authority. Record blockers and next action proportionately in existing work material, with no repeated report merely because a turn ended. Continue the existing native/product development plan and cost accounting without resetting it.

## Review Conditions

Review against actual same-holder material work, explicitly due result return, actual Forge-holder change, actual Sigma-dependent action, simultaneous due return and holder change, a read-only request, and unresolved/conflicting intent. For each, compare chosen carrier kind, exact governing route/work/signal, retained responsibility and actual operator burden. Negative controls: result not yet due must not trigger return; `none` must not create one; information receipt must not grant Task authority; a new holder must not act from a pointerless checkpoint alone; Major must not be inferred from transport success. These are intended semantic checks, not observed runtime enforcement or empirical passes. Revisit only when actual behavioral evidence, failed qualification, changed contract or qualified Anchor disposition warrants. No confirmed new Tiinex Core defect.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-prepare.transition.trace.md](001-1-prepare.transition.trace.md)
  - Value: dWY8sjQrKIXQWbPYExIZ6sZ0pJcaA8UCk1E7nRFwnl8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: Vau9zQZNNe9QFtWIn3cmdVoDP-Ws9fKT7Jwh6c13w2g