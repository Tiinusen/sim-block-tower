# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-05 20:01:39
  - Trace: [001-1-boarding-expiry-diagnosis.task.trace.md](001-1-boarding-expiry-diagnosis.task.trace.md)
  - Origin:
    - [relative](001-1-boarding-expiry-diagnosis.task.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 13:48:50
  - Authors: Forge (ChatGPT)
  - Why: Close the local discriminating diagnosis before native test selection
  - Summary: Controlled journal delay reproduces underfilled mixed-capacity departure
  - Status: ready/local

---

# Controlled journal-delay boarding regression

## Supported Claim Or Question

- Supported Claim Or Question: Can a bounded delay of an existing journal acknowledgement, without changing Fleet policy or moving bodies artificially, cause the retained mixed-capacity scenario to depart underfilled?
- Evidence Role: Second bounded local diagnostic iteration; affirmative causal counterexample for the active implementation under the injected condition, not proof of the exact historical host schedule or a corrected product.

## Provenance

- Known Source: [Diagnostic Task](001-1-boarding-expiry-diagnosis.task.trace.md), [prior comparison](001-1-1-active-zk-comparison.evidence.trace.md), [original negative journal](../../../../experiments/capacity-and-shared-support/evidence/migration-zk-local-replay/failed-capacity.journal), [exact ZK source manifest](../../../../experiments/preserved/adapter-model-fixtures/zk-java-inputs.json), [overlay materializer](../../../../experiments/preserved/adapter-model-fixtures/check_fixture_pool.py), [original capacity oracle](../../../../experiments/capacity-and-shared-support/checks/CapacityCompositionAudit.java), [independent journal oracle](../../../../experiments/capacity-and-shared-support/checks/CapacityJournalAudit.java).
- Preservation Basis: [Diagnostic runner](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-schedule/run.py), [test-only observer](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-schedule/BoardingScheduleObservation.java), [exact command/input receipt](https://github.com/Tiinusen/sim-block-tower/blob/26a273deea5a67fdd98c7ac30c276f88e58887d8/experiments/capacity-and-shared-support/diagnostics/boarding-schedule/evidence/receipt.json), [decoded comparison and raw witness identities](https://github.com/Tiinusen/sim-block-tower/blob/26a273deea5a67fdd98c7ac30c276f88e58887d8/experiments/capacity-and-shared-support/diagnostics/boarding-schedule/evidence/comparison.json). Original raw journals, per-Post samples, original trace and full stdout for both arms and all subprocesses are retained in the immutable published Major 005 revision. For current reading use the [compact comparison](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-schedule/evidence/comparison-summary.json) and [verified archive manifest](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-schedule/evidence/archive-manifest.json); the latter records all 16 exact Git blob identities and SHA-256 values.
- Provenance Limits: Linux/JDK21 local API-model only. All 116 deferred-main bytes match the existing active source manifest; 248 API double sources and exact overlays verified. No native test, no production or original oracle mutation. The test-only observer reads real grants and geometry; it changes observer overhead. Control retains the original one-millisecond model cadence and armed player ACK delay of two Posts. The one intervention is a latch before the next genuine journal worker append, submitted to its existing executor after order13 is OFFERED, leading player physically deep, order13 not deep. Latch releases after 120 actual model Posts, with 10-second failsafe; no false ACK, direct pose setting, global clock alteration or fabricated physical receipt.

## Evidence Material

- control
  - Material: [Control stdout](https://github.com/Tiinusen/sim-block-tower/blob/26a273deea5a67fdd98c7ac30c276f88e58887d8/experiments/capacity-and-shared-support/diagnostics/boarding-schedule/evidence/control.stdout.txt), [control journal](https://github.com/Tiinusen/sim-block-tower/blob/26a273deea5a67fdd98c7ac30c276f88e58887d8/experiments/capacity-and-shared-support/diagnostics/boarding-schedule/evidence/control.tsv.journal), [control schedule](https://github.com/Tiinusen/sim-block-tower/blob/26a273deea5a67fdd98c7ac30c276f88e58887d8/experiments/capacity-and-shared-support/diagnostics/boarding-schedule/evidence/control.tsv.schedule.tsv), [independent journal audit](https://github.com/Tiinusen/sim-block-tower/blob/26a273deea5a67fdd98c7ac30c276f88e58887d8/experiments/capacity-and-shared-support/diagnostics/boarding-schedule/evidence/control-journal-audit.stdout.txt).
  - Material Kind: Actual positive control, original acceptance oracle.
  - Description: All three compilation subprocesses exit 0. Control composition exit 0, journal audit exit 0; 21 first physical riders, 21 original arrivals, one order22 overflow, 26 groups and 21 distinct landings. 530 raw frames independently checksum/sequence validated. BOARD seq181 cursor689 due1089; 21 offers seq182; order13 RIDING seq291 cursor997 (92 units spare); order14 RIDING seq288 cursor990. First MOVING seq296 and first physical step post1022 have 21 original riders.
- held
  - Material: [Held stdout](https://github.com/Tiinusen/sim-block-tower/blob/26a273deea5a67fdd98c7ac30c276f88e58887d8/experiments/capacity-and-shared-support/diagnostics/boarding-schedule/evidence/held.stdout.txt), [held journal](https://github.com/Tiinusen/sim-block-tower/blob/26a273deea5a67fdd98c7ac30c276f88e58887d8/experiments/capacity-and-shared-support/diagnostics/boarding-schedule/evidence/held.tsv.journal), [held schedule](https://github.com/Tiinusen/sim-block-tower/blob/26a273deea5a67fdd98c7ac30c276f88e58887d8/experiments/capacity-and-shared-support/diagnostics/boarding-schedule/evidence/held.tsv.schedule.tsv), [original independent oracle failure](https://github.com/Tiinusen/sim-block-tower/blob/26a273deea5a67fdd98c7ac30c276f88e58887d8/experiments/capacity-and-shared-support/diagnostics/boarding-schedule/evidence/held-journal-audit.stdout.txt).
  - Material Kind: Deliberate negative control on the original code.
  - Description: Composition exit 1 with original "departure without full mixed occupancy"; independent journal oracle exit 1 at trace scope (terminal ride not reached). 312 raw frames independently validated. BOARD seq181 cursor736 due1136; 21 offers seq182. Gate starts Post858 cursor836 due1136, releases Post978, no failsafe timeout. For both order13 and order14 exactly 120 sampled gate Posts, 118 with pending lane ACK, one unique observed pose per person; order13 remains (1054.5,1042.4000000000003) and NoAI. After release Post980 fresh cursor839, order13 starts WALKING; Post1149 cursor1125 GUIDED_DOOR, still not deep; Post1160 cursor1136 switches to RETURN; seq278 cursor1144 WAITING with original order13. Order14 likewise returns at seq293 cursor1189. 21 offered, 14 RIDING, seven same-order WAITING before first MOVING seq309 cursor1216; first physical carrier step Post1244 explicitly lists only 14, excluding 13 and 14. Original failure independently had 20, not the same severity. No terminal success asserted for the held arm.
- mechanism
  - Material: [Movement fence](../../../../src/main/java/com/simblocktower/neoforge/NativeMovementController.java), [adapter target](../../../../src/main/java/com/simblocktower/neoforge/NativeLiftAccess.java), [lane](../../../../src/main/java/com/simblocktower/foundation/journal/AsyncCommandLane.java), [driver](../../../../src/main/java/com/simblocktower/foundation/SimulationDriver.java), [calendar](../../../../src/main/java/com/simblocktower/foundation/calendar/CalendarTimeline.java), [Fleet](../../../../src/main/java/com/simblocktower/foundation/lift/LiftFleet.java), [Stepper](../../../../src/main/java/com/simblocktower/foundation/lift/LiftStepper.java).
  - Material Kind: Exact source and correlated actual experiment.
  - Description: MovementController.readable denies movement while lane.inFlight; beforeTick pauses rather than advancing uncommitted state. Real ordinary observations accrue while the worker is held. Driver catches calendar up after install, bounded by existing deadlines. Fleet BOARD due starts at ALIGHT completion, offers reserve same FIFO seat; adapter chooses RETURN when the calendar reaches due and passenger is not deep; Stepper first considers actual board proof then requires safe return; Fleet cannot close with outstanding offers. In held run, clearance/geometry not fabricated; before the gate target granted but no movement, after gate real walking and doorway progress resume, then the deadline interrupts an otherwise still-offered movement. Both actual original oracle and the journal identify an underfilled departure. The evidence supports a sufficient mechanism: elapsed calendar consumes the boarding budget even during system-imposed physical fence. It does not show that the old intermittent miss had the same cause, that every delayed ACK must underfill, or that a lawful blocked/no-demand underfilled departure is wrong. Falsifier for any correction is the same held arm plus preserved control and safe-return/low-demand/recovery tests, with actual body/seat proof and unchanged original occupancy oracle.
- next
  - Material: [Correction Task](001-2-causal-correction-and-regression.task.trace.md), [clock domains](../../../specification/architecture/001-7-clock-domains.decision.trace.md), [budgeted execution](../../../specification/architecture/001-12-budgeted-execution.decision.trace.md), [custody](../../../specification/transport/001-3-passenger-custody.decision.trace.md), [dispatch](../../../specification/transport/001-4-collective-dispatch.decision.trace.md), [progress control](../../../specification/engineering/001-2-1-1-progress-stop-and-estimate-control.decision.trace.md).
  - Material Kind: Evidence-led disposition and updated estimate.
  - Description: Diagnostic now has a demonstrated mechanism and test, not permission for an arbitrary fix. Retain the safety fence and common ordinary calendar; do not extend every timer, synthesize receipts or force all departures full. Investigate an owner-local, bounded boarding opportunity policy that distinguishes system-imposed unavailability from a real blocked offer, with explicit recovery and no starvation. Current configured boardingWindowTicks is a maximum for pending compatible demand in Fleet, and the calendar contract requires ordinary deadlines; changing clock basis or extending due is a semantic design question, not a local integer tweak. Do not select policy before checking its exact contract, persisted car/replay and M2 chunk-unavailable implications. The frozen-source-only harness must explicitly admit an identified candidate separately without mutating old hashes. Stop after this discriminating result; initial 1–3 transport estimate consumed 2 local iterations, not enough for the remaining design, candidate verification and regression. Provisional revised remaining 3–4 local iterations (one design/candidate boundary, one to two owner-local implementation and discriminating controls, one regression/disposition), total 5–6, excluding native. If design cannot fit, report concrete blocker at the next gate, not another uncontrolled replay. Actual work turns since progress-control baseline: 3/8 first review; Windows diagnostic 2/2 blocked, strict Windows gate open. No Sigma intervention needed now.

## Preservation And Fidelity

- Preservation State: Both original run outputs, raw model journals, schedule TSVs and command logs preserved as source-bound experimental witnesses at the verified published Major 005 revision, and in the original Major 005 carrier. The 16 historical raw files were removed from the current tree only after exact published Git blob identity checks; the compact comparison and manifest remain locally. Historical negative untouched. Original evidence and descendants are retrievable at the same commit; only archive references and preservation statements changed here, with downstream Parent integrity updated. No experimental result or acceptance criterion changed.
- Fidelity Notes: In samples the cursor/state/deep/leadDepth are read before movement; body pose/grant sampled after movement on same Post. Pending rows have fresh=false, cached domain values, actual body/ACK observations. Post and calendar not interchangeable. Full receipt records each process exit; runner exit 0 only means both arms attempted, not test acceptance.
- Known Losses: Model lacks actual Minecraft physics and real tick timing. One controlled held arm, scheduling still variable, no statistical reliability estimate. Original held oracle intentionally aborts at underfilled departure; no claim of later completion.

## Interpretation Limits

- Does Not Prove: Exact historical cause, deterministic repeated reproduction across hosts, actual native tick latency, a production correction, recovery across restart or M1.2 closure.
- Must Not Be Treated As: Permission to remove durable safety fencing, globally modify clock or increase boarding window, fake a full cabin, or declare all underfilled departures invalid.
- Not Yet Used As: A native result or full product acceptance; candidate design review remains necessary.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-boarding-expiry-diagnosis.task.trace.md](001-1-boarding-expiry-diagnosis.task.trace.md)
  - Value: Kt-gOvi8DGE2rX-2tu1Gkx6_04TLNwasDgLeJvmgpyU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: bOpM5v05LNQ1dFWucBn7XA6bS7T_wsktWaNx7dWUIqI