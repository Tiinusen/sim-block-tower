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
  - Created At: 2026-12-03 14:11:10
  - Authors: Forge (ChatGPT)
  - Why: Complete exact source-delta review and maintain one semantic owner; preserve historical limitations without implementation.
  - Summary: Medical, parking, ramps and metro
  - Status: ready/local

---

# Medical, parking, ramps and metro

A parking space or metro station changes how people can actually reach the tower. It is not a decorative unlock token: the entrance, route, capacity and return must work.

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Medical, parking, ramps and metro

- Medical Center is actual registered accessible capacity-limited support service for relevant demand (notably offices) and progression, not decorative star key or advanced invented disease engine. Exact need, staff and visible visit profile open.
- Parking underground, connected ramp and real route to rest of tower; distinguish space capacity, access and arrivals. Broken ramp or painted space not functional. Expose terrain limitations in planner. Demand from businesses, hotel and VIP prerequisites.
- Metro is underground registered accessible arrival source with finite data-driven arrivals into ordinary Population/Trip/Queue, not an anonymous infinite generator or new NPC lifecycle. Original underground retail/food traffic plus work/residence flows; exact siting/capacity/profile open, minecart track system not decided.

At the frozen I0.18zk baseline, `ArrivalSources` qualifies sources and atomically admits person/trip/parking/metro; the parking reservation and return obligation survive promotion until verified return, and metro has a quota per period. Physical ramp/station/route geometry, commuters/providers, alternative source selection and closure/reconfiguration remain open. This source-based inventory is not native acceptance.

- Historical I0.16b candidate boundary: special entrance must be registered under the same tower, below ground origin, in a verified ROOM/TRANSIT section at an explicit AIR entrance node. Reject new ordinary arrivals via unregistered underground entrances, without retroactively rewriting old legitimate admissions. A registered source consumes a capacity reservation or a period quota in the same frame as the original managed person, first trip and visit/room/applicant obligation. Source closure preserves already admitted obligations. Parking is an active reservation until actual verified return even after promotion; the candidate excludes parking applicants because long-term car commuting is unresolved. Metro quota is shared by service/hotel/applicants and is not refunded by retirement/reopening; a new fixed period replaces the old counter. These are source-scoped candidate mechanisms, not approved capacity, final ramp/station layout, physical train evidence or a rule permitting blind admission.

- Compared earlier applicant/service admission to frozen source: both use shared PopulationLifecycle and a specific arrival purpose with current source proof. A failed admission due to unavailable source is a local wait, not a fabricated arrival. The retained or promoted person may still owe return to its original arrival source; current source reservation/return must be verified before closing the original demand record. A persistent identity alone cannot release parking or a return obligation.

## Basis

D1 §§15.1,16.3; original manual as reference.

## Consequences

Only accepted real connectivity enables relevant capacity and progression. Reuse shared arrival events.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 683–692.
- `IMPLEMENTATION.md` (historical source locator) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 72–72.
- Historical `I0.16b-DOMANKONTRAKT.md` — SHA-256 `91430ee2b73a3cf5e66dfd08dd57d7123a830226c640c1a3a0c19d5dc8de5e93`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `ApplicantArrivals.java` — SHA-256 `20ccf2682063290d26a67170f5ad116bdac9f4d8a211da370e337dc123c2e67b`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `ServiceDemand.java` — SHA-256 `62b0eed4b02af9683b8ec39fd42cbd298ac023e09fe39d0148f05bef2c0bdd30`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-services.trace.md](001-services.trace.md)
  - Value: dv6myrygsm9Ahl3nobOQWIAfPvxdQ3Padtkaqc7m-6o

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: rOCaf2Fhv2wTiXifvdgWLZlhO6p3EUcHt_PVWIW_ky4