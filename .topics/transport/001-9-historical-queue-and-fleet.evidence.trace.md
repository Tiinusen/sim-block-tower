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
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Historical physical queue and fleet integration
  - Status: ready/local

---

# Historical physical queue and fleet integration

## Supported Claim Or Question

- Supported Claim Or Question: What did the earlier queue, physical boarding and direction experiments prove or falsify?
- Evidence Role: Scoped historical evidence; source-based learning for present transport owner.

## Provenance

- Known Source: Historical G2 geometry and boarding reports, v49–v53 and previous actual source/evidence references.
- Preservation Basis: Exact baseline retained; scoped extraction from the identified source ranges.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: [Frozen baseline](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip).
  - Material Kind: Source-bound technical evidence and limitations.
  - Description: Scope and observations follow.
    - v49 0/12 despite 29 full-body entries,53 FIFO moves,512 visible step checks,8 exits,12 clean; OTHER_LIVING_BODY_BLOCKED at last door step. isPushable false inside did not alone clear doorway. v50 7/14, Q110 eight entries/exits,28 queue advances,64 concurrent-route ticks; Q109/Q107 board timeout near threshold, Q100/Q104–106 blocked at exit parking. No injuries/drops, all 14 clean. v52 Q115 6 in one, Q116 6 in two, Q117 10 in three; individual egress rank, parking and reserved route, actual full body proof.
    - v53 three separate five-case runs, each 5/5,56 NPC journeys,25 complete tickets,969 block steps,96 FIFO movements,461 ticks simultaneous boarding and5 clean. Correct equality check 16 fields, not17. Max visible occupancy2–4; no 21 capacity evidence, no actual players, no real unloaded-chunk proof. fixture_vanilla_paths_validated=0 with safe-grid paths/fallbacks: controlled physical movement, not routine vanilla PathNavigation proof.
    - v44 Q43–50 6/8,1466 physical car steps; late arrival lookahead and bad delivery commit on restored empty WAITING car. v39 PX17/18 actual F0↔F15 two loaded express cars,174 steps,14 sealed stops F1–14; denied door at F1. Other v39 five of21 failed for route override/landing. Shared 12Z three-lane span and explicit commissioned stops remain design, not all profile acceptance.
    - Boarding concurrency means actual simultaneous physical routes, not ticket count. Release queue slot only after AABB vacates; start next on actual safe available door column; no broad noclip outside cabin, door closes only after valid entry/abort. Hypotheses about wrong-direction head bypass (strict FIFO vs real sidestep vs separate directional queues) are comparisons, not approved rule. Freeze traffic seeds and P50/P95/worst wait, completions, occupancy, empty runs, stuck and tick cost. Full cabin stops admission, does not automatically reverse. Later [intermediate exchange](../verification/001-18-intermediate-exchange-recipes.evidence.trace.md) and current [native boundary](001-8-current-native-transport.evidence.trace.md) refine this history.

## Preservation And Fidelity

- Preservation State: Original source, evidence and reference indexes retained in frozen baseline.
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Detailed trace, exact fixture setup and full code remain in the original material; no new native experiment here.

## Interpretation Limits

- Does Not Prove: Current native maximum capacity with several players, dynamic routing fairness, visual acceptance or full chunk continuity.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- [G2-SAMTIDIG-BOARDING-OCH-FLOTTPOLICY.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/G2-SAMTIDIG-BOARDING-OCH-FLOTTPOLICY.md`, lines 1–44.
- [G2-POC-SCHAKTGEOMETRI-OCH-TRAFIKKONTRAKT.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/G2-POC-SCHAKTGEOMETRI-OCH-TRAFIKKONTRAKT.md`, lines 1–53.
- [ARBETSKONTRAKT-OCH-GROUNDING-VALIDERING.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/ARBETSKONTRAKT-OCH-GROUNDING-VALIDERING.md`, lines 1–46.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 374–378.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: iIEYQ3Qgv4pu-CEVvDGq6Yc21LvppQ4AGl3mVDxdXVU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: -0URpkGiC2YC6BmyH6_iLsG3x68lGc9YaviIA25jstU