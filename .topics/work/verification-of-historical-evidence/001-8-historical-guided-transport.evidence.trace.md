# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:47:16
  - Trace: [001-verification.trace.md](../../specification/verification/001-verification.trace.md)
  - Origin:
    - [relative](../../specification/verification/001-verification.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 20:14:13
  - Authors: Forge (ChatGPT)
  - Why: Revise the local migration candidate for source consolidation, experiment preservation and Sigma archive-retirement policy.
  - Summary: Historical guided transport and its limits
  - Status: ready/local

---

# Historical guided transport and its limits

## Supported Claim Or Question

- Supported Claim Or Question: What did the earlier A3 v75.3.2 real Minecraft experiment prove, and can it prove simultaneous distinct players?
- Evidence Role: Reusable scoped real guided PlayerCarrier and multi-car method; negative correction of a misleading inference from the filename and later review.

## Provenance

- Known Source: `I0.18zk` historical baseline (provenance only), member `EVIDENS/HISTORISKA-RAEXPORTER/A3-v75.3.2-REAL-72NPC-3PLAYER-PASS-original.zip`, SHA-256 `99e8dc844e9a6caa1758442d9fd3d329009dc94292d3512f9f30909cdb05f863`, event file `events-20b8fe92-3e29-444c-a38a-d24b3de8b4d8.jsonl`. BEVIS-OCH-BESLUT §5. Exact archive CRC and 761 event rows inspected during migration.
- Preservation Basis: Exact selected [v75.3.2 experiment source](../../../experiments/guided-lift/source-manifest.json) and [reduced successful observations](../../../experiments/guided-lift/evidence/v75.3.2-observations.json), including all arrival identities and terminal outcomes. Original raw archives remain temporary review inputs.
- Provenance Limits: No fresh native rerun, independent saved-world audit or proof of simultaneous distinct clients; prior source/report observations distinct from raw event observations.

## Evidence Material

- guided-raw
  - Material: [v75.3.2 reduced observations](../../../experiments/guided-lift/evidence/v75.3.2-observations.json).
  - Material Kind: Reduced native observations verified against exact nested original.
  - Description: 2026-11-23 real run, 72 verified NPC arrivals, 75 total board/alight, three completed guided player trips, one cancelled wait, 1777 physical steps, 521 motion ACK of 521 sent, 75 mismatch/resends, 217 real carrier deck steps, 1736 deck blocks verified, 5 carrier arm ACKs, zero vertical drift/recovery, max onboard 11, 82 stops, 39 adaptive calls, 24 natural surface preflight cells, physical_errors=0, cleanup VERIFIED. Three arrivals tickets 1068, 1075, 1076 at floors 10, 15, 0 all have exactly the same player UUID; all player_pose events also one UUID. Human render approval and unload/restart express explicitly NOT_RUN. Thus not three simultaneous players.
- failed-predecessors
  - Material: [v75.1 successful observations](../../../experiments/guided-lift/evidence/historical/v75.1-pass.json), [v75.2 failure](../../../experiments/guided-lift/evidence/v75.2-observations.json) and [v75.3.1 failure](../../../experiments/guided-lift/evidence/v75.3.1-observations.json).
  - Material Kind: Predecessor raw archive and source-report references; v75.2 and v75.3.1 exact nested raw hashes verified in the linked failure Evidence.
  - Description: v75.1 guided 72+3 (75 board/alight, 1693 steps, 346 client ACK, zero mismatch), but all three player arrivals share UUID 380df991-f603-344c-a090-369bad2a924a. User observed free WASD fall risk and return-dock problem; not instrumented free input. v75.2 and v75.3.1 real UNSAFE_HORIZONTAL after boarding; v75.2 67 NPC arrivals at final tick. Real bearing deck, server/client prearm ACK and deep boarding envelope required; BlockDisplay does not support player, premature deck removal and shallow inside check unsafe. v75.3.2 method PASS does not extend to unrestricted WASD/jump/sprint, full capacity, chunk boundaries or visual acceptance. Use preserved LiftPreviewProbe, MovingCarrierDeckPolicyContract, DockHandoffCoordinatorContract, CarrierPosePolicyContract, PhysicalPassengerMotion and CabinEntranceGeometry in the guided-lift experiment; source manifest identifies exact member bytes. The local JDK21 replay of two stress programs, 14 contracts and a 41-file syntax audit passed; it is not native execution. Client 26.3 keyPresses alone does not clear moveVector; current scoped client-only accessor local 17/17, real mixin stress separately gated. Preserve actual geometry, physical ACK, full AABB, stopped safe recovery, no server-only push/teleport/global noClip. Prior audit recommendation to recover multi-client recipe is a lead, not established proof of two simultaneous distinct clients in this archive.

## Preservation And Fidelity

- Preservation State: Exact original v75.3.2 and v75.2/v75.3.1 source identities and SHA-256 values were checked during migration. The reduced event observations preserve their scoped results and identities; the original ZIPs are temporary review inputs only. See [verified predecessor failures](../../specification/transport/001-12-projection-and-client-failures.evidence.trace.md). Other reported recipes and source-only observations remain distinct.
- Fidelity Notes: Three trips are not three distinct people. Retain the single UUID, accepted guided scope and NOT_RUN together. No new test request or broader acceptance.
- Known Losses: Repeated poses, ACKs and carrier steps are summarized by counts and endpoint samples rather than retaining every row; exact detailed intermediate sequence is not recoverable from the reduction alone. No new native execution.

## Interpretation Limits

- Does Not Prove: Simultaneous multi-client riding, free movement, all capacity/profiles, chunk boundaries or current production transport speed.
- Must Not Be Treated As: An instruction to rerun accepted guided method simply for grounding or as proof of all remaining M1.2 gates.
- Not Yet Used As: Multi-client acceptance or post-ZK native speed.

## References

- `BEVIS-OCH-BESLUT.md` (historical source locator) — archive member `DOKUMENTATION/BEVIS-OCH-BESLUT.md`, lines 87–94.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](../../specification/verification/001-verification.trace.md)
  - Value: cBsr__rKKm43Tt0X1MHIFjiqBvqlKK6avS0zEofdcmw

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: McOYOix0mXRjUI0w1nmhgotcWNlYCCuVked97wdN4Zc