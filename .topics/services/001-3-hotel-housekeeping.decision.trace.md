# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:11:04
  - Trace: [001-services.trace.md](001-services.trace.md)
  - Origin:
    - [relative](001-services.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 16:46:02
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Hotel occupancy, cleaning and infestation
  - Status: ready/local

---

# Hotel occupancy, cleaning and infestation

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Hotel occupancy, cleaning and infestation

- Real booking/arrival → occupied → checkout/dirty → active cleaning → clean available. Dirty room remains unavailable to next guest. Hotel owns dirt independent of structure validity, not Classifier deleting reservations. Hotel single, double and suite distinct profiles; same calendar and financial journal.
- Housekeeping has durable worker identities and shifts, real time/transport/service-lift access; only actual staff capacity and reachability complete work. Visible travel and cleaning in loaded tower, equivalent eligible logical work offscreen. Persistent cleaning failure lowers income/evaluation and may progress to pest infestation. The inherited design adopts demolition and rebuilding as the severe-stage consequence, through the ordinary safe ordered process; it is not merely a possible cosmetic effect. No sudden hidden block writes. Exact infestation duration and whether costly eradication is an option unresolved.
- VIP judges actual suite cleanliness. Manual six cleaners per facility, historical ~19 rooms per cleaner and several days neglect are comparison only, not universal mod constants.

## Basis

D1 §§15.1,16.2. [Room definition](../rooms/001-4-room-definition.decision.trace.md).

## Consequences

Separate booking, cleaning, actual functional room state and revenue. No free offscreen housekeeping.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 673–682.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-services.trace.md](001-services.trace.md)
  - Value: dv6myrygsm9Ahl3nobOQWIAfPvxdQ3Padtkaqc7m-6o

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: amhAe3uOT0ef-BX2uglE8Ba5qplwRVHQ_TQM5T3DBcc