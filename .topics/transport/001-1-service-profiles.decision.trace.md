# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:10
  - Trace: [001-transport.trace.md](001-transport.trace.md)
  - Origin:
    - [relative](001-transport.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 16:04:21
  - Authors: Forge (ChatGPT)
  - Why: Expose the original report versus normative D1 capacity discrepancy without deciding product balance.
  - Summary: Transport profiles and commissioned connections
  - Status: ready/local

---

# Transport profiles and commissioned connections

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Transport profiles and commissioned connections

- The fleet and route network recognize only actual commissioned and activated stations and stairs: unpaid, planned, half-built or unsafe connections are not routes. Stairs have physical steps and clear landings; escalators have their own direction and service rules, not an elevator without a car.
- Standard, service and express profiles express permitted groups, stops, priorities, capacity and roles as versioned transport policy; no scattered NPC-specific exceptions. Service cars are physically smaller than standard and therefore have lower capacity; a higher allowed number of service shafts is intended, not yet fixed. The PoC doubled the service-shaft allowance as a historical compromise, not an accepted rule. Express has sparse registered stops; passing a nonstation floor creates no door, call, queue or service. It has a closed shaft wall. At a sky lobby actual transfer connections must both be reachable.
- Inspect real stops, queues, load, direction, status and disable reason. A route must explain why a particular car or stair is chosen, why the rider waits, and how each sky-lobby transfer is reachable. A shaft preview or a constructed shaft segment alone is not an operating car. A single physical yellow call button directly beside the standard entrance opens a server-validated paginated destination menu listing only available commissioned stops. The menu creates a real ticket in the same queue, dispatch and capacity as NPCs; never a bank of test destination buttons. Configuration/maintenance is separate.
- Transport planning must preserve the strategic importance of rush-hour demand and access planning, not merely physical travel. Versioned policy still needs calibration: shaft/car counts, capacity, standard maximum height, express spacing and sky lobbies, speed, stress, priorities, when cars enter service, dispatch and fairness. Historical original-manual comparison only: 24 shafts, 17 standard/service passengers and 36 express passengers (cited manual pp.51–52; comparison only), standard 30 floors, eight cars per shaft at five stars, express 15-floor intervals, service stops at Recycling Center, four stair and seven escalator segments. None is automatically a mod constant.

- Historical geometry reference, not a balance decision: the exact retained [PoC LiftCabinProfile.java](../../experiments/preserved/poc-recipes/src/main/java/com/simblocktower/core/LiftCabinProfile.java) defines SERVICE/STANDARD/EXPRESS room widths X 3/4/5, moving widths 1/2/3, four Z cells, five Y cells, two free middle Z cells, door columns 1/2/3 and one fixed stone side wall on each side. Its older six-wide physical pilot has a different moving envelope and is legacy-only. Historical capacities 11/21/42, maximum eight cars, stepTicks 4/4/2 and maxVerticalSpeed 2/2/6 are distinct prototype parameters, not adopted production constants. The D1 requirement for at least 21 possible STANDARD exit positions is a landing geometry requirement, not a universally fixed capacity. The frozen `BEVIS-OCH-BESLUT.md` line 89 calls 11/21/42 D1 capacities; that report is not an independent normative source. The frozen D1 line 358 explicitly requires at least 21 distinct exit positions, while those three prototype capacities are not explicitly specified there as fixed capacity values. Retain the report’s conflicting characterization for independent review of any other binding owner decision; do not silently promote it to a new balance rule or weaken the exit-position requirement. Keep geometric standing-cell count separate from the shared NPC/player capacity. A three-leaf EXPRESS fixture does not establish visual approval.

- Shared shaft geometry is a functional design boundary, not a balance value: all cars of one shaft use the same X movement columns, with distinct four-deep Z lanes UP=0, DOWN=4 and DOCK=8 (12-block movement span). Vertical travel is in the corresponding direction lane; cross to/from DOCK with exclusive swept-volume and arrival-zone reservations, never vertical travel in DOCK or direct lane reversal. The same corridor-facing door side applies at all commissioned stations. Keep the approved SERVICE/STANDARD/EXPRESS widths and four-deep physical car; no replacement by separate side-by-side shafts merely to simplify traffic, and no silent shrinking of the span to fit a wider corridor. A new footprint or physical-adapter revision requires explicit compatibility review; the old total 17-block tower depth and nominal capacities remain reference values. The [station queue owner](001-2-station-queues.decision.trace.md) governs corridor layout; [dispatch](001-4-collective-dispatch.decision.trace.md) and [dock lifecycle](001-5-dock-lifecycle.decision.trace.md) govern reservation and release. This is the inherited G2 geometry requirement, not evidence that every profile has passed.

## Basis

D1 §§10–10.1 distinguish product policy from manual values and prototypes. PoC `showPhysicalDestinations()/queuePhysicalLift()` is a behavior reference, not the owner.

## Consequences

RouteNetwork and LiftFleet govern available service. Geometry and actual physical access must agree with the tower template; see [tower](../tower/001-tower.trace.md). Later complete catalog belongs to M3, subject to independently reviewed migration and plan.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 365–371.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 389–401.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 427–429.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 433–435.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 445–447.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 458–458.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 395–395.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 616–617.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 389–389.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 435–435.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 445–447.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 458–458.
- `G2-POC-SCHAKTGEOMETRI-OCH-TRAFIKKONTRAKT.md` and `G2-FLERKORG-SLUTACCEPTANS.md` (exact baseline source identities `6f0085296535ca513052d179c9dab0f20b7ac2411419d95394272c11b83be3ca` and `c0f9349c53400331b749665d24c4eb28b494e5e07ec317054593e630f10cde66` in [source provenance](../../experiments/preserved/source-provenance/source-members.json)).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: 9_4Y-7RVl9KPFwPvE71_PyNpWHef25o6FLnKj-f5hi8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 9n7J5zOWuWtUh2ss3DJIbSsr9KQbsuECcAv4w04Jmrc