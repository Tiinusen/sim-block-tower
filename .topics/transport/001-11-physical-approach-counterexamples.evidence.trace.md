# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:10
  - Trace: [001-transport.trace.md](001-transport.trace.md)
  - Origin:
    - [relative](001-transport.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 15:23:32
  - Authors: Forge (ChatGPT)
  - Why: Preserve the exact distinction between same-tick route activity and simultaneous doorway passage from historical G2 source.
  - Summary: Physical approach and independent doorway lanes
  - Status: ready/local

---

# Physical approach and independent doorway lanes

## Supported Claim Or Question

- Supported Claim Or Question: Which old doorway oracles failed and how should a later implementation generalize them?
- Evidence Role: Historical positive and negative reference mechanisms; no new native run.

## Provenance

- Known Source: Historical R1–R7 and G2 multi-car contract; exact frozen archives indexed in baseline.
- Preservation Basis: Scoped extraction from the identified historical source ranges; original inputs are retained temporarily during review.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: [v56](../../experiments/world-npc-contracts/evidence/a3-history/v56.json), [v57](../../experiments/world-npc-contracts/evidence/a3-history/v57.json), [v36.1](../../experiments/world-npc-contracts/evidence/a3-history/v36.1.json), [v41](../../experiments/world-npc-contracts/evidence/a3-history/v41.json).
  - Material Kind: Reduced native source observations.
  - Description: Scope and observations follow.
    - R1 v15–25 lost/replaced PathNavigation and frozen NoAI body; request vanilla path in bounded window then exclusive controller if taking over, actual Entity.move and AABB/support/health/arrival. A3ThreeLaneShaftSuite startControlledRoute/controlledRouteStep are references, not authority to duplicate movement engine or blanket setNoAi. R3 swept source/destination/car door/occupancy and complete readback; v36.1 eight unexpected drops, v41 28/28 scoped physical multi-car/parking/express. R4 commissioned stops only, consistent door facing/hinge and corridor side; express sealed intermediate walls, test F0–F15 not general stop value.
    - v54 Q123–125 3/3 safety,24/24 board/exit,3 cleanup, owner saw primarily one-at-a-time passage. The original v54 oracle (`G2-V54-FYSISK-PARALLELL-EXIT-OCH-DISPATCH-POLICY.md`) counts two real `MoverType.SELF` movements in the same server tick, but allows one body to clear the door while the other moves toward parking. `parallel_exit_active_route_ticks`, peak ≥2 and `exit_clear_while_other_parking_ticks` therefore do not by themselves establish simultaneous threshold crossing. v55/v57 separately require movement at distinct door zones. Validate actual progress, not the number of active routes. Two independent valid door columns should stage first two FIFO bodies and allow actual parallel crossing; same column requires full-body-clear. v56 Q126 PASS, Q127–131 BOARD_ROUTE_UNAVAILABLE_75_TICKS: third Ticket2 at world X39.634/localX8 despite approach ACK to X40/localX9; .90 radial tolerance for seatIndex>=2 was incompatible with X9/X10 route start. v57 candidate exact foot tile and full AABB in reserved approach cell, tighten last waypoint too (old .27 ends prematurely), local 10006 checks, native NOT_RUN at that point. Subsequent v57 archived native run records nine PASS, 64 board/alight and 906 physical car steps; distinguish that later scoped outcome from the earlier local-only candidate. The historical catalog also reports human visual door-flow approval at v57; that subjective observation is not an all-profile or simultaneous-player acceptance. Require zero lane refusals, actual simultaneous crossing in distinct door zones, not only overlap after threshold. Current ZJ uses narrower physical approach method, not general lane independence proof.
    - Earlier v75.2 and v75.3.1 `UNSAFE_HORIZONTAL` first travel action366 after board364/close365, 67/72 NPC and no player arrival; correct feetY −55 in both. v75.3.1 body x17.399,z12.468; prematurely accepted inside(car) rather than deep board target. Exact causal source of subsequent horizontal shift unproved. v75.3.2 pure `PlayerBoardingEnvelope` requires actual AABB, interior X+1.5/2.5, Z+2.30±.12 before ACK in that fixture plus strict inside, normal move/client ACK, no tolerance relaxation. Player deck real support8 iron cells with prearm before removal; surface fixture natural ground independent of fly-Y (not override of product Core placement). See [historical guided evidence](../verification/001-8-historical-guided-transport.evidence.trace.md) for later actual scoped result and one unique player.
    - Preserve world vs local coordinate types; v31→31.1 compared getX with local instead of Cell.at world X, not a scaffold algorithm flaw. v27.1 STONE_BRICKS instead of missing red wool test fixture; v29→30 changed observation/logging, not a new JIT solution. v51→52 assign parking in actual reverse exit order, separate exit flow from parking (test X10/X11 not universal). v53 Q121 direction bypass explicitly NOT_IMPLEMENTED. Use exact source before adapting; don't repeat old deadlock mechanisms or import diagnostic test classes.

- early-physical-health-oracle
  - Material: [v33 reduced native observations](../../experiments/world-npc-contracts/evidence/a3-history/v33.json) and [v34.1 reduced native observations](../../experiments/world-npc-contracts/evidence/a3-history/v34.1.json); older D1 health-scope commentary.
  - Material Kind: Historical physical pilots, exact result observations and reported human limitation.
  - Description: v33 FC0–FC4 have five clearance PASS outcomes for one car and two floors with opposing station doors; no before/after/delayed health measurements, and the human observed possible damage. Do not equate clearance with health safety. The v34 fixture stopped at the initial F1 door, not a proven same-side failure or PASS. v34.1 HC0–HC5 have six PASS outcomes, 14 physical passenger rides, same-side station doors and no observed health loss in that scope. The historical health oracle includes delayed observation after exit; do not extend the pilot to multiple cars, arbitrary stations or G2 acceptance.

## Preservation And Fidelity

- Preservation State: Reduced A3 observations and selected exact producer sources or deltas; exact producer not recovered for all later runs. Original archives remain temporary review input.
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Routine intermediate events are represented by counts; repetitive critical observations may be represented by first/last samples. Exact complete trace and all historical producer versions are not reconstructed by this reduction. No new native execution.

## Interpretation Limits

- Does Not Prove: Current all-profile or simultaneous multi-client acceptance, unrestricted player input, arbitrary layout, final dispatch or offscreen integration.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1–10.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 19–33.
- `TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md`, lines 1–104.
- `TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md`, lines 154–220.
- `18-A3-HISTORISKA-BATCHER-FORENSISK-ARKITEKTURLARDOM.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/18-A3-HISTORISKA-BATCHER-FORENSISK-ARKITEKTURLARDOM.md`, lines 1–52.
- `G2-FLERKORG-SLUTACCEPTANS.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/G2-FLERKORG-SLUTACCEPTANS.md`, lines 1–30.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: 9_4Y-7RVl9KPFwPvE71_PyNpWHef25o6FLnKj-f5hi8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: o7-lvMdXX6wW1003NCW5zf2yDFBOE-873g6R55AyXbk