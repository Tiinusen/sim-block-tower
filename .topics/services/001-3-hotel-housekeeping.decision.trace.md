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
  - Why: Consolidate exact early historical domain contracts at their existing owner; preserve source and scope without introducing new implementation or balance rules.
  - Summary: Hotel occupancy, cleaning and infestation
  - Status: ready/local

---

# Hotel occupancy, cleaning and infestation

A hotel room earns money by hosting a real guest. Between guests it must become usable again through actual housekeeping. A booking, a clean room and a completed stay are different facts.

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Hotel occupancy, cleaning and infestation

- Real booking/arrival → occupied → checkout/dirty → active cleaning → clean available. Dirty room remains unavailable to next guest. Hotel owns dirt independent of structure validity, not Classifier deleting reservations. Hotel single, double and suite distinct profiles; same calendar and financial journal.
- Housekeeping has durable worker identities and shifts, real time/transport/service-lift access; only actual staff capacity and reachability complete work. Visible travel and cleaning in loaded tower, equivalent eligible logical work offscreen. Persistent cleaning failure lowers income/evaluation and may progress to pest infestation. The inherited design adopts demolition and rebuilding as the severe-stage consequence, through the ordinary safe ordered process; it is not merely a possible cosmetic effect. No sudden hidden block writes. Exact infestation duration and whether costly eradication is an option unresolved.
- VIP judges actual suite cleanliness. Manual six cleaners per facility, historical ~19 rooms per cleaner and several days neglect are comparison only, not universal mod constants.

- Historical hotel model separates a stay's checkout and actual departure. A dirty room with a remaining guest cannot enter cleaning. One guest booking or cleaning mandate per person; an already checked-in guest may undertake an ordinary other visit, but checkout must not bypass that outstanding visit. Require real cleaner arrival, current job/lease and approved access, the full cleaning interval and actual completion evidence. An interrupted clean does not mark the room clean or magically complete the worker's trip. The older JVM test used synthetic observations and WALK access; it does not qualify the actual service-lift or housekeeping facility.

## Basis

D1 §§15.1,16.2. [Room definition](../rooms/001-4-room-definition.decision.trace.md).

## Consequences

Separate booking, cleaning, actual functional room state and revenue. No free offscreen housekeeping.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 673–682.
- Historical `I0.13a-DOMANKONTRAKT.md` — SHA-256 `2dfb61937eb57b8e51ee502649d514a0dc41588227cf5e23415df8013d857440`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `I0.6a-DOMANKONTRAKT.md` — SHA-256 `12f8ea11eb36702434d6d78527eeda40b6a47983c2b2381dfe035c70c4ef4e1b`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-services.trace.md](001-services.trace.md)
  - Value: dv6myrygsm9Ahl3nobOQWIAfPvxdQ3Padtkaqc7m-6o

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 4fZQOIo0ZxYIfSqe0yhAOaDyWio53kC5oYZV2QPlA5s