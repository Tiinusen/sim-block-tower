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
  - Created At: 2026-12-03 15:03:12
  - Authors: Forge (ChatGPT)
  - Why: Preserve precise historical early-boarding counterexample and delimit superseded seat policy.
  - Summary: Historical physical queue and fleet integration
  - Status: ready/local

---

# Historical physical queue and fleet integration

## Supported Claim Or Question

- Supported Claim Or Question: What did the earlier queue, physical boarding and direction experiments prove or falsify?
- Evidence Role: Scoped historical evidence; source-based learning for present transport owner.

## Provenance

- Known Source: Historical G2 geometry and boarding reports, v49–v53 and previous actual source/evidence references.
- Preservation Basis: Scoped extraction from the identified historical source ranges; original inputs are retained temporarily during review.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: [v53 run 1](../../../experiments/world-npc-contracts/evidence/a3-history/v53-run1.json), [run 2](../../../experiments/world-npc-contracts/evidence/a3-history/v53-run2.json), [run 3](../../../experiments/world-npc-contracts/evidence/a3-history/v53-run3.json).
  - Material Kind: Reduced native event evidence with source SHA-256, row locations and per-event counts.
  - Description: Scope and observations follow.
    - v49 0/12 despite 29 full-body entries,53 FIFO moves,512 visible step checks,8 exits,12 clean; OTHER_LIVING_BODY_BLOCKED at last door step. isPushable false inside did not alone clear doorway. v50 7/14, Q110 eight entries/exits,28 queue advances,64 concurrent-route ticks; Q109/Q107 board timeout near threshold, Q100/Q104–106 blocked at exit parking. No injuries/drops, all 14 clean. v52 Q115 6 in one, Q116 6 in two, Q117 10 in three; individual egress rank, parking and reserved route, actual full body proof.
    - v53 three separate five-case runs, each 5/5,56 NPC journeys,25 complete tickets,969 block steps,96 FIFO movements,461 ticks simultaneous boarding and5 clean. All three independently identified runs match on five cases × 16 fields (board/alight, total/loaded/empty steps, released/assigned/completed requests, verified queue advances, concurrent boarding ticks, max/P95/mean wait, health damage and two opposing-direction diagnostics); checked directly against the original source rows and the [archive-independent three-run comparator](../../../experiments/world-npc-contracts/checks/transport-history/v53-comparison/verify.py), not a fresh native run. Max visible occupancy2–4; no 21 capacity evidence, no actual players, no real unloaded-chunk proof. fixture_vanilla_paths_validated=0 with safe-grid paths/fallbacks: controlled physical movement, not routine vanilla PathNavigation proof.
    - v44 Q43–50 6/8,1466 physical car steps; late arrival lookahead and bad delivery commit on restored empty WAITING car. v39 PX17/18 actual F0↔F15 two loaded express cars,174 steps,14 sealed stops F1–14; denied door at F1. Other v39 five of21 failed for route override/landing. Shared 12Z three-lane span and explicit commissioned stops remain design, not all profile acceptance.
    - Boarding concurrency means actual simultaneous physical routes, not ticket count. Release queue slot only after AABB vacates; start next on actual safe available door column; no broad noclip outside cabin, door closes only after valid entry/abort. Hypotheses about wrong-direction head bypass (strict FIFO vs real sidestep vs separate directional queues) are comparisons, not approved rule. Freeze traffic seeds and P50/P95/worst wait, completions, occupancy, empty runs, stuck and tick cost. Full cabin stops admission, does not automatically reverse. The later intermediate exchange observations below and [oracle discipline](../../work/verification-of-historical-evidence/001-18-intermediate-exchange-recipes.evidence.trace.md), together with current [native boundary](001-8-current-native-transport.evidence.trace.md) refine this history.

- historical-source-guards
  - Material: [Exact archived checks and source profiles](../../../experiments/world-npc-contracts/checks/transport-history/source-manifest.json), [local runner](../../../experiments/world-npc-contracts/checks/transport-history/run_checks.py).
  - Material Kind: Eleven historical static checks and models rerun during migration, not native execution.
  - Description: World feet Y is anchorY+3+localY+1 for the tested historical geometry; never use local-only Y as world Y. True competing car AABB may yield, but foreign/unknown bodies fail safely and unload stops physical progress. Complete a delivered request before legitimate parked-car eviction; empty reposition never completes a passenger request. v44's historical model used age >205 with no progress >85 or age >360; these are fixture thresholds, not new normative timeouts. v59's early front exits require both door lanes past riders behind, and an immutable safety wall denies actual AIR even if mutable cleanup expectations say AIR. v53 source checks cover Q118–122 with ticket counts 3/4/6/6/6 and riders 8/10/12/12/14, waiting max 8/landing 6 in that fixture. Do not promote these capacities into product rules. `make test EXPERIMENT=transport-history` passed all eleven checks on preserved inputs; no new native evidence.

- frozen-release-schedule-witnesses
  - Material: [Seven original failure-to-new-case schedule comparisons](../../../experiments/world-npc-contracts/checks/transport-history/frozen-releases/witnesses.json), [archive-independent checker](../../../experiments/world-npc-contracts/checks/transport-history/frozen-releases/run_checks.py).
  - Material Kind: 29 exact queue_ticket_released observations and seven original case outcomes, source hashes and row locations, checked against original v50/v51 JSONL and exact v51/v52 producers.
  - Description: v51 Q111/Q112/Q113/Q114 replay the release schedules of failed v50 Q109/Q108/Q104/Q100 respectively. v52 Q115/Q116/Q117 replay v51 Q111/Q112/Q114. The original static validators passed 37 and 31 checks against exact source and historical members in scratch; the retained checker reconstructs exact v51/v52 producer files from v53 and verified deltas and checks the seven original schedules without ZIPs. `make test EXPERIMENT=transport-history` passes locally (requires Git for source patch reconstruction). Schedule identity prevents a misleading improvement caused only by changing traffic; it does not prove a new native run, equivalent world state or a successful historic failure.

- historical-policy-models
  - Material: [Exact R7.79 selected policy sources](../../../experiments/preserved/poc-recipes/checks/physical-and-visitor-policy-source-manifest.json) and [v54 dispatch model source](../../../experiments/world-npc-contracts/checks/dispatch-model/source-manifest.json).
  - Material Kind: Offline exact historical Java policy replays.
  - Description: `make test EXPERIMENT=poc-physical-policies` passed BlockStepLift (18) and PhysicalLiftMotion (40) checks: a rejected or blocked world write does not advance the carrier, an unsafe/closed doorway prevents movement or admission, failed door actuation does not count as OPEN, unloaded/suspended motion waits and wrong-floor or fake entry/exit does not commit. GridLiftCabin and LiftPassengerQueue passed modeled physical flags, FIFO head admission, timeout and idempotent cancellation; 777 modeled rides stress large weights using long arithmetic. Old 4×2/2-passenger/5-floor-pitch/0.125 dimensions, folded queue slots and early SCAN policy are historical fixture values, not current product contracts. `make test EXPERIMENT=dispatch-model` passed 16 small P140–P155 and ten stress S156–S165 logical cases: mixed destinations, same-direction pickup, wrong-way and full-car bypass, commissioned stops, frozen release digest, no reversal with riders and eventual opposing demand. Stress models cover 15–30 floors, 28–150 people, P95 15–47 model ticks and 7–53 exchanges. No real bodies, native timing or current dispatch parity proved; P151 logical capacity 21 is not physical proof. The model was recovered from the v69 source archive with a v54 source comment, not an exact native v54 producer.

- intermediate-exchange-native-history
  - Material: [v59](../../../experiments/world-npc-contracts/evidence/a3-history/v59.json), [v60](../../../experiments/world-npc-contracts/evidence/a3-history/v60.json), [v67](../../../experiments/world-npc-contracts/evidence/a3-history/v67.json), [v68](../../../experiments/world-npc-contracts/evidence/a3-history/v68.json), [v69](../../../experiments/world-npc-contracts/evidence/a3-history/v69.json).
  - Material Kind: Reduced native evidence, result and terminal-oracle observations.
  - Description: Scope and observations follow.
    - Historical case totals v58.1 6/10, v59 7/13, v60 9/11, v61 2/6, v62 2/8, v63 4/12 (four congestion and four legacy oracle failures); v64.1 18/18 with 150 board/alight, 1342 steps and max8 visible; v65 10/10 including eight new five-stop cases/128 rides; v66 9/12. Counts retain original outcomes and do not imply current acceptance.
    - v58.1 mixed destinations blocked alighters behind through riders; v59 preplanned next-stop slots before boarding. Q141 exposed a missing structural wall, not valid clearance. See [oracle discipline](../../work/verification-of-historical-evidence/001-18-intermediate-exchange-recipes.evidence.trace.md) for the distinct immutable-design and cleanup expectations.
    - v59 six scenarios completed physical board/exit and cleanup but remained FAIL_MULTISTOP_FINAL_ORACLE; the corrected oracle uses permanent tickets and individual observed stop/park results.
    - v60 Q149/Q150 8/8 boarded but 2/8 alighted: through rider blocked the next alighter. v61 actual front rebalance still required exact seat waypoint after full-body entry. v62 proposes single full-AABB entry commit, cancels old seat route once legitimate custody commits; seat is optional waypoint, no corridor/threshold bypass. v64.1 scoped own-NPC soft-pair method remains relevant; no broad player/world noClip.
    - v67 seven real cases PASS: release arrival reservation after whole car leaves its dock; defer dispatch when selected logical group has not physically reached FIFO head. v68 6/8 PASS, 8/8 clean, 152 real board and alight, 3645 physical steps. Q188/Q190 both 24/24 completed but watchdog demanded all PARKED_VISIBLE even after permitted empty demand-eviction. Both Q188/Q190 timed out after 401 ticks with empty queue, car 2 temporarily unmaterialized and cars 0/1 parked. v69 exact archived rows confirm 10/10 and suite_complete despite incomplete filename, 208 board/208 alight and 4377 physical steps. Its terminal oracle requires all cars safe, at least one visible parked car, and permits an empty car to be unmaterialized only under demand conflict; future demand rematerialization remains a separate gate. This is correction of a terminal oracle, not relaxed swept-volume safety. Historical failure stays recorded. Reuse lifecycle and demand-only eviction, not direct lab writes. Subsequent true revival, general LOOK/SCAN fairness and unloaded/restart were not established by that run.

    - D1 reports v67 7/7 cases and cleanups, 128/128 physical boardings and exits, 3414 steps, 16 floors and two to three cars. Preserve the v69 case identifiers Q188/Q190 (eviction oracle), Q191–194, Q187/Q189, Q184 and Q178 as scenario lookup keys, not independent present-day acceptance.

- historical-egress-and-spatial-counterexamples
  - Material: [v39](../../../experiments/world-npc-contracts/evidence/a3-history/v39.json), [v40](../../../experiments/world-npc-contracts/evidence/a3-history/v40.json), [v44](../../../experiments/world-npc-contracts/evidence/a3-history/v44.json), [v51](../../../experiments/world-npc-contracts/evidence/a3-history/v51.json), [v52](../../../experiments/world-npc-contracts/evidence/a3-history/v52.json).
  - Material Kind: Exact retained result/metric/cleanup observations compared with original JSONL rows; explanatory historic design at TEKNISK-DESIGN.md SHA-256 `0c8502531d35bfa7d3de31259ac8ee58fce0ff1e75ab36d98f7cb3d6f0223288`, lines 30–42 and 84–88.
  - Description: v39 16/21 PASS: TL2 EXIT_CLEAR_DOOR_TIMEOUT, TL4 EXIT_PARK_TIMEOUT, TL9/PX13/PX20 BOARD_PATH_LOST_OR_TIMEOUT; 29 boarded, 20 alighted, 863 physical steps. v40 19/24: three BOARD_ROUTE_NOT_GRANTED and two EXIT_PARK_TIMEOUT. These show distinct failure phases, not a single doorway tolerance problem. v44 Q45 UNDOCK_SPATIAL_CONTENTION_STALL and Q46 QUEUE_COMPLETION_PHYSICAL_PROOF_MISSING. Late arrival claims allowed opposing approach/undock motions to lock their future swept volumes despite disjoint current AABBs. v45's source-proposed lookahead was CAR_H+1 = six Y blocks for a five-block-high fixture, including the next Y9→10 or Y21→20 step toward a car at Y15. Preserve prospective spatial/temporal reservation and a separately held departure claim until clear; do not adopt six as universal production distance.
    - v50 Q109 stopped near the inner threshold at Z23.735 versus target Z23.500; the .27 waypoint tolerance was too broad for the full-body boundary. v51's .055 final-target tolerance and real local centering are experimental values, not production balance or a justification for forced repositioning. v50 Q104/Q105/Q106 had a delivered body at X31.326/Z30.499 blocking a later exit near X30.651/Z30.496. v51 Q113 passes seven riders; Q111/Q112/Q114 fail CONTROLLED_ROUTE_ENTITY_CONGESTION. Historical design identifies an order mismatch: actual WAIT_EXIT selected `riders[size-exitIndex-1]`, but parking still used `PARKING[base+i]`. Merely reversing the global slot list was insufficient. v52 reserves a contiguous per-ticket span and maps `base+(count-1-i)` to actual reverse exit order, then uses a separate clear aisle and turns to the reserved row. Q115/Q116/Q117 pass 6/6/10 riders; 445 car steps, 34 physical queue advances, three cleanup results. Preserve rank-to-slot mapping and shared landing allocation, not X10/X11/X12/X13 or a fixed reversal algorithm. Source-reported diagnostic coordinates and causal interpretation remain distinct from exact verified terminal rows.
    - v46 human-aborted still cluster with open doors had no raw export; do not infer a specific lost API tick. v47's fallback BFS was bounded to the lab's nine-by-nine platform and collision-checked; it is not permission for a second global production pathfinder. v49 rejected invisible/virtual riders; the later D1 policy in [passenger custody](001-3-passenger-custody.decision.trace.md) controls overlap. Historical strict seats and forced internal distribution are not an alternative operative authority.

- historical-queue-measurement-and-retired-workarounds
  - Material: [v45 native observations](../../../experiments/world-npc-contracts/evidence/a3-history/v45.json), [v47](../../../experiments/world-npc-contracts/evidence/a3-history/v47.json), [v49](../../../experiments/world-npc-contracts/evidence/a3-history/v49.json), [v63](../../../experiments/world-npc-contracts/evidence/a3-history/v63.json), [v64.1](../../../experiments/world-npc-contracts/evidence/a3-history/v64.1.json). Source reports G2-SYNLIG-HISSKO-OCH-RORELSEKVALITET.md and G2-V64-SOFT-NPC-KOLLISION-OCH-TEKNISK-SKULDSANERING.md (SHA-256 `8446721bb3370689c6a05df7f08ad3d2308205d6505931b07803374c28dd23b7`).
  - Material Kind: Selected original terminal and stage-metric rows; historical source-reported rejected mechanisms, not a new experiment.
  - Description: v45 Q56 actually recorded one rematerialization after one retirement and three completed requests. v47 Q70 (named rematerialization regression) passed seven complete requests and one demand eviction but recorded zero rematerializations; it does not extend Q56. The same seven-request reference Q72 (one car) and Q73 (two cars) measured P95 1429/873 ticks, mean 765.857/413.571, 238/330 physical steps (0/92 empty). This is a bounded fixture comparison, not general fairness or an instruction to always add cars. v47's eight results include five congestion failures; 35 physical rank advances across the suite, Q74 seven rank advances but one boarding and zero exits/complete requests, so visible queue motion is not service success. v49 had 53 advances but 0/12 complete scenarios. The source-reported seat-delta 1.100 diagnoses premature acceptance near the door, not a universal clearance threshold. v63 explicitly failed four real congestions and four obsolete rebalance-oracle cases despite ten completed physical rides in the latter; neither becomes PASS retrospectively. v64.1 removed `stageNextStopAlightersBeforePickup`, `stageVisibleCabinRiders`, `IngressClearanceLease` rear-plane state, `A3CabinIngressGate`, per-car overlap switches, forced front/rear `physicalSeats`, and the special exit-merge timeout/counter. The requirement `rebalanced_real_move_steps>0` measured a workaround rather than physical destination/safety. Do not revive these as required production steps; retain actual individual movement, full-body entry, queue and physical collision checks and the [phase-aware passenger contract](001-3-passenger-custody.decision.trace.md). For v53, one historical two-run report later claimed 17 compared fields while the three-run report and the independently checked retained comparison specify 16. Use 16 verified fields, not the inconsistent summary. All these observations refer to historical test fixtures.

- early-boarding-oracle-counterexample
  - Material: Historical `00-LAS-MIG-AKTUELL-STATUS.md`, SHA-256 `08b59c6a342e8b049dfa8663e52693b9b15a957cb48daa2ffc593dec8594323f`, lines 22–26; retained [v47 observations](../../../experiments/world-npc-contracts/evidence/a3-history/v47.json).
  - Material Kind: Source-reported analysis of the failed physical FIFO trial and subsequent source-only candidate; not an independently proven root cause or a new native run.
  - Description: v47 accepted boarding inside the cabin AABB at seat distance <1.32 blocks; a first rider at delta 1.100, Z26.600, remained near the door and a second rider was blocked at Z27.275 by OTHER_LIVING_BODY_BLOCKED. v48 proposed full-body entry, actual feet at <0.37 from the assigned seat, 0.70 horizontal separation from the previous rider, a separate `boarding_seat_body_verified` observation and terminal `seatFullyReached==boarded`, plus a two-stage approach via the appropriate door column. These values and rigid seating are historical test-specific mechanisms, not current spacing rules. Retain the lesson that an early boarding receipt can hide an obstructed doorway; do not override the [phase-aware passenger contract](001-3-passenger-custody.decision.trace.md) or remove physical collision checks simply to pass an old oracle.

## Preservation And Fidelity

- Preservation State: [v53 source](../../../experiments/world-npc-contracts/source-manifest.json), [producer variants](../../../experiments/world-npc-contracts/variants/producer-deltas/source-manifest.json), [v49](../../../experiments/world-npc-contracts/evidence/a3-history/v49.json), [v50](../../../experiments/world-npc-contracts/evidence/a3-history/v50.json) and [v52](../../../experiments/world-npc-contracts/evidence/a3-history/v52.json) preserve source correspondence and reduced result, cleanup and metric observations. [v69 source delta](../../../experiments/world-npc-contracts/variants/v69/source.patch) reconstructs all 32 historical Java hashes; no native build asserted. Source preservation and exact input limitations are governed by the [historical preservation policy](../engineering/001-7-historical-reference-recovery.decision.trace.md).
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Routine intermediate events are represented by counts; repetitive critical observations may be represented by first/last samples. Exact complete trace and all historical producer versions are not reconstructed by this reduction. No new native execution.

## Interpretation Limits

- Does Not Prove: Current native maximum capacity with several players, dynamic routing fairness, visual acceptance or full chunk continuity.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- `G2-SAMTIDIG-BOARDING-OCH-FLOTTPOLICY.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/G2-SAMTIDIG-BOARDING-OCH-FLOTTPOLICY.md`, lines 1–44.
- `G2-POC-SCHAKTGEOMETRI-OCH-TRAFIKKONTRAKT.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/G2-POC-SCHAKTGEOMETRI-OCH-TRAFIKKONTRAKT.md`, lines 1–53.
- `ARBETSKONTRAKT-OCH-GROUNDING-VALIDERING.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/ARBETSKONTRAKT-OCH-GROUNDING-VALIDERING.md`, lines 1–46.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 374–378.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 375–382.
- `TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md`, lines 105–153.
- `TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md`, lines 271–300.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: k4MBkYA_kiS540T0KqJ6lU0utOMhGV-KMLJDWHmxu7s

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: NZJoXE5cKjtdSbMqHipD3WXJ4VMsk8bed3HSnEnYK5A