# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:43:10
  - Trace: [001-reception.trace.md](001-reception.trace.md)
  - Origin:
    - [relative](001-reception.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 16:23:44
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Physical key interaction and leasing
  - Status: ready/local

---

# Physical key interaction and leasing

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Physical key interaction and leasing

- The player obtains a physical key item at the issue station. Empty-hand right-click on a waiting villager shows the requested room type; right-click with the appropriate key opens a small rental dialogue, allowing the player to choose rent and confirm. If accepted, register the agreement and hand the key to the NPC.
- Admit applicants only for genuinely free qualified premises of the desired type. Arrival is delayed and variable (typically no earlier than about one game day); waiting is finite. Business starts only when the responsible tenant/manager actually arrives, not at key handover.
- Key returns use another queue and station. Departing residents physically return the key before leaving; returned keys become available according to agreement state. One durable key register underlies the inventory view; simultaneous players cannot withdraw the same key.
- Authorized Disable invokes [room termination and editing](../rooms/001-2-disable-edit.decision.trace.md), not a reception-owned lease transition. Begin the durable physical key-return case immediately; the same person must travel to the return station. No teleportation, simultaneous old/new active keys for one premise, or fake receipt.
- A current Condo holder or responsible Office person may be offered a valid new key to a free qualified premise of the same type. Invoke [direct relocation](../rooms/001-3-tenure-relocation.decision.trace.md), never Disable followed by a new lease. Key issue, reservation, settlement and tenure transition belong to its single durable transfer case; reception provides the physical key exchange and verified old-key return. Exact interaction UX and handover ordering remain open.
- Authorized tower members can order new/replacement keys through the computer via the key system, without duplicating agreements. A dropped or lost key must not block a business forever.

## Basis

D1 §3.3 contains both ordinary issue/return and explicit Disable/voluntary relocation rules.

## Consequences

Physical key presence and server contract authority must be reconciled, not treated as identical. The linked tenancy contracts own occupancy and identity; [revenue settlement](../economy/001-1-revenue-settlement.decision.trace.md) owns the associated money effects. Reception is a physical interaction boundary, not a second tenancy or economic owner.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 155–168.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-reception.trace.md](001-reception.trace.md)
  - Value: PirEwRofDYUdI0d33_o5SsUecMHrlMKC1Z3ELee1DKc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: oLFIRN5Bs0IoxNgYBrYgqfguwbJyQ_iISdpPeRBcWpw