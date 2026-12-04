# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:29
  - Trace: [001-construction.trace.md](001-construction.trace.md)
  - Origin:
    - [relative](001-construction.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:00:34
  - Authors: Forge (ChatGPT)
  - Why: Complete exact source-delta review and maintain one semantic owner; preserve historical limitations without implementation.
  - Summary: Purchased work, cell ownership and demolition
  - Status: ready/local

---

# Purchased work, cell ownership and demolition

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Purchased work, cell ownership and demolition

- Purchase registers desired final state and common outstanding cell-action ledger with order origin and assigned crew, not a fixed instruction to place already-correct cells. New valid bought room/transit may explicitly supersede older planned roof/cells; ordinary new roof/floor cannot override other owners by default. Overwrite policy, owner and safety check required. Never two conflicting active cell jobs; stale builder cannot act after revision change.
- Each bought build/demolition can have its own crew. Crew owns tasks, not permanent space; when no tasks remain returns through reception and leaves. Player placing correct block prevents duplicated work. If old office demolition overlaps new Condo purchase, reuse correct existing blocks, stop obsolete demolition and do remaining diff only.
- Deregistration/deconstruction of registered rooms/installations is explicit project/demolition action, normally visible crew; ordinary legal breaking does not alone deregister room/lift/shell. Manual building/breaking permitted under normal rules. No writes outside zone, through active lift or over unknown protected blocks/inventory. Only actual world readback or separately authorized logical offscreen transition can count its respective completion; never false physical receipt.
- Price accounts for existing/reused materials/work and possible crew startup fee. Avoid double charges/refunds, free order spam and exploitative switching. Exact labor/demolition price, payment timing, cancellation/reservation/refund and conflicts with existing physical construction remain open.

- An older still-unwritten planned cell can be superseded under its authorized plan policy, including removal of its exact PREPARED operation in the same frame. ATTEMPTED or already physically verified work is not such a cancellation; use [ordinary recovery](../architecture/001-13-ordinary-recovery.decision.trace.md). Explicit AIR cells carry ownership like solid blocks. A matching manual edit needs fresh authorized provenance, not simply the expected fingerprint. A cancelled prerequisite blocks its remaining dependents until replan/cancel, rather than silently making them complete. The historical section-size and prerequisite-count limits were technical bounds, not construction or pricing rules.

## Basis

D1 §7; shared [physical resources](../architecture/001-3-physical-resources.decision.trace.md) and [durable operation](../architecture/001-4-durable-operation.decision.trace.md).

## Consequences

BuildPlanRegistry governs cell plan; gateway governs physical effect; finance owns money. A newer plan cannot bypass active occupancy fences. Two exact R7.79 historical policy tests replayed locally (RoomSitePolicy 18 checks, MarkerSitePolicy 5 checks). A matching own tool or compatible block is CORRECT rather than new debris; air is MISSING, an otherwise protected block is PROTECTED, remaining incompatible material is DEBRIS. This classification alone grants no permission to remove anything. The old marker predicate accepts its original position without requiring it to be vacant, while relocation requires a vacant destination; both still need actual identity, live revision, chunk and write-authority checks. [Exact source and tests](../../experiments/preserved/poc-recipes/checks/standalone-policy-source-manifest.json), `make test EXPERIMENT=poc-policies`. Pure classification proof only, not a native write receipt.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 265–289.
- Historical `I0.4a-DOMANKONTRAKT.md` — SHA-256 `1601a7c94e925ce12c99f3a420f927321dfb8972c789ec58661c6243c3c191fd`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-construction.trace.md](001-construction.trace.md)
  - Value: M_xOzYEDlpepoV7G6oR7mcVkmz16vWVqmFLjZYyl0GE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: NGNXR_H_ifRs3pbsJx_PyXdlq_8nnINI5XuKvB5GQwc