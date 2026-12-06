# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 16:58:42
  - Trace: [001-2-2-1-1-1-1-1-1-loaded-boarding-recovery.task.trace.md](001-2-2-1-1-1-1-1-1-loaded-boarding-recovery.task.trace.md)
  - Origin:
    - [relative](001-2-2-1-1-1-1-1-1-loaded-boarding-recovery.task.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 18:15:10
  - Authors: Forge (ChatGPT)
  - Why: Identify a concrete missing recovery dependency before commissioning a redundant native restart
  - Summary: Current native rejoin and body proof do not support replayed BOARD
  - Status: ready/local

---

# Loaded BOARD recovery source boundary

## Supported Claim Or Question

- Supported Claim Or Question: Can the existing native composition qualify a replayed BOARD with offered custody under the exact four-file boarding-opportunity candidate, without adding a new recovery contract?
- Evidence Role: First bounded local recovery investigation; exact source analysis and negative reachability disposition, NOT a new native failure or model run.

## Provenance

- Known Source: [Native held PASS](001-2-2-1-1-1-1-1-sigma-native-held-pass.evidence.trace.md), [full candidate verification](001-2-2-1-full-candidate-verification.evidence.trace.md), [candidate recipe](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/candidate.json), [source identities and relevant candidate lines](001-2-2-1-1-1-1-1-1-1-loaded-boarding-source-boundary.json), [ordinary recovery](../../../specification/architecture/001-13-ordinary-recovery.decision.trace.md), [custody](../../../specification/transport/001-3-passenger-custody.decision.trace.md).
- Preservation Basis: Verify exact active inputs against prior carrier and materialize all four candidate substitutions in memory, check each declared before/after SHA-256. Inspect the actual unchanged guards and candidate source, not a recreated fixture contract. Receipt retains actual line text and source identities.
- Provenance Limits: No target reboot or runtime probe executed in this investigation. Earlier positive held-native evidence and local 151-check witness retain their original scope; a model evidence port returning positive reconciliation is not a native proof.

## Evidence Material

- car
  - Material: [Fleet](../../../../src/main/java/com/simblocktower/foundation/lift/LiftFleet.java), [Stepper](../../../../src/main/java/com/simblocktower/foundation/lift/LiftStepper.java), [NativeLiftAccess](../../../../src/main/java/com/simblocktower/neoforge/NativeLiftAccess.java)
  - Material Kind: Exact source inspection.
  - Description: Fleet starts with empty session-local armed set. planReconcile requires actual Check.REJOIN before arming current Action. Stepper returns that operation before any phase-specific step; NativeLiftAccess proves REJOIN only when the car is IDLE with closedDock (unchanged in the exact candidate). A replayed BOARD cannot reach its candidate expiry/board/return policy via this path. NPC and player BOARD targets independently require reconciledCar and open dock. Changing the timer or invoking additional Posts cannot enable this path. Do not convert an open dock into a fabricated closed/IDLE proof.
- body
  - Material: [PersonRegistry](../../../../src/main/java/com/simblocktower/foundation/person/PersonRegistry.java), [NativeStationPresence](../../../../src/main/java/com/simblocktower/neoforge/NativeStationPresence.java), [NativeMovementController](../../../../src/main/java/com/simblocktower/neoforge/NativeMovementController.java), [NativeLiftAccess](../../../../src/main/java/com/simblocktower/neoforge/NativeLiftAccess.java)
  - Material Kind: Exact source inspection.
  - Description: PersonRegistry.authorizes requires the exact ACTIVE generation and same-session confirmed binding. A replayed body is not automatically confirmed. Existing planConfirmBody requires uniqueCurrentBody for ACTIVE; NativeStationPresence.uniqueCurrentBody delegates to station-anchor proof whose atRecordedAnchor excludes any existing lift ticket, including OFFERED and RIDING. NativeLiftAccess.body and movement require current authorization and BrainFence. A persisted marker or actual UUID match alone cannot grant either movement or custody. Simply allowing BOARD in REJOIN would not supply missing body evidence and would risk bypassing safety.
- fixture
  - Material: [Actual native probe](../../../../scripts/native-diagnostic/src/main/java/com/simblocktower/transportprobe/TransportProbe.java), [runtime](../../../../src/main/java/com/simblocktower/neoforge/ServerFoundationRuntime.java), [root](../../../../src/main/java/com/simblocktower/foundation/SimulationRoot.java)
  - Material Kind: Source-bound fixture review.
  - Description: TransportProbe opens the existing native runtime but warmup always calls configure; the capacity path registers initial shaft and fixture, installs station presence and initially materializes bodies. No qualified same-save BOARD rebind path exists in that probe. Repeating initial setup would not demonstrate original durable tickets and body recovery. This is separate from the candidate's tested session-local boarding budget.
- disposition
  - Material: [Recovery task](001-2-2-1-1-1-1-1-1-loaded-boarding-recovery.task.trace.md), [movement design](001-2-1-movement-and-handoff-design.task.trace.md), [M1.2](../../plan/sim-block-tower/001-1-2-m1-2-loaded-mobility.milestone.trace.md).
  - Material Kind: Bounded work disposition.
  - Description: Do not request a save/load batch or attempt the second fixture implementation iteration until a native owner-local loaded-rejoin contract can qualify original bodies and open-dock manifest. The first local investigation reaches the task's stop/re-estimate boundary because the dependency is missing, not because a new target test failed. Separate recovery preparation from boarding correction; keep original native PASS and 54/54 candidate regression. Next bounded design: phase-specific observation of complete stationary geometry and open door receipt, exact car Action and manifest, original offered/RIDING physical body identity/generation and native safety fence, verified absence of foreign/ambiguous bodies, correct conservative session policy. Establish what existing ports can express and who owns fresh body authority before changing any code. Negative proof must reject missing body, mismatched generation or door/geometry, and ambiguous receipt. No new persistent owner, teleport, respawn, fake proof, resetting tickets, or loosening normal authorization. Only then estimate actual reattachment implementation and two-start native witness. If this crosses a wider lifecycle architecture boundary, split it as distinct product work and reassess landing feasibility explicitly rather than quietly widen the four-file correction. Estimate: one bounded source/design iteration to settle this contract, implementation/native estimate conditional on result; no operator action now. Windows offline durability still independent and open.

## Preservation And Fidelity

- Preservation State: Exact candidate recipe and all 121 canonical production files unchanged; prior model, native and historical witnesses preserved.
- Fidelity Notes: In-memory candidate identity validation and actual source predicates, not an execution of native recovery. Prior model recovery uses a qualified fixture REJOIN, not this actual native adapter.
- Known Losses: No actual BOARD restart observation, no complete native rejoin contract, no body reattachment implementation or timing measure.

## Interpretation Limits

- Does Not Prove: A failed actual restart, a completed correction integration, general unloaded recovery, multiplayer acceptance, or a solved speed/egress problem.
- Must Not Be Treated As: Authority to waive recovery gate or use test-only fabricated rejoin or marker proof.
- Not Yet Used As: A native Handoff or final product acceptance.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-2-1-1-1-1-1-1-loaded-boarding-recovery.task.trace.md](001-2-2-1-1-1-1-1-1-loaded-boarding-recovery.task.trace.md)
  - Value: DtzUwnW6LjCYiiJFNCPFb0x-wBu1_Rl79WMytDQIdng

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: gt4-oCSDjV-5QhRoj_DOGgWtItjR1XwfRdnr_9looDw