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
  - Created At: 2026-12-03 14:48:08
  - Authors: Forge (ChatGPT)
  - Why: Preserve material source-delta observations at their existing evidence owner without adding tasks or duplicating operative rules.
  - Summary: Current physical transport ports and custody
  - Status: ready/local

---

# Current physical transport ports and custody

## Supported Claim Or Question

- Supported Claim Or Question: Which native behaviors are already present, and which constraints are still candidate-specific?
- Evidence Role: Baseline implementation boundary for later transport work.

## Provenance

- Known Source: Historical IMPLEMENTATION §5 and the frozen I0.18zk NativeLiftAccess and NativePlayerCarrier sources; ZJ/ZK scope documented separately.
- Preservation Basis: Scoped extraction from the identified historical source ranges; original inputs remain available in the external historical reserve.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: `I0.18zk` historical baseline (provenance only).
  - Material Kind: Source-bound technical evidence and limitations.
  - Description: Scope and observations follow.
    - LiftFleet owns direction/FIFO/manifest/permits/sweeps. Source dock retained until arrival; efficient undock open. STANDING_FEET deck Y−1 and roof Y+3; legacy replay distinct. CabinGeometry three profiles/four directions. Explicit opt-in NativeCabinReadback MATCH is observation, not receipt; StationDoor two iron halves and supports via common CellGroup. Current local 541 cabin/door and 512 passenger checks incl432 setup. Ready FIFO prefix, no head skipping; expired offer requires safe return; ARRIVE requires original receipt chain and closed doors. Partial exit preserves remaining custody and dock reservation.
    - DOCK_LIFECYCLE binds car/action/revision; only empty demand PARKING/RESTORING, fresh door/body/BE/wall support checks, support removed last, verified readback and Fleet commit before release. Same ID revival, no foreign overwrite. U 59 local; Z/ZA native scoped parking/revival; exact historical observations and replay below. NPC/PLAYER ticket discriminator; allowedPlayer default false; original player UUID/serial, no synthetic NPC or offscreen player ACK, additive replay, distinct PersonRegistry identities. X reverse-order exit candidates retain legitimate occupied slots; actual grounded full-body egress; 523 local incl432 fixture. The frozen `exitCell` preserves distinct currently observed valid landing positions before choosing available slots, and permits a still-held own NPC to cross another passenger's path only under scoped soft-pair checks; a stationary/released body, real player or foreign body blocks terminal landing. This is not a permanent egress lease, and ordinary idle egress turnover remains unresolved. Do not equate clearance of the door with completion at a safe landing.
    - Current shared STANDARD path is restricted to up to 21 total, one player, separate column, at least 21 distinct landings. The recovered I0.18zk `NativeLiftAccess.StationAccess` validates a continuous single-floor queue (1–128 cells), 1–64 egress cells, a nonempty disjoint through-line and at most 256 walk cells; all reserved cells lie within registered walk scope. The station anchor is outside the queue/egress/through lists; both door approaches are required in the protected through-line. The constructor checks tower ownership, dimension, stop height and no shaft/door intrusion. These are current adapter registration bounds, not approved gameplay size limits. D1 allows multiple players and in-korg overlap; current NativeLiftAccess.mixedOffer/knownCabin limitations are implementation gaps, not general policy. ZJ guidedNpcDoor reuses the bounded physical doorway recipe with actual full-body grounding and current grant; implementation details and negative history belong to [native integration evidence](../../work/verification-of-historical-evidence/001-9-native-integration-lessons.evidence.trace.md), [capacity evidence](../../work/verification-of-historical-evidence/001-3-zj-capacity.evidence.trace.md) and [station queues](001-2-station-queues.decision.trace.md).
    - NativePlayerCarrier disposable 64 sessions; Post at most 16 online players. Explicit client module registration and network path. Session nonce/ticket/sequence with actual server and client pose; armed ACK before movement is not physical completion; retry same frame/operation. Rebind only from verified stationary safe body/support and current receipt cursor. Actual reconnect, death/dimension, menu/cancel, unrestricted WASD/jump/sprint and mixed state remain open. NoGravity lifecycle needs recovery. Client-only accessor clears both keyPresses and moveVector; local V45+432 and codec15, not general native stress.
    - `NativeCabinMotion` composes `LiftStepper.MotionPort` with the existing gateway and readback. The historical CellGroup limit is 96 cells including unchanged clearance/support, bound to exact Fleet action/layout/palette and previous receipt; default-deny group guard, advisory preflight, fresh after-ACK check, support-first clear/move/fill and full block/body readback. `NativeCabinMotion.cursor` reconstructs the physical pose solely from the contiguous VERIFIED original step chain with matching command/palette and rejects spans over 512 vertical blocks (candidate limit); no second persisted physical pose. Its rearm path admits only a matching receipt-derived pose with no original step or a PREPARED one, never an attempted or ambiguous write. A partial/unknown group fences its entire scope; manual adoption cannot split it. A verified restored original source state and same mandate can reopen the same original without a false ACK or write. Mixed-state repair and step-history retention remain open. Local 514 API checks/34 steps and three negative cases do not prove native runtime.
    - Parking/metro arrival admission is a separate [arrival facilities contract](../services/001-4-arrival-facilities.decision.trace.md), not lift or native cadence evidence.

- loaded-transport-zb
  - Material: [Scoped ZB raw audit](../../../experiments/capacity-and-shared-support/evidence/zb/raw.txt), [journal replay](../../../experiments/capacity-and-shared-support/evidence/zb/replay.txt), [saved witness](../../../experiments/capacity-and-shared-support/evidence/zb/saved-witness/saved-witness-manifest.json).
  - Material Kind: Prior actual native transport outcome, independently checked in migration.
  - Description: ZB terminal FAIL was incorrect late IDLE pose check after successful physical exit. 131/131 source, 6/6 saved, 738/738 cells, 62 groups VERIFIED, 34 NPC plus 13 player carrier steps, 168/168 frame ACK, seven keyboard patterns, same second car PARK/RESTORE; player.exit seq971, zero tickets, seal1111. Human confirmed control after exit. The corrected [test oracle](../../work/verification-of-historical-evidence/001-9-native-integration-lessons.evidence.trace.md) is not a new successful native run. Raw `I0.18zb-NATIVE-PLAYER-EXIT-TEST-FAIL-original.zip`, source `I0.18zb-NATIVE-LOADED-INTEGRATION-SOURCE.zip`, audit `I0.18zc-M1.2-VERIFIERING.zip`. The repeated ZB raw/journal check confirms these observations including exit seq971. No full mixed capacity, free ride input, rejoin or cadence proof.

- parking-revival-scope
  - Material: [Z exact witness](../../../experiments/capacity-and-shared-support/evidence/z/source-manifest.json), [ZA exact witness](../../../experiments/capacity-and-shared-support/evidence/za/source-manifest.json), [Z journal replay](../../../experiments/capacity-and-shared-support/evidence/z/journal-replay.txt), [ZA journal replay](../../../experiments/capacity-and-shared-support/evidence/za/journal-replay.txt), [ZA client ACK](../../../experiments/capacity-and-shared-support/evidence/za/client-frame-ack.json).
  - Material Kind: Historical scoped native timeouts independently replayed during archive migration using exact tested historical foundation code in scratch, not new runtime tests.
  - Description: Z and ZA each have 131 matching source hashes, six saved hashes, 738 matching terminal cells, same original NPC identity, two rides and 34 movement receipts. Z: seal961,43 verified groups, PARK verified, second car DORMANT with released envelope; actual player remained outside original required cell, restore/player boarding/scaffold NOT_RUN. ZA: seal917,45 groups, same second car PARK/RESTORE verified, second car BOARD; 98 exact frame/ACK pairs and seven input masks observed. Actual player at (1033.5,-55,1035.5), iron deck and clear feet/head, ground=false, no flight; temporary gravity fence released at STOP but durable ticket remains OFFERED. No boarding receipt, completed player ride or scaffold. Z and ZA both remain INCOMPLETE_TIMEOUT, not integrated PASS. The historical ZA plan records the Z saved player pose (1034.599,-55,1040.934) outside initial cell (1034,-55,1038), with no established cause of displacement. The corrected setup stages the player outside NPC traffic and performs a single checked placement before issuing the player ticket, never after ticket issuance to fake progress; PLAYER_INITIAL → PLAYER_READY → RESTORE → BOARD are distinct observations. ZA then exposed false ground status during armed capture despite actual iron deck and free body. The ZB source-reported support check uses actual foot-plane/full AABB and collision support at -0.01; missing floor or a body .02 above support is rejected even with ACK/flag. These are historical source-specific checks, not universal motion constants or a permission to write body flags. The historical ZJ plan additionally records staged fixture calendar catch-up via the ordinary `planAdvance` before dispatch, not a shortened boarding deadline or forced arrival. Preserve this distinction when investigating the [ZK capacity failure](../../work/verification-of-historical-evidence/001-4-zk-local-candidates.evidence.trace.md). Exact report identities: [historical development plans](../../../experiments/preserved/source-provenance/source-members.json). `make test EXPERIMENT=preserved-witnesses` rechecks the selected saved cells, entity and player flags and retained client ACK tuples without opening original ZIPs; does not replay the native session.

- frozen-cabin-readback-and-runtime-boundary
  - Material: [Original compact source-delta review identities](../../../experiments/preserved/source-provenance/source-members.json), group `compact-source-delta-review`, especially NativeCabinReadback and ServerFoundationRuntime; exact frozen counterparts in the [source transfer](../../../experiments/preserved/frozen-baseline/source-manifest.json).
  - Material Kind: Exact source comparison, not a new run.
  - Description: The frozen `hardPairsClear` checks actual bounding-box intersections before and after carriage; any pair containing a player is rejected even if each individual ticket is authorized. This is a known narrower candidate, not the adopted in-cabin overlap policy in [passenger custody](001-3-passenger-custody.decision.trace.md). Do not carry that hard-pair rejection forward as a general product rule. Earlier readback required vanilla `onGround` for everyone; frozen player support checks actual feet plane and collision support without changing that flag (the ZA/ZB evidence above explains why). The existing runtime installs the carrier only while station movement is idle before driver installation, advances guided players after observation when healthy and no journal command is in flight, and closes the disposable carrier before station teardown and lane shutdown. Shutdown does not cancel durable tickets. Existing dock-lifecycle group/currentness and cadence mechanisms remain under the same Fleet/Gateway owners.
  - Material Limits: No new native multi-player, reconnection, unrestricted input, ordinary bootstrap or performance acceptance; this identifies exact source constraints for subsequent scoped M1.2 work.

## Preservation And Fidelity

- Preservation State: Inherited source observations, selected exact historical journals, compact physical witnesses and old auditors are preserved; original archives are external historical reserve, not repository dependencies.
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Only selected terminal saved scope and reduced trace are retained; main source transfer is separate. No new native experiment here.

## Interpretation Limits

- Does Not Prove: All transport profiles, multiple real clients, representative exchange, physical rejoin, unrestricted player motion or native post-ZK cadence.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- `IMPLEMENTATION.md` (historical source locator) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 58–70.
- `IMPLEMENTATION.md` (historical source locator) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 30–30.
- `BEVIS-OCH-BESLUT.md` (historical source locator) — archive member `DOKUMENTATION/BEVIS-OCH-BESLUT.md`, lines 81–81.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: k4MBkYA_kiS540T0KqJ6lU0utOMhGV-KMLJDWHmxu7s

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: PrZRT-XXYnwKK5j3CGMfnYGlgmYTLPodWuHWShf9WRk