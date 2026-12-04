# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:47:16
  - Trace: [001-verification.trace.md](001-verification.trace.md)
  - Origin:
    - [relative](001-verification.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 14:13:05
  - Authors: Forge (ChatGPT)
  - Why: Consolidate the unaccepted migration candidate with exact historical source evidence; retain artifact identity and qualified Parent.
  - Summary: Loaded integration evidence and falsified transport oracles
  - Status: ready/local

---

# Loaded integration evidence and falsified transport oracles

## Supported Claim Or Question

- Supported Claim Or Question: Which loaded integration failures and scoped successes should constrain future M1.2 verification rather than be repeated?
- Evidence Role: Bounded native results and verified root causes reported in prior audits; distinct from current local candidate status.

## Provenance

- Known Source: BEVIS-OCH-BESLUT §§4–5, IMPLEMENTATION, exact I0.18r–I0.18zj original and verification archives inside `I0.18zk` historical baseline (provenance only). Use source and raw indexes for precise run identity.
- Preservation Basis: Prior summaries plus fresh independent historical journal/raw verification of ZB, ZC, ZG, ZH and ZI on disposable copies. Actual prior native runs, not newly executed Minecraft tests.
- Provenance Limits: Keep actual observations separate from diagnosis/hypothesis; ZI door geometry supported by modeled old/new comparison and later native ZJ result, not standalone measured native collision-shape proof.

## Evidence Material

- native-contact-and-scaffold
  - Material: [Scoped ZC raw audit](../../experiments/capacity-and-shared-support/evidence/zc/raw.txt), [journal replay](../../experiments/capacity-and-shared-support/evidence/zc/replay.txt), [saved witness](../../experiments/capacity-and-shared-support/evidence/zc/saved-witness/saved-witness-manifest.json).
  - Material Kind: Prior native evidence and local diagnosis.
  - Description: The [loaded body/walk evidence](001-15-body-and-walk.evidence.trace.md) owns the R/S NoAI/contact negative and correction. The [historical scaffold evidence](../construction/001-9-historical-scaffold.evidence.trace.md) owns the earlier NB/SL/JT and FS4 outcomes and their negative limits. ZC native scaffold observations are consolidated in [current construction integration](../construction/001-8-current-construction.evidence.trace.md); the selected raw and journal witnesses below remain reproduction material.
- loaded-transport-and-oracle
  - Material: [Scoped ZB raw audit](../../experiments/capacity-and-shared-support/evidence/zb/raw.txt), [journal replay](../../experiments/capacity-and-shared-support/evidence/zb/replay.txt), [saved witness](../../experiments/capacity-and-shared-support/evidence/zb/saved-witness/saved-witness-manifest.json).
  - Material Kind: Native proof and explicitly corrected test oracle.
  - Description: ZB terminal FAIL was incorrect late IDLE pose check after successful physical exit. 131/131 source, 6/6 saved, 738/738 cells, 62 groups VERIFIED, 34 NPC plus 13 player carrier steps, 168/168 frame ACK, seven keyboard patterns, same second car PARK/RESTORE; player.exit seq971, zero tickets, seal1111. Human confirmed control after exit. Correct oracle uses positive production exit proof and subsequent durable release, not final arbitrary idle position; negative missing proof still fails. Raw `I0.18zb-NATIVE-PLAYER-EXIT-TEST-FAIL-original.zip`, source `I0.18zb-NATIVE-LOADED-INTEGRATION-SOURCE.zip`, audit `I0.18zc-M1.2-VERIFIERING.zip`. The repeated ZB raw/journal check confirms these observations including exit seq971. No full mixed capacity, free ride input, rejoin or cadence proof.
- capacity-negative-chain
  - Material: [Scoped ZG raw audit](../../experiments/capacity-and-shared-support/evidence/zg/raw.txt), [journal replay](../../experiments/capacity-and-shared-support/evidence/zg/replay.txt), [saved witness](../../experiments/capacity-and-shared-support/evidence/zg/saved-witness/saved-witness-manifest.json). [ZH audit](../../experiments/capacity-and-shared-support/evidence/zh/raw.txt), [ZI audit](../../experiments/capacity-and-shared-support/evidence/zi/raw.txt).
  - Material Kind: Native failures plus bounded correction evidence.
  - Description: ZF compile ambiguous Ticket; explicit ZG imports fixed native compile. ZG timeout before first ACK, 132 source and 1673 raw cells matched, seal71, waiting player, idle car, zero NPC/groups. ZH actual boot passed; 39 frames/34 ACK, 159/182 steps, 18 bodies (17 waiting NPCs and one player in the saved prefix), no final native seal; vanilla Entity.push during pending durable commit calls ManagedVillagerPushMixin → NativeStationPresence.softPair → PersonRegistry.person → JournalEngine.requireHealthy. Local model previously invoked after drain. ZI narrow installed original binding observation (owner thread, same current level/save/person/generation, session-confirmed, live bodies, no passengers, immediate lifecycle invalidation, journal fence), not general committed-read API. Strict normal authorization remains. Old exact source reproduced failure with pending real append, real callback and negative stale/foreign/player/fenced probes. Native ZI no crash, 180/182 steps, 21 NPCs, 22 queue slots, 154/154 ACK, 8 NPC plus player riding, 13 waiting, no carrier step; 1672/1673 cells matched (deliberate future obstruction, actual stone instead of expected air at 1041,-55,1025); retained as a mismatch, not normalized to PASS. 157 replan waits, 92 at same threshold, 15 NPCs. Door lip hypothesis + frozen fixture calendar catch-up corrected in ZJ; no production Fleet deadline change. `guidedNpcDoor`: reuse v75.3.2 actual axis-separated movement, .18 max step, center .625 not .5 for scoped STANDARD NPC column, align within 1/64, full swept AABB, current identity/ticket/open dock, actual Entity.move and ground probe, orient head/body, no competing path; exit straight until whole body cleared. Old ZI model failed measured lip, corrected model and scoped ZJ actual passed. For other door/profile/multi-player still verify. Original `I0.18zf-NATIVE-CAPACITY-COMPILE-FAIL-original.zip`, `I0.18zg-NATIVE-CAPACITY-BOOTSTRAP-TIMEOUT-original.zip`, `I0.18zh-NATIVE-CAPACITY-PAIR-CRASH-original.zip`, `I0.18zi-NATIVE-CAPACITY-BOARDING-FAIL-original.zip`; exact source reconstruction and repro in corresponding verification archives. No new broad collision exception.

- local-negative-model-recipes
  - Material: [30 exact historical M1.2/body audit source identities](../../experiments/capacity-and-shared-support/checks/historical-local-models/source-manifest.json); earlier variants preserved as exact sources or verified deltas.
  - Material Kind: Historical model/source oracles for production body, client, composition and capacity boundaries. Source fidelity checked here; no rerun against the deferred production source.
  - Description: The recovered bootstrap model requires the first real client callback to return an observation for the configured transport endpoint; the scaffold-only scenario must not activate gravity/ACK. Composition checks bind actual callback ACK to session and sequence, release restores gravity, and sample collision callbacks while the real command lane is pending and idle. Invalidation while append is pending must immediately revoke an own-NPC soft-pair observation; unrelated ACK must not restore it without a fresh matching body confirmation. The scoped historic capacity model exercises partial door passage and return of the original queue order, collision-limited motion without forged pose, absence of verified door support, 22 actual tickets for 21 seats, complete translated original bodies and individual egress. Its old separate player-column/intersection restriction is a model of the scoped implementation, not the later required cabin policy allowing own NPC and real-player overlap; [passenger custody](../transport/001-3-passenger-custody.decision.trace.md) owns the operative design. Unknown/foreign bodies remain hard blockers. No new native or model PASS is inferred merely from source retention.

## Preservation And Fidelity

- Preservation State: ZB/ZC/ZG/ZH/ZI exact selected journals and chunk payloads, provenance, source-hash lists and independent audit results retained under the capacity experiment; [selected producer sources and verified deltas](../../experiments/capacity-and-shared-support/producer/source-manifest.json). R/S/T have their own compact physical witnesses under [loaded body/walk evidence](001-15-body-and-walk.evidence.trace.md); parking/revival evidence for Z/ZA belongs to [native transport](../transport/001-8-current-native-transport.evidence.trace.md). Other source families still need final archival disposition. Historical exact ZIP identities remain temporary review inputs.
- Fidelity Notes: FAIL terminal can be incorrect oracle only when independent evidence proves required behavior; genuine crash and timeout remain negative. Separate native and API models. Retain current [ZJ evidence](001-3-zj-capacity.evidence.trace.md) and [ZK candidate](001-4-zk-local-candidates.evidence.trace.md).
- Known Losses: Complete region files and repetitive event rows not preserved by scoped reduction; some producer versions and old supporting adapter/production source still require disposition. No fresh native execution. ZH raw prefix cannot prove safe shutdown.

## Interpretation Limits

- Does Not Prove: Full M1.2, paid construction, multiple simultaneous players, all profiles, normal recovery, offscreen equivalence or final speed.
- Must Not Be Treated As: Authorization to repeat closed native tests, generic noClip, journal bypass or a new test plan.
- Not Yet Used As: Universal loaded or unloaded acceptance.

## References

- `BEVIS-OCH-BESLUT.md` (historical source locator) — archive member `DOKUMENTATION/BEVIS-OCH-BESLUT.md`, lines 25–64.
- `BEVIS-OCH-BESLUT.md` (historical source locator) — archive member `DOKUMENTATION/BEVIS-OCH-BESLUT.md`, lines 67–86.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](001-verification.trace.md)
  - Value: 2_ENtpWXnuzu0lGYQ5BBnHvFxYDSSnj-lq_M0RynLVM

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: xyVk1sBFPT4v5kuFKAnwS6XPdPqPC25xZhaIdsXRhTc