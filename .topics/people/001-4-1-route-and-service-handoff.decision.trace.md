# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:29:37
  - Trace: [001-4-body-and-movement.decision.trace.md](001-4-body-and-movement.decision.trace.md)
  - Origin:
    - [relative](001-4-body-and-movement.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 19:52:59
  - Authors: Forge (ChatGPT)
  - Why: Consolidate exact early historical domain contracts at their existing owner; preserve source and scope without introducing new implementation or balance rules.
  - Summary: Route legs, service reservations and movement handoff
  - Status: ready/local

---

# Route legs, service reservations and movement handoff

A journey is a commitment to get the same person to a destination. It can pause or change route without turning into a second person, an automatic arrival or a lost business obligation.

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Route legs, service reservations and movement handoff

- Interior graph plans commissioned corridor/stair/escalator/lift/entry legs and actually reachable destinations. Outdoor leg uses vanilla PathNavigation/MoveControl over real terrain from A exit to B entrance, including different F0 elevations; no world-scale custom A* or terrain scans. Replan on goal, relevant geometry, transport revision or real no-progress, not every tick. Use bounded regional cache invalidation. Logical travel under unobserved/unloaded conditions is allowed only with same capacity/known obstacles and safe reappearance; never materialize inside wall/car or cancel identity on unload.
- Trip is durable; one active movement authority per person/generation, temporary navigation separate. Persist trip/leg, phase/role/target, logical or physical anchor, movement lease, reservations, last observation/safe anchor, binding, schedule revision and processed event. Waiting/Boarding/Riding/Disembarking require distinct verified conditions, no schedule-driven arrival. Preserve Planned, Walking, Waiting, Boarding, Riding, Disembarking, Outdoor, Arrived, Paused and Cancelled semantics without requiring one giant enum. Service, work, income, custody and return home each need their own actual arrival/service receipt; a delayed or cancelled trip has real gameplay consequences. Explicit failure reasons (blocked path, no entrance, full/offline lift, no safe work position, unload reconciliation) remain inspectable. Fleet receives request, queue gives ticket and real slot, Movement approaches; Fleet token only then boarding, full envelope verifies, Fleet owns car, actual exit returns movement to Trip. Queue owns slot/ticket/order only; business, cashier or Fleet owns success. Expired ticket requires reconciliation; no service from unobserved waiting. One cashier handles one actual 3–4 second real-time service at a time.
- Once per ordinary intertower outdoor leg, only after 60 real seconds and less than approximately 50% progress, optional bounded correction toward safe halfway anchor when no player sees/follows it. Persist check/result, respect actual terrain, hazards, entry/ownership, no forced load, no direct destination/second correction. If unsafe, wait/replan. Never under pursuit, arrest, escort or handoff. Security uses same movement and Fleet; one original incident and bounded per-guard mission; on suspect home-tower zone one contact guard without firing rights, others return; home guards own legitimate arrest through handover. No reinforcement created outside original zone. The shared incident search assigns areas per guard/mission and preserves progress across priority changes; during lift custody Security cannot seize movement or perform arrest/attack inside the car.
- Priority proposals (evacuation, in-progress custody/worksite over ordinary visits) never bypass real capacity/fences. Worksite-only flight and real JIT support remain distinct; no other actor takes over active movement. Keep [body binding](001-4-body-and-movement.decision.trace.md) and [guard incident rules](../security/001-security.trace.md) as owning contracts.

- Historical I0.11b recovery slice: replace an invalid edge leg only from a freshly proven registered safe origin, keeping the final destination and allocating a new trip serial. Recheck observation epoch after callbacks; RESERVED cannot recover, NONE still requires proof. A waiting ticket may be withdrawn without cancelling the trip when no route exists; an alternative route atomically releases and replaces the waiting ticket with a normal new FIFO position. Other tickets retain order. OFFERED/RIDING require ordinary proven return/exit instead; stale route revision or timeout is not permission to release custody. NoRoute/BudgetExceeded retains the obligation. Worksite abandonment and mandate release are distinct safely rechecked steps, not implicit employment changes. Runtime route damage and safe origin producers remain separate acceptance questions.

- A physically observed arrival may advance only the current person/trip/leg, body generation and observation session, on the current route revision at the intended node. Capture the observation epoch before the proof and recheck after it; a late durable ACK cannot revive a live movement permission. A physical next leg starts at actual verified completion; an eligible logical next leg can follow the previous nominal due only with independent interval proof for each leg. An unfinished lift leg is never completed or cancelled through a generic walking or virtual-arrival path. Safe release/replan belongs to the actual custody owner. Historical route bounds and graph costs were implementation parameters, not player-facing limits.

## Basis

D1 §§21.2–21.2b,21.13; [transport](../transport/001-transport.trace.md) owns capacity and physical custody. Exact priority/timing balance remains policy, not finalized.

## Consequences

Use cases request trip or service point, never raw movement. Distinguish legitimate logical arrival where permitted from loaded physical observation. The representative verification follows the same named person through corridor, lift, outdoor terrain and a second tower with a different F0 while other players load/unload chunks. Check one identity, ordered legs, one lift slot, one job and at most one economic outcome; include blocked entrance, full lift, interrupted builder flight, pursuit and the permitted unseen correction.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1330–1378.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1648–1674.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1834–1843.
- Historical `I0.11b-DOMANKONTRAKT.md` — SHA-256 `7108177e724706245b4be67d26aa9624187bfba1b0a51c7f7f2d6bb4284eb90c`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `I0.4b-DOMANKONTRAKT.md` — SHA-256 `c2450a5b2abdb4349d09891705f7f6a5d1412f2a5983b8f15a6df39ec227c30f`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `I0.9b-DOMANKONTRAKT.md` — SHA-256 `04dca7e6587fcab79a058468b4bc08724ce794468e2a167bdaea1473980edd0f`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-4-body-and-movement.decision.trace.md](001-4-body-and-movement.decision.trace.md)
  - Value: GmIykIDyH7A2U1__2lzUKfOVeERWg_wxH3msCOMWS5s

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 3K6jrnmpKz-l4AfiYSsYvZ0VR06BUKBlG6xBWNjhmWw