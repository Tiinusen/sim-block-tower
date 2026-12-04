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
  - Why: Consolidate baseline arrival-source implementation at its service owner, not native lift evidence.
  - Summary: Medical, parking, ramps and metro
  - Status: ready/local

---

# Medical, parking, ramps and metro

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Medical, parking, ramps and metro

- Medical Center is actual registered accessible capacity-limited support service for relevant demand (notably offices) and progression, not decorative star key or advanced invented disease engine. Exact need, staff and visible visit profile open.
- Parking underground, connected ramp and real route to rest of tower; distinguish space capacity, access and arrivals. Broken ramp or painted space not functional. Expose terrain limitations in planner. Demand from businesses, hotel and VIP prerequisites.
- Metro is underground registered accessible arrival source with finite data-driven arrivals into ordinary Population/Trip/Queue, not an anonymous infinite generator or new NPC lifecycle. Original underground retail/food traffic plus work/residence flows; exact siting/capacity/profile open, minecart track system not decided.

At the frozen I0.18zk baseline, `ArrivalSources` qualifies sources and atomically admits person/trip/parking/metro; the parking reservation and return obligation survive promotion until verified return, and metro has a quota per period. Physical ramp/station/route geometry, commuters/providers, alternative source selection and closure/reconfiguration remain open. This source-based inventory is not native acceptance.

## Basis

D1 §§15.1,16.3; original manual as reference.

## Consequences

Only accepted real connectivity enables relevant capacity and progression. Reuse shared arrival events.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 683–692.
- `IMPLEMENTATION.md` (historical source locator) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 72–72.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-services.trace.md](001-services.trace.md)
  - Value: dv6myrygsm9Ahl3nobOQWIAfPvxdQ3Padtkaqc7m-6o

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: n6iSyLadSdrev6AEf3g7SG_R0Hj6HY2goZFVEZI19Pk