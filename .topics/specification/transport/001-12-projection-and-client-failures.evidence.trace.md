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
  - Created At: 2026-12-03 20:14:12
  - Authors: Forge (ChatGPT)
  - Why: Reconcile exact inherited transport reference material and scope without adding implementation or new product requirements.
  - Summary: Historical projection, dock and player synchronization failures
  - Status: ready/local

---

# Historical projection, dock and player synchronization failures

## Supported Claim Or Question

- Supported Claim Or Question: Which specific failures preceded the scoped guided transport success?
- Evidence Role: Historical negative evidence and targeted technical recipes; version-specific scope.

## Provenance

- Known Source: A3 historical raw register, G2 visible passenger report and technical recipes; exact v75.2 and v75.3.1 nested raw exports re-read in this migration. No new native run.
- Preservation Basis: Scoped extraction from the identified historical source ranges; original inputs are retained temporarily during review.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: [v71.1](../../../experiments/guided-lift/evidence/historical/v71.1.json), [v72](../../../experiments/guided-lift/evidence/historical/v72.json), [v73](../../../experiments/guided-lift/evidence/historical/v73.json), [v74](../../../experiments/guided-lift/evidence/historical/v74.json), [v75.1 fail](../../../experiments/guided-lift/evidence/historical/v75.1-fail.json).
  - Material Kind: Reduced guided-lift native failure observations.
  - Description: Scope and observations follow.
    - v71.1 recovered two actual failed runs: NPC and PLAYER FAIL in each, no deliveries, eight NPC boardings, 26 cleanup drops and foreign edits per run; EXPRESS/UNLOAD NOT_RUN. Do not equate v70 local simulation with v71 native projection. v72 NPC/PLAYER FAIL, unload/restart/Express NOT_RUN; 72 tickets, 7 actual arrivals, 18 boarded, 317 car steps, 424 NPC and 283 player queue steps; 67 positive action ACK. OPEN_DOORS action39 watchdog440 ticks at F14/Z5 overlapping car projections. Exact blocking body unproved. 4569 cells restored, zero foreign edits/drops. User rejected queue and button placement. V73 source hypothesis was narrowly soft own-boarding Villager interaction in another active car, NOT blanket exemption or a known v72 root cause. See [passenger custody](001-3-passenger-custody.decision.trace.md).
    - v73 real client-desync failure: 338 events, 56 board,46 alight,1021 car steps; 558 NPC/554 player queue steps, action260 REGISTERED_RIDER_OUTSIDE:1056, 46/72 NPC and 0 player arrivals, visual and unload/Express NOT_RUN; 15905 cells restored,72 own bodies removed, no foreign edits/drops. v74 real Y-drift failure: 51/72 NPC, player F2→F11 +2Y, unsafe abort, cleanup NOT_RUN, queue orientation not accepted. v75.1 separately guided 72+3 PASS and user reported actual WASD fall beyond its oracle. All three player arrivals in that successful run share UUID 380df991-f603-344c-a090-369bad2a924a; no proof of simultaneous distinct players. Its second run had 72 NPC and first F1→F15 ticket1073 success, but ticket1074 reserved retired car0 at F15 while idle car1 held DOCK15. OPEN_DOORS action407 DOCK_REVIVAL_WAIT → ACTION_NO_PROGRESS after440 ticks, cleanup NOT_RUN. Preserve one actual dock owner and reconcile its reservation/revival before opening; do not make a second projection authoritative.
    - v75.2 and v75.3.1 correct feetY −55 but UNSAFE_HORIZONTAL at action366 after board364 and close365; former ticket1021, latter1027. In v75.3.1 actual build passed, natural surface24/24, 16 stations and384 free corridor cells, 67/72 NPC at tick1900, no player arrival. Same real failure not inferred from earlier build incident. Body x17.399,z12.468; shallow `inside` accepted before deeper target. Exact subsequent horizontal shift unproved. v75.3.2 successful scoped guided run is a separate [Evidence](../../work/verification-of-historical-evidence/001-8-historical-guided-transport.evidence.trace.md), not retroactive conversion of failures or broad player-input/multiclient acceptance.
    - See [station geometry](001-2-station-queues.decision.trace.md) and [physical approach](001-11-physical-approach-counterexamples.evidence.trace.md). Waiting actors in their slots face predecessor or door with actual body orientation; independent egress clears full door sweep. Distinguish CLEAR_DOOR from PARK, and reserve door corridor, per-person destination and swept route together; only truly independent clear routes may execute concurrently. Earlier v53 waits for full parking serially; newer route ownership must not release an unresolved exit. Coordinates X10/X11 and V73 queue/exit arrangement are laboratory examples, not product dimensions. Never count ticket, queue counter, cleanup or hidden NPC as physical passage.
    - v58 Q139–Q141 read actual fixed wall and route against owner revision; Q143 explicit repair lease only. No spontaneous respawn, blanket protected shaft or inference of full player mining/explosion/maintenance acceptance. `fixedWallStepClear`, `fixedWallRouteClear`, `repairStationDoorWithLease` and `beginRealMultistop`/`tickRealMultistopExit` are historical lookup leads, not new production authorities. See [intermediate exchange](../../work/verification-of-historical-evidence/001-18-intermediate-exchange-recipes.evidence.trace.md) and [current transport](001-8-current-native-transport.evidence.trace.md).

    - D1 dated source reports v75.2 490 events, 67/72 NPC at tick1800, ticket1021 F1–F15; v75.3.1 ticket1027 F1–F11, 67/72 tick1900. Both unsafe aborts, cleanup NOT_RUN. The reported idle fall and flying-start fixture are separate human observations. v75.2 removed the real 2×4 deck before acknowledged client prearm; v75.3 proposed eight physical support cells and prearm before close-door acknowledgement, and a natural-surface fixture independent of flying player Y. Fixture placement is not a production building policy. v75.3 compile failed at `ServerPlayer.serverLevel()`; v75.3.1 used `(ServerLevel)player.level()`, not a motion change. These early NOT_RUN statements are chronological, not the current v75.3.2 guided-run status. Both original raw hashes were verified against renamed members `EVIDENS/HISTORISKA-RAEXPORTER/A3-v75.2-REAL-PLAYER-FAIL-original.zip` (SHA-256 `5a955e26e79d81a5f30608cbcd81c7a5de3aea6d217c8b68a8751b33bd8703e6`, 490 events, run `6022f982-be1d-4d32-988c-c657784c6775`) and `A3-v75.3.1-REAL-PLAYER-FAIL-original.zip` (SHA-256 `333033b8b441beaca8017f0ef5689e554914c5cd701ddae5f9b2d70070033012`, 492 events, run `9cbae2a0-2250-49c9-aae6-9d460c2f8038`). Both CRCs and native build logs passed; physical action 364 BOARD_GROUP, 365 CLOSE_DOORS and 366 unsafe denial verified in both. Last heartbeats: 67/72 completed, 1469/1482 physical steps, 31/31 and 73/74 sync ACK/sent respectively; both cleanup NOT_RUN. Neither has a player_carrier_step event. This supports precise failure scope, not the exact causal mechanism. The separate v75.3 compile-failure log remains source-reported unless recovered.

- historical-ground-and-recovery-recipes
  - Material: Historical TEKNISK-DESIGN.md SHA-256 `969b3bcaac38134c7905bb8db31332ebf3092ad4651b0e0c5f81c24b636eefd4`, lines 31–39 and 105–130; [preserved guided-lift source](../../../experiments/guided-lift/source-manifest.json).
  - Material Kind: Source-reported failure diagnosis and scoped unverified historical revision, not a production patch.
  - Description: v75 actually built but failed before traffic at DOCK_DECK_FOREIGN_BLOCK (X+1/Z+8,Y=-61); block type not logged, suspected natural superflat surface. The 16/16 station layout result did not cover the floor inside the shaft. v75.1 fixture requires preflight of all 24 floor offsets X1/2,Z0–11 before constructing initial deck, only AIR/natural GRASS_BLOCK/DIRT or unchanged journal-owned AIR; preserve walls X0/3, door Z12 and hall Z13+, bedrock/foreign or revised cells denied. Restore exact original ground through the existing journal. This is not permission for product excavation; actual worksite mutation authority and proper anchor height still govern. Historical v75 pose-reconciliation proposal allowed only vertical correction with entire same-car X/Z AABB, ≤2.25 Y deviation, measured ≤.16 Y/tick collision move, same identity/ACK and wait until normal inside envelope; wrong X/Z, death or obstruction deny. It did not qualify free input or authorize teleport. Use current physical safety contracts, not these fixture thresholds. v75.1 second-run action407 failure was reported as attempting rematerializeEmptyCar before yieldDockFor; [dock lifecycle](001-5-dock-lifecycle.decision.trace.md) owns the required release/claim/verified revival order. Observed stuck owner/action is stronger evidence than proof of every internal causal step.

- deeper-player-boarding-counterexample
  - Material: `G2-NPC-VISUALISERING-OCH-SPELARE-I-HISS.md`, exact baseline identity `0e384332f6fcd661c96634a49b83d12fb5c36874b0b6a96534fecda41b6396fd` in [source provenance](../../../experiments/preserved/source-provenance/source-members.json), and [retained v75.3.2 producer](../../../experiments/guided-lift/source-manifest.json).
  - Material Kind: Historical source report and recipe, not newly executed test.
  - Description: The v75.3.1 `groupComplete` accepted a player as soon as `inside(actor,car)` returned true, before the intended deep boarding target. v75.3.2's source recipe requires measured AABB plus the inner X+1.5/2.5, Z+2.30 ±0.12 target in that particular STANDARD fixture, using ordinary collision-tested Entity.move and client acknowledgement. The recipe adds secure-boarding and carrier-step observations including actual bounds/lane/Y/client sequence. The later scoped success has its own Evidence, and does not prove that the exact preceding horizontal displacement was caused by the shallow predicate, nor generalize the fixture coordinates to all profiles or simultaneous players. Reuse the physical proof and separate timing/identity observations, not the numerical fixture threshold as a product constant.
  - Material Limits: No new native execution, final carrier safety or player-input acceptance.

## Preservation And Fidelity

- Preservation State: [v75.2 reduced observations](../../../experiments/guided-lift/evidence/v75.2-observations.json) and [v75.3.1 reduced observations](../../../experiments/guided-lift/evidence/v75.3.1-observations.json) preserve exact outcome, failure and action 364/365/366 rows when present, with counts and boundary samples for repeated events. This is not a full trace or proof of the underlying horizontal shift mechanism. The earlier v71.1–v75.1 observations are now also reduced, with result, progress, failure and identity evidence. Exact earlier producing source is not established by the related v75.3.2 code. Originals remain temporary review input.
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Routine intermediate events are represented by counts; repetitive critical observations may be represented by first/last samples. Exact complete trace and all historical producer versions are not reconstructed by this reduction. No new native execution.

## Interpretation Limits

- Does Not Prove: Simultaneous distinct players, unrestricted player input, arbitrary station orientation, generic fleet recovery, actual unloaded simulation, current native regression.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 3–42.
- `BEVISREGISTER-ALLA-RAEXPORTER.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/BEVISREGISTER-ALLA-RAEXPORTER.md`, lines 1–58.
- `G2-NPC-VISUALISERING-OCH-SPELARE-I-HISS.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/G2-NPC-VISUALISERING-OCH-SPELARE-I-HISS.md`, lines 1–61.
- `TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md`, lines 221–239.
- `TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md`, lines 264–270.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: k4MBkYA_kiS540T0KqJ6lU0utOMhGV-KMLJDWHmxu7s

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: AGWc9Iro-tqzhLe4P0-k9xYjHYgv1d9l6Ej1JCcJi14