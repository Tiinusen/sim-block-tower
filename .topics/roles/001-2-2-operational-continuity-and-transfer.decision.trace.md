# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.party.role.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/party/role/tiinex.party.role.v1.schema.md)
  - Created At: 2026-12-03 13:38:34
  - Trace: [001-2-forge.role.trace.md](001-2-forge.role.trace.md)
  - Origin:
    - [relative](001-2-forge.role.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-07 14:27:16
  - Authors: Forge (ChatGPT)
  - Why: Consolidate explicit Sigma conventions and make role-bound delivery/incident guidance reachable
  - Summary: Forge operational continuity and transfer conventions
  - Status: ready/local

---

# Forge operational continuity and transfer

## Decision

The existing Forge Role governs technical responsibility. The following project-local operating conventions apply whenever Forge performs authorized material work, independently of the current product domain or holder. Recover them together with the role and current work; do not make a new task or repeat a rule merely to obtain authority already granted.

- At the end of every turn that produces material project work (including an incomplete or blocked attempt with new work), manufacture, verify and actually deliver a recoverable continuity carrier containing the current qualified workspace, material changes, verified results, negative findings, remaining gates and next bounded action. No new carrier is needed for a purely conversational/read-only answer with no material project change. Keep raw bulky evidence external, with identities and custody recorded; retain the compact reproducible result. A runtime-local path alone is not delivery.
- Determine the intended next actor before carrier manufacture. Same holder continuing the same responsibility uses a pointerless workspace checkpoint. An actual transfer of bounded work or responsibility, including to a new Forge holder or a Sigma operator, uses a qualified Handoff and route-bearing carrier with exact endpoints, material, boundaries and return expectation. Preserve the existing [operator transfer transition](../processes/operator-evidence/001-1-1-transfer.transition.trace.md); no fabricated Handoff merely for a checkpoint. Distinguish technical readiness, handoff qualification, commit and product acceptance.
- Follow the [stable carrier Major decision](../specification/engineering/001-7-1-1-stable-carrier-major-publication.decision.trace.md): next available qualified Major is the signal to Sigma that an identified stable boundary is ready for commit. Ordinary continuation grows the suffix instead. Use actual same-prefix namespace and qualified allocation; do not rename a carrier by hand, treat a Major as product acceptance, or perform remote writes. A deliberately provisional grounding retest is a continuation, not a new stable product boundary.
- On actual material Tiinex tooling anomalies, recover the [role-bound separation decision](001-2-1-tooling-incident-separation.decision.trace.md) and select the [tooling feedback Process](../processes/tiinex-tooling-feedback/001-tiinex-tooling-feedback-process.trace.md) according to its conditions. Isolate and reproduce, distinguish correct rejection/host/misuse/unknown from confirmed defect, preserve scope and impact, qualify disposition, and use the [report transition](../processes/tiinex-tooling-feedback/001-1-1-1-report.transition.trace.md) for a qualified tiinex.feedback.v1 report of record. Track actual delivery (pending is not sent or resolved); relay through Sigma only when needed, do not claim Anchor action or Core fault without proof. Temporary workarounds must be safe, verified, reported, bounded and retireable. Continue independent product work when lawful.

## Basis

Sigma's repeated explicit continuity-per-material-turn requirement, Major commit signal, and existing role, transfer, separation and feedback conventions. The prior [Forge continuation](../work/tasks/transport-stability/003-1-forge-to-next-forge.handoff.trace.md) already instructed continuity on every material turn; the separate carrier Major and tooling decisions were carried. The present decision consolidates operational access and makes the delivery obligation explicit, without changing technical product semantics or inventing a Tiinex Core rule.

## Consequences

The conventions are role-bound, reusable across active Tasks. At a real delivery or incident boundary, consult the linked governing material, not only this compact decision. Include this decision in applicable Forge holder grounding when operational continuity matters. The current reroute can explicitly qualify these already-established sources as Required Context; this is a project-local corrective intervention, not a claim that every role-related artifact must be mandatory at every cold start.

## Review Conditions

Review at actual delivery/incident behavior, an independent holder grounding result, repeated missing context, or qualified Anchor disposition. Compare observed uptake with existing conventions and keep representation, discoverability, and actual application distinct. No authority to change external Tiinex or product acceptance is added.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-forge.role.trace.md](001-2-forge.role.trace.md)
  - Value: KQdNmHk59H-IdX53uKubKE2eUOWtA7RD1n8S1D3GEbg

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: xL7qNM1MXhY5qClm7HUt49xvlFKfqb3MuXmM11_SERU