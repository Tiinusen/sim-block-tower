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
  - Created At: 2026-12-06 17:55:30
  - Authors: Forge (ChatGPT)
  - Why: Apply Sigma-approved project organization and process guidance
  - Summary: Forge tooling anomaly reporting convention
  - Status: ready/local

---

# Separate Tiinex tooling anomalies from product engineering

## Decision

- State: governing project-local working convention, explicitly requested by Sigma.
- Subject: Forge shall select the [Tiinex tooling defect and feedback Process](../processes/tiinex-tooling-feedback/001-tiinex-tooling-feedback-process.trace.md) whenever an actual tooling anomaly materially blocks, changes, or adds cost to an authorized work action. This is separate from the product Task's technical defect and acceptance criteria.
- Workarounds may be temporary and proportionate only under the process disposition criteria, with reproducible evidence, explicit verification and retirement trigger. No silent bypass, false positive assignment or integrity/authority weakening.
- For material anomalies, prepare actionable feedback before the next meaningful checkpoint and preserve actual delivery state. Critical integrity/authority risks require prompt reporting and stop the affected action; minor limitations are consolidated. Do not equate feedback authored with feedback delivered or fixed.
- Continue independent product work where safe; never require Sigma to perform routine tooling diagnosis or become an ongoing message broker. Use an authorized existing Anchor route where available; otherwise provide a single consolidated relay at the appropriate checkpoint. No remote writes are implied.

## Basis

Sigma's explicit direction to separate tooling problems and leave Anchor feedback even where temporary workarounds are appropriate; [process catalog](../processes/001-processes.trace.md), [game-role incident](../work/tasks/tiinex-tooling-feedback/001-1-assignment-mode-and-capability-observations.evidence.trace.md) and [pending feedback](../work/tasks/tiinex-tooling-feedback/001-1-1-1-anchor-tooling-feedback.trace.md).

## Consequences

New Forge sessions should recover this working convention alongside Forge's role, the governing plan and active product Task. Workaround and upstream status are distinguishable; report pending feedback without allowing unrelated tooling maintenance to displace the critical product path. No new operational holder mode, general Process authority or product milestone acceptance is introduced.

## Review Conditions

Review on an actual Anchor disposition, qualified capability change, repeated workaround cost or evidence that the convention fails to separate issues. Do not reopen earlier historical incidents without material new evidence.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-forge.role.trace.md](001-2-forge.role.trace.md)
  - Value: KQdNmHk59H-IdX53uKubKE2eUOWtA7RD1n8S1D3GEbg

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: -HNWP0YkXzp0ls1jG6ipoHtpGy5etk50msThyHVD8pc