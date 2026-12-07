# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-07 11:47:16
  - Trace: [003-canonical-mobility-integration.task.trace.md](003-canonical-mobility-integration.task.trace.md)
  - Origin:
    - [relative](003-canonical-mobility-integration.task.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-07 19:19:40
  - Authors: Forge (ChatGPT)
  - Why: Preserve exact first-shaft revision, real owner conflict and next bounded action
  - Summary: Initial shaft geometry readback, local verification and construction claim blocker
  - Status: ready/local

---

# Initial shaft geometry readback and unresolved construction ownership transfer

## Supported Claim Or Question
- Supported Claim Or Question: Can the first geometric Fleet service be registered from exact loaded shaft readback before a car exists, and can ordinary verified construction supply all required mutable cells without violating existing owners?
- Evidence Role: Fifth productive Batch A implementation turn; positive registration control using existing owner commands and discriminating negative construction-claim result. Partial integration only.

## Provenance
- Known Source: Qualified incoming pointerless carrier `sim-block-tower-007-1-1-1-1-1-1-1-1.handoff-package.zip`, Workspace archive SHA-256 `eef4df381b31b4ee18d2d1b5e45daf810f4dd08182dcf4a4de00e48bb7854044`, 2580 predecessor files, Core 0.63.0. [Task 003](003-canonical-mobility-integration.task.trace.md), [prior lifecycle evidence](003-7-station-observation-lifecycle.trace.md), [inventory](003-canonical-mobility-inventory.result.md), [transport profiles](../../../specification/transport/001-1-service-profiles.decision.trace.md), [architecture](../../../specification/architecture/002-current-architecture.trace.md), [continuity disposition](../../../roles/001-2-2-1-1-select-continuity-disposition.decision.trace.md), [estimate/stop controls](../../../specification/engineering/001-2-1-1-progress-stop-and-estimate-control.decision.trace.md). Same Forge holder under continuing explicit Sigma mandate; no new Entry or Handoff implied by carrier.
- Preservation Basis: [Source revision](../../../../scripts/source-revisions/initial-shaft-readback.json), [active ledger](../../../../scripts/active-source-revisions.json), [verification index](003-8-verification/verification-index.json), [exact diff](003-8-verification/canonical-source-revision.diff). Production map 124 members `75fc9326b42e5075448348e27acf846f3da32f2d6922a79c952953f6d641ccf8` evolves to 127 members `e90e6b997afb5926114625324fe93e7eb09851df0cd166450629bcd5b54464c0`, two replacements and three additions, 122 unchanged, all 56 historical test sources unchanged.
- Provenance Limits: Linux JVM 21 only, native requires JDK 25. Synthetic physical world, gateway claims and clearance in focused harness; actual FileJournal, construction and Fleet owner commands. No native compile, actual initial product construction, native body clearance, or real product play observed. No diagnostic initializer copied or promoted.

## Evidence Material
- initial-geometry
  - Material: [InitialShaftGeometry](../../../../src/main/java/com/simblocktower/foundation/lift/InitialShaftGeometry.java), [LiftFleet](../../../../src/main/java/com/simblocktower/foundation/lift/LiftFleet.java), [InitialShaftCommissioning](../../../../src/main/java/com/simblocktower/foundation/InitialShaftCommissioning.java).
  - Material Kind: Exact canonical Foundation code and bounded representative commissioning policy.
  - Description: Derive exact pre-registration observation footprint without a registered car, world reads, claims or journal mutation. Reuse Fleet logical registration gate and existing CabinGeometry and StationDoor; complete three-lane span, fixed stone side walls and chosen closed stone frontage including unserved heights, one initial docked car, all other moving cells AIR, every declared station door closed, existing supported door support material. All four orientations covered; 512-block observation-height ceiling is a chosen bound for first loaded slice, not production balance or complete supported profile catalogue. Rear enclosure, real stations/corridor and full physical passenger safety are not proven by this geometry. Verify estate, current gateway claim, expected material, no active operations/fences, no other shaft or worksite, no active scaffold/logical build, any static build claim verified and current, no build claim on mutable cells or on door supports currently required by the existing group guard. All actual cells require ENTITY_TICKING matching readback and independent scope clearance. Recheck at existing Fleet command planning; one service/layout/car frame, no new registry, world write, cell claim or positive movement permission. Invalid logical Fleet proposal may report generic INVALID_PROPOSAL; it is not a comprehensive reason taxonomy.
- construction-owner-boundary
  - Material: [BuildPlanRegistry](../../../../src/main/java/com/simblocktower/foundation/construction/BuildPlanRegistry.java), [SimulationRoot](../../../../src/main/java/com/simblocktower/foundation/SimulationRoot.java), [WorldMutationGateway](../../../../src/main/java/com/simblocktower/foundation/world/WorldMutationGateway.java), [focused control](003-8-verification/InitialShaftCheck.java).
  - Material Kind: Actual owner constraint and falsification of assumed ordinary construction-to-Fleet path.
  - Description: BuildPlanRegistry retains a claim for PENDING and VERIFIED cells. Existing supersession/cancellation releases still-unwritten PENDING tasks only; `carrierCellAvailable` rejects any construction claim, including VERIFIED, and StationDoor group includes unchanged supports. A real verified static wall task is compatible with readback; a real verified mutable transit task remains a BUILD_CLAIM blocker even when loaded geometry and all gateway ownership match. Reject without erasing task, altering gateway baseline or partially registering Fleet. The synthetic positive test seeds legitimate-in-test gateway claims without construction claims; this is explicitly not an implementation of ordinary construction/ownership transfer. Next required capability: qualify a narrow explicit durable handover of designated completed transit construction claims into Fleet, not reuse PENDING supersession, bypass carrier guards, silently erase verified history, or use a direct fixture paint/claim sequence. Review whole dedicated section scope, dependent room/route/crew/maintenance obligations, immutable verified history versus current claim, same-frame Fleet and construction owner disposition, cross-module frame/replay/checkpoint validation, and protection from conflicting subsequent construction admission (including door scope). Preserve static claims where compatible. A genuine ordinary construction/initialization producer remains open. If safe handover proves infeasible, stop and re-evaluate existing scope rather than another isolated model.
- native-preparation
  - Material: [NativeInitialShaftRegistration](../../../../src/main/java/com/simblocktower/neoforge/NativeInitialShaftRegistration.java), [ServerFoundationRuntime](../../../../src/main/java/com/simblocktower/neoforge/ServerFoundationRuntime.java), [NeoForgeCellPort](../../../../src/main/java/com/simblocktower/neoforge/NeoForgeCellPort.java).
  - Material Kind: Native source-only preparation seam, not compiled here.
  - Description: Explicit same-runtime no-load retainAll scope before service/station presence; require real later Post, all retained chunks may be read, idle lane and fresh exact readback. Native scope checks pending or actual block entities and all bodies in observed enclosing box with a contact margin. One explicit submission; planning repeats live checks and refuses closure before planning. Runtime owns lease closure on stop; initial scope must close before station preparation/presence or driver Posts. Closing after persistence starts is not rollback. No automatic producer, driver activation or durable positive movement proof; fresh actual attachment and cabin reconciliation still required. Native lifecycle/body/lease compilation and behavior NOT_RUN, and no focused mocked native wrapper test claimed. Ordinary Play remains lane-only.
- verification
  - Material: [Focused shaft harness](003-8-verification/InitialShaftCheck.java), [shaft output](003-8-verification/initial-shaft-check.txt), [v1 rerun](003-8-verification/station-access-v1-check.txt), [v2 rerun](003-8-verification/station-room-check.txt), [lifecycle rerun](003-8-verification/station-attachment-check.txt), [Foundation receipt](003-8-verification/foundation-receipt.json), [Foundation output](003-8-verification/foundation.txt), [activation output](003-8-verification/activation-checks.txt), [verification index](003-8-verification/verification-index.json), [JDK inspection](003-8-verification/java-version.txt).
  - Material Kind: Exact local Foundation JVM classes, real persistence and synthetic physical ports; historical regression and activation controls.
  - Description: All 54 Foundation suites pass, forbidden architecture edge rejected; first shaft 30/30, prior station v1 27/27, room 34/34, lifecycle 23/23 against current Foundation build; activation 59/59 separately. Controls include all axes, exact 520-cell representative footprint, unowned/foreign/mismatch/unloaded/body-or-block-entity/exposure-denied, changed load before planning, outside estate, one durable registration, duplicate refusal and journal replay without movement permission, static verified construction versus mutable verified claim. No historical test changes or relaxed thresholds. Initial streamed invocation unsupported, retried with bounded local subprocess and observed exit; not a failed product test. First focused pass repeated sequentially with prior controls after Foundation regression. Disposable generated build/activation outputs excluded; receipts and exact inputs retained.
- continuation
  - Material: [Task 003](003-canonical-mobility-integration.task.trace.md), [estimate/stop controls](../../../specification/engineering/001-2-1-1-progress-stop-and-estimate-control.decision.trace.md), [Test/Play/Playtest contract](../../../specification/engineering/001-1-1-1-1-1-1-1-1-test-play-playtest-contract.decision.trace.md).
  - Material Kind: Dependency disposition and conditional re-estimate.
  - Description: Fifth productive A turn, after four A turns and initial inventory. First geometry readback advances; newly demonstrated construction ownership handover blocks actual initial producer. Prior conditional additional A 2–4 includes this turn but new dependency offsets progress; re-estimate additional A 2–4 (1–2 dedicated handover and legitimate producer/initialization, 1–2 driver/clock/native composition including close/restore) conditional on feasibility. Other batches remain B 2–4 cadence/EXIT, C 3–5 actual interaction/shared access/onward route, D 2–4 V/B/scenario, E 1–2 integrated proof; 10–19 further productive work turns conditional, not calendar forecast or assurance. Do not reset prior actual-turn count, review at inherited eight/fifteen boundaries or earlier after two non-advancing attempts or a new dependency. Native target capability still open, not resolved by local tests. No Sigma action due, same Forge holder retains Task 003 and technical responsibility; information only and pointerless Workspace checkpoint. No formal transfer, Task/major/milestone closure, acceptance or remote mutation.

## Preservation And Fidelity
- Preservation State: Exact canonical source, bounded reproducing inputs/receipts and interpretation preserved in existing Task-linked evidence, predecessor history unchanged.
- Fidelity Notes: Local Foundation proof includes actual persistence with synthetic world/gateway input; source identity does not establish native compile. A successful registration on synthetic claimed geometry does not establish a legitimate construction producer or handover. No direct fixture placement or runtime initialization promoted.
- Known Losses: No native compilation or real server/client load/body observation, actual shaft build/claim transfer, ordinary play, integrated close/restart or player acceptance. Native environment remains unqualified.

## Interpretation Limits
- Does Not Prove: Actual commissioned product shaft, ordinary driver activation, real physical movement/cadence/EXIT, menu/capacity/route behavior, native PASS, Windows durability, playtest readiness or M1.2 acceptance.
- Must Not Be Treated As: Diagnostic recipe promotion, completed Batch A, durable movement grant, accepted claim transfer design, Task/major/milestone closure or new mandate.
- Not Yet Used As: Sigma acceptance request or actual transfer; remaining native and product gates determine that boundary.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [003-canonical-mobility-integration.task.trace.md](003-canonical-mobility-integration.task.trace.md)
  - Value: 5XgWcvtoT1VWHULBte3-7i14bNxitXdKdmBPaPcI8L8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: hHF1pvzT9P21GtnZDjXU5gmEJktjj5i2L5vzc18cPsQ