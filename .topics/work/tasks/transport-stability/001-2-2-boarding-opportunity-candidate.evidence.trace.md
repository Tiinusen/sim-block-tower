# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-05 20:01:41
  - Trace: [001-2-causal-correction-and-regression.task.trace.md](001-2-causal-correction-and-regression.task.trace.md)
  - Origin:
    - [relative](001-2-causal-correction-and-regression.task.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 16:06:11
  - Authors: Forge (ChatGPT)
  - Why: Preserve actual source-bound candidate results before canonical landing
  - Summary: Disposable boarding-opportunity candidate reverses causal negative
  - Status: ready/local

---

# Disposable boarding-opportunity candidate — causal counterexample reversed

## Supported Claim Or Question

- Supported Claim Or Question: Can the existing Fleet own a finite physical-runtime boarding budget that is not consumed by journal-fenced ordinary Posts, while preserving all original capacity and physical-proof oracles?
- Evidence Role: Actual local experimental candidate and affected regressions; pre-landing evidence, not a canonical change, native result, or product acceptance.

## Provenance

- Known Source: [Correction Task](001-2-causal-correction-and-regression.task.trace.md), [controlled local negative](001-1-2-controlled-journal-delay.evidence.trace.md), [actual native v11 negative](001-1-2-1-1-1-1-sigma-native-mobility-return.evidence.trace.md), [actual native v12 partial scope](001-1-2-1-1-1-1-1-1-1-1-sigma-v12-return.evidence.trace.md), [movement design Task](001-2-1-movement-and-handoff-design.task.trace.md), exact LiftFleet, LiftStepper, SimulationRoot, NativeLiftAccess, JournalEngine, AsyncCommandLane, and the historical ZK capacity harness.
- Preservation Basis: [Reproduction and timing semantics](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/README.md), [candidate recipe](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/candidate.json), [model runner](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/run.py), [affected verifier](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/verify_affected.py), [actual comparison receipt](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/evidence/comparison.json). Same carried project; local isolated working copy, no remote mutation.
- Provenance Limits: Linux OpenJDK21; exact 116 active ZK main bytes at input, four declared replacements in the disposable stage, no native JDK25 compilation. The supplied SBT-ACTIVATION-LATEST(7).zip is SHA-256 d4179d78fba7aac2cbe6943cc4c35d61585a5339abd99dfd27e5c399438c6010, byte-identical to prior qualified v12 return, and all 153 distinct recorded inputs match the carried sources. Do not count as another run. Native v12 transport still ends at Creative flight precondition; scaffold and player scenario remain open.

## Evidence Material

- candidate-policy
  - Material: [Candidate recipe](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/candidate.json); [clock domains](../../../specification/architecture/001-7-clock-domains.decision.trace.md), [recovery](../../../specification/architecture/001-13-ordinary-recovery.decision.trace.md), [passenger custody](../../../specification/transport/001-3-passenger-custody.decision.trace.md), [collective dispatch](../../../specification/transport/001-4-collective-dispatch.decision.trace.md).
  - Material Kind: Four exact hash-bound experimental source deltas, no production edit.
  - Description: Alternative to a blanket calendar timeout increase, global time freeze or removing the safety fence: count one journal-unfenced ordinary runtime Post before the lane pump via existing SimulationRoot guarded ordinal; no catch-up/jump/ACK credits, no per-Post scan. LiftFleet starts the session-local budget when ALIGHT commits to BOARD, same-phase ticket revisions do not restart it, phase exit removes it. Offer eligibility, Stepper close/return and native NPC/player target choice all use the same Fleet predicate. Preserve calendar due field as existing scheduling landmark; travel due unchanged. Keep configured boardingWindowTicks as number of available ordinary Posts, not real seconds or actual body progress. Physical blockage or unavailable body can still consume an unfenced Post; no virtual movement, proof bypass or new durable schema. Recovered BOARD lacks a fresh grant and expires conservatively; existing Stepper considers actual board proof first, otherwise safe return only. Direct non-runtime logical calls retain old calendar behavior. This is a candidate choice, not a general policy for offscreen, unloaded or time-skip behavior. Final native/recovery semantic compatibility needs review before canonical landing.
- same-counterexample
  - Material: [Actual run receipt](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/evidence/receipt.json), [actual decoded comparisons](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/evidence/comparison.json).
  - Material Kind: Actual positive control and intervention against staged candidate.
  - Description: Verified the original ZK API double pool (248 exact sources); unchanged historical composition and independent journal acceptance oracles, same two-Post armed client ACK delay and 120-Post disk-worker hold trigger. All three compilation subprocesses exit0. Control and held composition both exit0 with 21 originals, 21 distinct arrivals and 1 overflow; both independent journal oracles exit0, 531 frames, 26 groups, original obstruction recovery, 263/263 wire frames/ACKs. Original local held witness had 14 first physical riders and native held witness 15. New hold begins Post787 and releases907, no failsafe, order13 120 gate samples/118 pending/one exact pose. New held BOARD seq181 calendar673 due1073, original order13 RIDING seq291 calendar1100, 27 units after former deadline; first MOVING seq296 calendar1100, 21 original rider events and actual carrier step. Control BOARD calendar675 due1075, order13 RIDING calendar978. Both raw journals frame digest/sequence independently decoded. This establishes that the same sufficient mechanism is corrected in this model; does not establish historical exact cause or repeated stochastic reliability/native candidate behavior.
- affected
  - Material: [Clean affected receipt](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/evidence/affected-receipt.json), [LiftFleet compatibility rerun](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/evidence/lift-fleet-compatibility-rerun.json), [new focused test extension](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/opportunity-window-test.java.inc).
  - Material Kind: Actual current-source Foundation verification, independently compiled from 94 staged production Foundation Java files and 56 exact current tests, distinct classpaths.
  - Description: LiftFleetSuite passes 18448 checks/12 groups including 735 seeded passengers, low/opposite demand, original FIFO, faults, mixed custody and old compatibility checkpoint; LiftAutomationSuite passes, TransportRecoverySuite passes, DriverRecoverySuite passes, CheckpointRetentionSuite passes; ArchitectureGate and SourceMetrics pass. New test-only extension uses real Fleet and original fixture harness (113 checks): calendar catch-up and 120 fenced Posts do not expire, 19 available Posts still open, 20th expires across ticket revision, no proof cannot close, safe return keeps old order and boarded ticket, low demand closes immediately, old checkpoint BOARD no new credit and original offer safely returned. Existing non-runtime recovery/cancel regressions pass; actual native loaded restart and route-change during runtime expiry, first-Post timing, per-car multi-car fairness and M2 unavailable chunks remain separate tests/review. No full 54-invocation regression, no new architecture negative injection.
- verification-corrections
  - Material: [Initial wrong classpath receipt](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/evidence/affected-initial-receipt.json), [argument file failure](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/evidence/affected-argfile-failure-receipt.json), [comparison](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/evidence/comparison.json).
  - Material Kind: Actual setup failures and bounded corrective execution.
  - Description: Initial historical model core also contained frozen test classes; it cannot qualify current active Foundation. Clean verification separated current tests, first corrected setup failed literal argument-file newlines; retained both failures. Corrected clean compile and test runs passed all but LiftFleetSuite, which lacked historical compatibility binary in the staged fixture. Restored exact 74 compatibility members via frozen source manifest and reran only that suite against unchanged clean classes, PASS. Final reusable affected verifier includes exact fixture staging and is not yet rerun end-to-end from a new output directory. No failure hidden, no original oracle weakened.
- disposition
  - Material: [Causal correction Task](001-2-causal-correction-and-regression.task.trace.md), [movement design Task](001-2-1-movement-and-handoff-design.task.trace.md), [progress control](../../../specification/engineering/001-2-1-1-progress-stop-and-estimate-control.decision.trace.md).
  - Material Kind: Technical candidate disposition.
  - Description: One focused implementation-and-check iteration after v12 completed; meaningful progress against original negative, original 1–3 transport estimate exceeded by already recorded diagnostic/native preparation. Remaining provisional 1–2 local focused iterations for timing/recovery semantic review, candidate-specific active identity/landing and exact candidate native profile preparation; target execution separate. Stop and explicitly re-estimate if new owner boundary or model/native mismatch appears. Previous actual native v11/v12 observations and strict Windows offline durability blocker remain; do not rerun them as if new. Do not activate unqualified candidate or revise frozen migration identities. Canonical source and all 2376 prior workspace files unchanged. No Sigma action now. Next narrow landing prerequisite is the candidate-specific identity gate separating immutable migration proof from active changed source, with explicit loaded/unloaded/recovered boarding policy; only after those are qualified consider a new native A/B with deterministic test-owned player preconditions. Speed, load-sensitive carrier cadence and safe corridor release are independent design/implementation slices; no blanket speed tuning or changed acceptance here.

## Preservation And Fidelity

- Preservation State: Exact candidate recipe and inputs, actual per-stage exits, focused test source, independent decoded journal facts and relevant terminal output retained. Full new disposable generated journals/logs not carried, hashes retained; original historical negative and actual target Evidence retained unchanged.
- Fidelity Notes: Two actual capacity arms and actual independent journal audits; one actual intervention, not repeat-rate estimate. Model core contains historical test classes by design, distinct clean Foundation verification qualified separately. Fresh runtime Posts count potential opportunity rather than successful movement; no native TPS claim.
- Known Losses: No full new raw model archive or compiled outputs, no current native candidate execution, no full strict Windows Foundation, no new player/scaffold native observation, no physical cadence or egress correction.

## Interpretation Limits

- Does Not Prove: Canonical production correction landed, actual Minecraft candidate success, deterministic old-cause attribution, full offscreen/reconnect parity, multi-player exchange, shared access, Windows durability or M1.2 acceptance.
- Must Not Be Treated As: Permission to weaken the durable fence or original acceptance, change global calendar, or infer a new mandatory full cabin departure rule.
- Not Yet Used As: Authority for changed product build/test identities or target acceptance.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-causal-correction-and-regression.task.trace.md](001-2-causal-correction-and-regression.task.trace.md)
  - Value: WHm5-Qegj5T0NzWhc9P0YJLtcEGfjD8o4a4FUWcS7EA

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: CWUlxxT22jqLfydpQMOXqviyB3-72ho6g6H22zuPZEU