# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:43:44
  - Trace: [001-architecture.trace.md](001-architecture.trace.md)
  - Origin:
    - [relative](001-architecture.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 16:53:06
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Durable operation and physical receipt
  - Status: ready/local

---

# Durable operation and physical receipt

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Durable operation and physical receipt

Use one durable effect chain for each operation:

1. Authenticate a command with `OperationId`, canonical payload hash and expected revision; persist domain intent before install, no side effect.
2. For a 3D effect, establish canonical spatial claim/claim revision and plan revision. Acquire all safe next-step keys or none, nonblocking; retain separate actual occupancy/safety fence.
3. Persist `AttemptFence(OperationId, StepId, AttemptEpoch, Generation)`; only the correct adapter may act, and only with loaded and safe fresh observation.
4. Observe through an inbox (no reentrant aggregate mutation); verify actual world/entity/inventory state, owner/revision and matching epoch.
5. Persist verified effect, aggregate revision and outbox before publishing VERIFIED. Deduplicate consumer inbox for at-least-once delivery; advance saga or DONE only after every dependency has valid acknowledgment.

`DomainOutcome` (legitimate business rule), `PhysicalReceipt` (actual observed effect) and `DeliveryAck` (durable cross-domain receipt) are distinct. One verified cell is not a completed roof; an invoice due is not a cash deposit. An explicitly legal offscreen logical trip need not have an immediate physical body ACK; later materialization remains pending.

Persist/recover across `PREPARED`, `ATTEMPTED`, `PHYSICAL_OBSERVED`, `VERIFIED`, `DONE`; disk and Minecraft chunk/inventory can diverge. Failed persist cannot publish success, and the affected resource becomes `UNKNOWN/QUARANTINE`. `ATTEMPTED + after` following a crash is not automatically VERIFIED. I0 v0.1's `RED-GW-01`, `RED-SCH-02`, `RED-GW-03/04` are historical negative controls, not evidence of still-open current failures.

At I0.18zk, `JournalEngine` plans, durably appends and installs; `AsyncCommandLane` serializes owner decisions. Disk thread does not own world/domain; UNKNOWN is not commit. Replay validates frames. `WorldMutationGateway` is the ordinary block effect boundary. `WorldCellsPort.preflight` is advisory WAIT before ATTEMPTED and preserves the original ID; READY is not physical permission. Compare/write repeats permission, observation, neighbors, body and barrier checks after ACK; late conflict is a durable refused-no-write. Preserve foreign blocks; conflict/repair/rebase explicitly.

## Basis

A1.12 §3 and IMPLEMENTATION §§2–3. The later implementation facts refine, but do not supersede, the design boundary.

## Consequences

No false atomicity across storage surfaces, no reentrant state changes from vanilla callbacks, no synthetic receipt or parallel effect engine. For transport group steps, building composition and recovery, use the linked [boundary receipts](001-4-1-boundary-receipts.decision.trace.md), [spatial composition](../construction/001-6-spatial-plan-composition.decision.trace.md) and [ordinary recovery](001-13-ordinary-recovery.decision.trace.md); coverage and independent acceptance remain open. No implication of a second effect chain.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 45–65.
- `IMPLEMENTATION.md` (historical source locator) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 22–31.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: jOedJA1ULkhtiMMiYooDUTIRtLeOu242d1VdwOMChtE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: m5BV0C1lnhtCu97HrAnM3H2pjdBRAAuQnj39WmKirmc