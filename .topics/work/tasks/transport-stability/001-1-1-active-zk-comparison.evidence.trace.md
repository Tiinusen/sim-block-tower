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
  - Created At: 2026-12-06 12:57:56
  - Authors: Forge (ChatGPT)
  - Why: Establish a source-bound comparison and one discriminating next test
  - Summary: First active-source ZK comparison
  - Status: ready/local

---

# First active-source ZK comparison: offered passenger progress versus deadline

## Supported Claim Or Question

- Supported Claim Or Question: Does the original ZK local scenario execute against the exact currently active source, and what differs at order13 between the retained failure and the new run?
- Evidence Role: First bounded local transport diagnostic iteration; baseline comparison and one new positive observation, not causal closure.

## Provenance

- Known Source: [ZK evidence](../../verification-of-historical-evidence/001-4-zk-local-candidates.evidence.trace.md), [original failure observations](../../../../experiments/capacity-and-shared-support/evidence/migration-zk-local-replay/observations.json), [failed journal](../../../../experiments/capacity-and-shared-support/evidence/migration-zk-local-replay/failed-capacity.journal), [failed trace](../../../../experiments/capacity-and-shared-support/evidence/migration-zk-local-replay/failed-capacity.tsv), [exact local runner](../../../../experiments/preserved/adapter-model-fixtures/run_zk_models.py), [fixture input manifest](../../../../experiments/preserved/adapter-model-fixtures/zk-java-inputs.json), actual current canonical source and [local baseline](../source-activation/001-1-3-local-foundation-baseline.evidence.trace.md).
- Preservation Basis: [Structured run and comparison receipt](001-1-1-active-zk-replay.json) retains all 116 active-source mappings, original input/fixture/runner hashes, exit 0, selected exact stdout lines, raw artifact identities and target event sequences from both fully frame-validated journals. Original negative remains intact.
- Provenance Limits: Local API model JDK21 only, new full log/journals remain disposable; selected exact output and decoded target observations are retained. Historical frozen reference already ran and is retained; not a new independent frozen-only run, since all 116 selected main bytes matched exactly. No native observation, no instrumentation change, no retry for PASS.

## Evidence Material

- exact-active-replay
  - Material: [Run receipt](001-1-1-active-zk-replay.json)
  - Material Kind: Actual model execution using unchanged historical oracle.
  - Description: Verified each deferred-main input path against the 116 exact original hashes/lengths; canonical Foundation paths direct and adapter paths mapped by stripping historical adapter/ prefix. Staged disposable legacy layout under dist/test/active-zk-inputs (not a second production tree); ran existing run_zk_models.py --main-source-root <staged> --output <fresh dist/test/zk-active-replay> with /usr/bin/python3 -B, one execution. Current Makefile uses test-historical for historical runner, not the old `make test EXPERIMENT=zk-models` command. Exact 248-stub source pool fidelity pass; both shared-floor and capacity composition ran. Shared floor 417 checks/10 writes; capacity 182 steps, 742 writes, 21 riders, one overflow, 21 arrivals/original bodies/distinct landings, 26 groups, 263/263 wire frames/ACKs, zero door-lip collisions, original resumed operation and no other pending operations. Both independent journal audits PASS. Existing positive-only runner output labels native NOT_RUN. Do not equate this new PASS with reliability or repeat solely to obtain more positives.
- target-comparison
  - Material: Receipt target sequences, movement stdout and retained failed raw journal.
  - Material Kind: Read-only frame and event comparison.
  - Description: Both journals validated magic/version, lengths, SHA256 frame digest and uninterrupted transaction sequence (old 320, new 531). Person 00005342-544d-3132-0000-00000000006f retains order13 in both. Old: BOARD seq181 calendar697 due1097; OFFERED seq182; cursor exceeds due at seq290; documented RETURN GUIDED_DOOR Post1114; WAITING seq312 calendar1180; CLOSING seq313; MOVING seq317, first carrier step excludes target and has 20. New: BOARD seq181 calendar693 due1093; OFFERED seq182; BOARD WALKING Post813, ALIGNING975, APPROACH_CONFIRMED980, GUIDED_DOOR981; RIDING seq291 calendar1012 (81 units before due); CLOSING seq292 and MOVING seq296, first observed carrier step includes target; EXIT seq480. Both offer windows 400 calendar units. In old failure, pre-RETURN motion/eligibility history is not retained and exact cursor at first RETURN cannot be reconstructed from available logs. Do not compare calendar cursor numerically with Post as if identical.
- source-bound-next-falsifier
  - Material: [LiftStepper](../../../../src/main/java/com/simblocktower/foundation/lift/LiftStepper.java), [NativeLiftAccess](../../../../src/main/java/com/simblocktower/neoforge/NativeLiftAccess.java), [clock domains](../../../specification/architecture/001-7-clock-domains.decision.trace.md), [test discipline](../../../specification/verification/001-1-test-discipline.decision.trace.md).
  - Material Kind: Exact source review of the next diagnostic seam.
  - Description: NativeLiftAccess.target returns no target if already deep and route unchanged; otherwise a changed route or cursor>=due selects safe RETURN when the origin is available; leading offered player may hold shared NPC paths. LiftStepper first tries actual BOARD batch/individual evidence, then at deadline tries only verified RETURN; close after offers settle or deadline with no outstanding offers. Current comparison establishes expiry/return as the observed difference, not whether physical path, leading-player barrier, seat selection, processing/ACK cadence, actual blocked movement or model behavior caused the missed window. No basis to change the deadline or manufacture full occupancy. Next one bounded local diagnostic iteration: add test-only passive capture of actual target choice, body position/deep readiness, player gate, physical path/progress, calendar cursor/due, Post and lane/ACK/sweep opportunities for order13 and a comparable rider; use existing overlay and actual code on a disposable compilation, one unmodified-schedule control and one deliberate discriminating scheduling/delay variation selected from actual harness. Preserve results including any failing setup; if the mechanism remains unresolved, stop and re-estimate rather than repeated random replay. No production mutation or operator required in this iteration.
- progress
  - Material: [Transport Task](001-transport-stability.task.trace.md), [correction child](001-2-causal-correction-and-regression.task.trace.md), [stop controls](../../../specification/engineering/001-2-1-1-progress-stop-and-estimate-control.decision.trace.md).
  - Material Kind: Actual iteration and remaining scope disposition.
  - Description: Transport consumed 1 of initial aggregate 1–3 local iterations; exact source and current comparison achieved, root-cause and deterministic negative control not yet achieved. Next diagnostic one bounded iteration, correction remains blocked; if proven mechanism requires additional scope, report changed estimate and prerequisite rather than pretend one remaining correction iteration is sufficient. Independent local diagnostic scoped by fresh JVM baseline and isolated Windows blocker; full strict gate open. Overall post-roadmap progress: 2 actual work turns after stop-control start including the earlier one; durability 2/2 diagnostic iterations done, transport 1/3 aggregate maximum consumed; do not count tool calls as turns. No native test requested.

## Preservation And Fidelity

- Preservation State: Original negative raw journal and trace unmodified; new structured receipt, all selected output and mapping retained. No canonical production/test/launch files changed.
- Fidelity Notes: Good/bad journal events decoded independently from exact bytes; sequence/cursor/physical Post are distinct. One current PASS does not erase original failure.
- Known Losses: Full new positive journal and full verbose log not transported; old per-offer pre-return path evidence unavailable. No native physical proof.

## Interpretation Limits

- Does Not Prove: A causal production defect, deterministic reproduction, fixed capacity, reliable all-runs occupancy, actual Minecraft timing.
- Must Not Be Treated As: authorization to correct code, a new oracle or a reason to require full departures with lower demand.
- Not Yet Used As: closure of transport diagnosis or M1.2.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-boarding-expiry-diagnosis.task.trace.md](001-1-boarding-expiry-diagnosis.task.trace.md)
  - Value: Kt-gOvi8DGE2rX-2tu1Gkx6_04TLNwasDgLeJvmgpyU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: E-axV1neabn46KhbsDFSZnNL5Km4TKFTLVABIronr_Y