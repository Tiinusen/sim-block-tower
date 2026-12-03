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
  - Why: Restore exact inherited source details during semantic review; independent acceptance pending.
  - Summary: Historical projection, dock and player synchronization failures
  - Status: ready/local

---

# Historical projection, dock and player synchronization failures

## Supported Claim Or Question

- Supported Claim Or Question: Which specific failures preceded the scoped guided transport success?
- Evidence Role: Historical negative evidence and targeted technical recipes; version-specific scope.

## Provenance

- Known Source: A3 historical raw register, G2 visible passenger report and technical recipes; exact v75.2 and v75.3.1 nested raw exports re-read in this migration. No new native run.
- Preservation Basis: Exact baseline retained; scoped extraction from the identified source ranges.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: [Frozen baseline](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip).
  - Material Kind: Source-bound technical evidence and limitations.
  - Description: Scope and observations follow.
    - v71.1 recovered two actual failed runs: NPC and PLAYER FAIL in each, no deliveries, eight NPC boardings, 26 cleanup drops and foreign edits per run; EXPRESS/UNLOAD NOT_RUN. Do not equate v70 local simulation with v71 native projection. v72 NPC/PLAYER FAIL, unload/restart/Express NOT_RUN; 72 tickets, 7 actual arrivals, 18 boarded, 317 car steps, 424 NPC and 283 player queue steps; 67 positive action ACK. OPEN_DOORS action39 watchdog440 ticks at F14/Z5 overlapping car projections. Exact blocking body unproved. 4569 cells restored, zero foreign edits/drops. User rejected queue and button placement. V73 source hypothesis was narrowly soft own-boarding Villager interaction in another active car, NOT blanket exemption or a known v72 root cause. See [passenger custody](001-3-passenger-custody.decision.trace.md).
    - v73 real client-desync failure: 338 events, 56 board,46 alight,1021 car steps; 558 NPC/554 player queue steps, action260 REGISTERED_RIDER_OUTSIDE:1056, 46/72 NPC and 0 player arrivals, visual and unload/Express NOT_RUN; 15905 cells restored,72 own bodies removed, no foreign edits/drops. v74 real Y-drift failure: 51/72 NPC, player F2→F11 +2Y, unsafe abort, cleanup NOT_RUN, queue orientation not accepted. v75.1 separately guided 72+3 PASS and user reported actual WASD fall beyond its oracle. Its second run had 72 NPC and first F1→F15 ticket1073 success, but ticket1074 reserved retired car0 at F15 while idle car1 held DOCK15. OPEN_DOORS action407 DOCK_REVIVAL_WAIT → ACTION_NO_PROGRESS after440 ticks, cleanup NOT_RUN. Preserve one actual dock owner and reconcile its reservation/revival before opening; do not make a second projection authoritative.
    - v75.2 and v75.3.1 correct feetY −55 but UNSAFE_HORIZONTAL at action366 after board364 and close365; former ticket1021, latter1027. In v75.3.1 actual build passed, natural surface24/24, 16 stations and384 free corridor cells, 67/72 NPC at tick1900, no player arrival. Same real failure not inferred from earlier build incident. Body x17.399,z12.468; shallow `inside` accepted before deeper target. Exact subsequent horizontal shift unproved. v75.3.2 successful scoped guided run is a separate [Evidence](../verification/001-8-historical-guided-transport.evidence.trace.md), not retroactive conversion of failures or broad player-input/multiclient acceptance.
    - See [station geometry](001-2-station-queues.decision.trace.md) and [physical approach](001-11-physical-approach-counterexamples.evidence.trace.md). Waiting actors in their slots face predecessor or door with actual body orientation; independent egress clears full door sweep. Distinguish CLEAR_DOOR from PARK, and reserve door corridor, per-person destination and swept route together; only truly independent clear routes may execute concurrently. Earlier v53 waits for full parking serially; newer route ownership must not release an unresolved exit. Coordinates X10/X11 and V73 queue/exit arrangement are laboratory examples, not product dimensions. Never count ticket, queue counter, cleanup or hidden NPC as physical passage.
    - v58 Q139–Q141 read actual fixed wall and route against owner revision; Q143 explicit repair lease only. No spontaneous respawn, blanket protected shaft or inference of full player mining/explosion/maintenance acceptance. `fixedWallStepClear`, `fixedWallRouteClear`, `repairStationDoorWithLease` and `beginRealMultistop`/`tickRealMultistopExit` are historical lookup leads, not new production authorities. See [intermediate exchange](../verification/001-18-intermediate-exchange-recipes.evidence.trace.md) and [current transport](001-8-current-native-transport.evidence.trace.md).

    - D1 dated source reports v75.2 490 events, 67/72 NPC at tick1800, ticket1021 F1–F15; v75.3.1 ticket1027 F1–F11, 67/72 tick1900. Both unsafe aborts, cleanup NOT_RUN. The reported idle fall and flying-start fixture are separate human observations. v75.2 removed the real 2×4 deck before acknowledged client prearm; v75.3 proposed eight physical support cells and prearm before close-door acknowledgement, and a natural-surface fixture independent of flying player Y. Fixture placement is not a production building policy. v75.3 compile failed at `ServerPlayer.serverLevel()`; v75.3.1 used `(ServerLevel)player.level()`, not a motion change. These early NOT_RUN statements are chronological, not the current v75.3.2 guided-run status. Both original raw hashes were verified against renamed members `EVIDENS/HISTORISKA-RAEXPORTER/A3-v75.2-REAL-PLAYER-FAIL-original.zip` (SHA-256 `5a955e26e79d81a5f30608cbcd81c7a5de3aea6d217c8b68a8751b33bd8703e6`, 490 events, run `6022f982-be1d-4d32-988c-c657784c6775`) and `A3-v75.3.1-REAL-PLAYER-FAIL-original.zip` (SHA-256 `333033b8b441beaca8017f0ef5689e554914c5cd701ddae5f9b2d70070033012`, 492 events, run `9cbae2a0-2250-49c9-aae6-9d460c2f8038`). Both CRCs and native build logs passed; physical action 364 BOARD_GROUP, 365 CLOSE_DOORS and 366 unsafe denial verified in both. Last heartbeats: 67/72 completed, 1469/1482 physical steps, 31/31 and 73/74 sync ACK/sent respectively; both cleanup NOT_RUN. Neither has a player_carrier_step event. This supports precise failure scope, not the exact causal mechanism. The separate v75.3 compile-failure log remains source-reported unless recovered.

## Preservation And Fidelity

- Preservation State: Original source, evidence and reference indexes retained in frozen baseline.
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Detailed trace, exact fixture setup and full code remain in the original material; no new native experiment here.

## Interpretation Limits

- Does Not Prove: Simultaneous distinct players, unrestricted player input, arbitrary station orientation, generic fleet recovery, actual unloaded simulation, current native regression.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 3–42.
- [BEVISREGISTER-ALLA-RAEXPORTER.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/BEVISREGISTER-ALLA-RAEXPORTER.md`, lines 1–58.
- [G2-NPC-VISUALISERING-OCH-SPELARE-I-HISS.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/G2-NPC-VISUALISERING-OCH-SPELARE-I-HISS.md`, lines 1–61.
- [TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md`, lines 221–239.
- [TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md`, lines 264–270.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: iIEYQ3Qgv4pu-CEVvDGq6Yc21LvppQ4AGl3mVDxdXVU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: vemI120jeRWVjZujS8UC77FICV3QAxxaDg06nZX39qM