# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:29
  - Trace: [001-construction.trace.md](001-construction.trace.md)
  - Origin:
    - [relative](001-construction.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 15:00:21
  - Authors: Forge (ChatGPT)
  - Why: Consolidate remaining historical scaffold scenario semantics and superseded display-only premises into domain evidence.
  - Summary: Historical native scaffold and construction evidence
  - Status: ready/local

---

# Historical native scaffold and construction evidence

## Supported Claim Or Question

- Supported Claim Or Question: What prior physical scaffold techniques should be reused rather than rediscovered?
- Evidence Role: Earlier source-bound positive and negative evidence, independent of present native scope.

## Provenance

- Known Source: A1.1 scaffold audit, A3 v24–v31.1 original result rows.
- Preservation Basis: Scoped extraction from the identified historical source ranges; original inputs are retained temporarily during review.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: [v25](../../../experiments/world-npc-contracts/evidence/a3-history/v25.json), [v29](../../../experiments/world-npc-contracts/evidence/a3-history/v29.json), [v30](../../../experiments/world-npc-contracts/evidence/a3-history/v30.json), [v31.1](../../../experiments/world-npc-contracts/evidence/a3-history/v31.1.json).
  - Material Kind: Reduced native scaffold result, setup, metrics and cleanup observations.
  - Description: Scope and observations follow.
    - v24 2/4, v25 three PASS in four terminal-result attempts across three named cases (QH0 initially aborted on a foreign mob and then passed on retry; also retain the separate fixture_area_changed setup rejection with no terminal result), v26 5/5, v27.1 NB 9/9, v28 SL 10/10 (64 support segments, 256 leases, four builders), v29 JT 12/12, v30 4/9, v31.1 4/5. Non-PASS is not silently green. FS4 corrected local/world X alignment; its earlier failure was abort/retrieval, not general scaffold invalidation. Abort midspan gradual retire still UNVERIFIED in v31.1: four supports created/retired, zero permanent floor writes. Retiring temporary supports alone does not establish a successful floor takeover; FS8 similarly exercises retreat/heading without permanent floor writes. Older scaffold producers report result before cleanup; keep cleanup as a separate outcome, not an implicit PASS. A later successful cleanup does not reverse a failed scenario.  later ZC scoped single-builder result is separate. Current ZK shared floor takeover remains local.
    - Native passable/supporting blockgrid, JIT only as worker advances, shared return-path leases, retain last safety obligation, physical readback, foreign edits untouched. Display-only scaffold cannot support bodies; no emergency teleport from BuilderWorksiteGuard. Floor handoff only after support and retreat proof.
    - Relevant exact source classes: A3JustInTimeScaffoldSuite, A3NativeScaffoldBlocks, A3SharedScaffoldSuite, A3FloorTakeoverSuite; selected exact producer classes and verified deltas are in the [world/NPC experiment](../../../experiments/world-npc-contracts/source-manifest.json) and [producer manifest](../../../experiments/world-npc-contracts/variants/producer-deltas/source-manifest.json). Review before changing ScaffoldSupportRegistry/WorldMutationGateway. General room/roof/shaft ordering and multi-crew, two adjacent towers with actual unload, permanent floor with abort remain distinct contexts; no rerun of v26–29 just to reconfirm.

- grounding-and-visual-negative-history
  - Material: [v24](../../../experiments/world-npc-contracts/evidence/a3-history/v24.json), [v25](../../../experiments/world-npc-contracts/evidence/a3-history/v25.json), [v26](../../../experiments/world-npc-contracts/evidence/a3-history/v26.json), [v27.1](../../../experiments/world-npc-contracts/evidence/a3-history/v27.1.json), [v28](../../../experiments/world-npc-contracts/evidence/a3-history/v28.json), [v29](../../../experiments/world-npc-contracts/evidence/a3-history/v29.json). Older D1 source SHA-256 `0a88a3de18a8f0433d34635054ca3717d485bdc9641bb6ae68874ee015251a92`, lines 2213–2479, supplies historical human observations and diagnosis.
  - Material Kind: Original reduced result/metric rows and separately reported human observations, not a new native run.
  - Description: QP0 mock unsafe shaft denied access; QP1 grounded entry/work/exit passed. QP2 had 20 up/20 down ticks and one work placement; QP3 aborted after 11 up/11 down and zero placements. Both stood at floor Y=-60 but remained ungrounded (reported tick105→134 and87→116); NoAI retained while gravity enabled. Neither crossed exit nor closed door or removed scaffold at result; emergency cleanup is not safe egress. QH0 restored AI/gravity; QH1 collision contact requested -0.080 Y with measured zero motion and onGround true on real floor; QH2 abort then safe egress; no manual onGround setter or teleport. The distinct later Foundation body mechanism is not proved by these mock fixtures. v26 five technical display-route PASS did not satisfy Sigma: visible scaffold intersected glass, display alone did not support bodies and a decorative prop/free flight was insufficient. v27.1 real registered grid blocks accepted visually in NB1/2/3 (not integrated lift or persistence proof). SL used pre-placement at reservation and sequential workers; 64 physical sections/256 claims prove shared leases, not JIT or autonomous simultaneous work. JT v29 proved scoped lazy forward placement, but Sigma observed retirement only at final destination, fixed heading and slower than expected vanilla motion. Preserve these quality negatives separately from 12 terminal PASS labels. FS0/5/6/7 scoped pass (FS7 no NPC travel); five other v30 cases wrote/removed zero supports or permanent floors despite movement. The two independent local/world coordinate errors affected JIT deployment and retreat checks; v31.1 corrected world-X using actual cell coordinates but FS4 remains not accepted. The operative support requirements remain in [temporary shared support](001-5-temporary-support.decision.trace.md), not in the old display-only design or emergency-cleanup outcomes.

- original-scaffold-test-contracts
  - Material: Historical HISSSCHAKT-SCAFFOLD-KONTRAKT.md variants and [v29](../../../experiments/world-npc-contracts/evidence/a3-history/v29.json), [v30](../../../experiments/world-npc-contracts/evidence/a3-history/v30.json), [v31.1](../../../experiments/world-npc-contracts/evidence/a3-history/v31.1.json).
  - Material Kind: Historical proposed and executed fixture contracts, not all outcomes approved.
  - Description: QP2/3 and SC0–4 originally used display-only route sections; the later real-grid support requirement superseded this physical/presentation premise, not the measured failure or abort observations. Preserve planned Q0–Q5 distinctions: deny access if car/rider occupies scope; drain and reserve then actual door/route; genuine progressive support, work-cell refusal while occupied and exactly one verified write after clearance; actual exit before restoring door/releasing access; safe interruption through death, cancel, unload or restart without orphaned claims. Those mock fixtures did not prove integrated Lift/Builder. JT0–11 isolate reservation without writes, progressive two-sided shared support, abort of one worker while another continues, future reservation without placement, foreign edit refusal, lost worker holding future retreat obligations, four idempotent reservation holders, volume-only 64 deploy/64 retire operations, physical body guard and vertical up/down traversal. FS0–8 separately test permanent-floor-only, progressive return takeover, shared two/four builders, abort without unintended floor writes, foreign edits and actual body fence even when a lease is missing; FS7 is volume-only, FS8's .18 block/tick and yaw are historical motion experiments, not approved ordinary walking speed. Instrument deployment tick, actor/position and distance, zero writes at reservation, actual XYZ/ground/body rotation, unused segments, conflict and retirement, cleanup and terminal result. Distinguish declared oracles from actual per-case evidence; one physical write per tick was a scoped fixture scheduling limit, not a global production throughput value. The later [temporary support contract](001-5-temporary-support.decision.trace.md) controls operative behavior. No emergency teleport, forced onGround or display cleanup as travel proof.

## Preservation And Fidelity

- Preservation State: Reduced result and cleanup observations for v24–v31.1 and selected producer code retained; original archives are temporary review input.
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Routine intermediate events are represented by counts; repetitive critical observations may be represented by first/last samples. Exact complete trace and all historical producer versions are not reconstructed by this reduction. No new native execution.

## Interpretation Limits

- Does Not Prove: All current shared support, paid construction, multiple crews or chunk parity.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- `17-SCAFFOLD-OCH-BYGG-BEVISAUDIT.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/17-SCAFFOLD-OCH-BYGG-BEVISAUDIT.md`, lines 1–40.
- `15-KRAVSPARBARHET-POC-ANTIMONSTER.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/15-KRAVSPARBARHET-POC-ANTIMONSTER.md`, lines 1–32.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-construction.trace.md](001-construction.trace.md)
  - Value: E-MUq5G9bqgeIU5Jb6oJc1E1E32APW5BCQGH6B6ZBgE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: gl2s1V_l1KN0zcuThC7BxgrfZgMYLURFfFHluryQDnE