# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:49
  - Trace: [001-rooms.trace.md](001-rooms.trace.md)
  - Origin:
    - [relative](001-rooms.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 19:40:51
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Versioned functional room definitions
  - Status: ready/local

---

# Versioned functional room definitions

## Decision

- State: inherited rule
- Subject: Versioned functional room definitions

- The recognized product catalogue comprises Reception/lobby/entrance; walls, floors, roofs and facade; Office; Condo; Fast Food/café; Retail Shop; Restaurant; Hotel Single/Double/Suite; Housekeeping; Security Office; Medical Center; Recycling/Garbage; Standard/Service/Express Lift; Stairs/Escalator; Parking/Ramp/Metro; Cinema/Ballroom; Cathedral/Tower prestige; and Custom Room. These are identified functional families, not a claim that every type is available, finalized or implemented. The appropriate domain owns each family’s specialized behavior; this record owns the common catalogue and definition contract.
- Maintain stable type/version/unlock identity separate from physical variant and design revision. Every type declares allowed envelope/structure and minimum area, required doors, walls, height, protected boundaries; service points for workers, managers, guests, queues, cash and special equipment; staffing, real availability, capacity and schedules (throughput is jointly limited by staffing, equipment and reachability; a free but unreachable service point is not capacity); trip ingress/egress; billing, maintenance, revenue owner and cash collection; evaluation, failure, presentation and test. Explain stress, dissatisfaction, move-out and star failure through inspectable causes and possible player responses, not hidden random punishment.
- Validate default, hand-built and imported versions with useful missing-object/unreachable-station report; no adjacent overlap or imported foreign/protected writes. Only explicit approved validation establishes current reference design. Aesthetic variants do not change functional balance or erase agreements; migrate stable types without destroying live state.
- Common visit: DemandCreated → TripPlanned → Arrived → Queued/Admitted → ServiceInProgress → Completed or explicit Abandoned/Rejected/Interrupted. Same visit ID binds queue, point and financial receipt. Visible service action must be attributable to the same logical visit. Only completed visit may create visit-based sale, while rent, condo sale, hotel booking and scheduled events have separate declared triggers. No duplicated sale at two cashiers or during reroute.
- Office/Condo own durable people, leases and households. Fast Food/café, Restaurant and Retail share visit protocol but have distinct profiles, opening, points and visit durations. Hotel occupancy and cleaning require actual capacity; Cinema/Ballroom own scheduled reserved surges; Recycling/Security/Medical Center produce service/progression outcomes, not fabricated customer cash. Custom Room has no automatic economic output. Four cashiers vs one is a design example only. Registered templates are not evidence of functional operation. One documented versioned balance profile after per-type functionality, identified original edition, Minecraft calendar (24,000 ticks per day, not original special quarters) and measured physical throughput; include both successful and failing actual play. The concrete Java/JSON representation is not fixed. No exact prices, till counts, room dimensions or population constants are chosen here. [Commercial visit profiles](001-7-commercial-visit-profiles.decision.trace.md) preserve distinct Fast Food, Restaurant and Retail comparisons.

## Basis

D1 §§15–15.2. The schema is a semantic contract, not a finalized Java/JSON design. See [room validity](001-1-function-design.decision.trace.md), [queues](../people/001-3-service-queues.decision.trace.md), [revenue](../economy/001-1-revenue-settlement.decision.trace.md).

## Consequences

Keep functional semantics separate from variant edits and maintain a data-driven catalog. The inherited 18-family catalogue is distributed across explicit owner contracts: [reception/lobby/entrance](../reception/001-reception.trace.md), [structural walls/floors/roof/facade](../construction/001-1-tower-geometry.decision.trace.md), [Office and Condo](001-3-tenure-relocation.decision.trace.md), [Fast Food/café, Retail and Restaurant](001-7-commercial-visit-profiles.decision.trace.md), [Hotel single/double/suite and Housekeeping](../services/001-3-hotel-housekeeping.decision.trace.md), [Security Office](../security/001-1-guard-facilities.decision.trace.md), [Medical Center, Parking/Ramp and Metro](../services/001-4-arrival-facilities.decision.trace.md), [Recycling/Garbage](../services/001-2-waste.decision.trace.md), [Standard/Service/Express lifts and Stairs/Escalators](../transport/001-1-service-profiles.decision.trace.md), [Cinema/Ballroom](../services/001-5-scheduled-events.decision.trace.md), [Cathedral](../progression/001-1-prestige.decision.trace.md) and [Custom Room](001-1-function-design.decision.trace.md). These links are functional dependencies and navigation, not Parent relationships or a claim that the complete room catalogue is implemented.


## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 565–647.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 567–594.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 598–619.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 621–645.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-rooms.trace.md](001-rooms.trace.md)
  - Value: ja2vDEZnd5RQ6LxFPu7vflqEi8Xa_ioVp4AXO2LaWe8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: qkE87Fc9bx_9v5m8MWUkpEVAn265zJTZScuDOEk7JM4