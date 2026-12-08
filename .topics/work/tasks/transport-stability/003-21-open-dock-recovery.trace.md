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
  - Created At: 2026-12-08 01:45:44
  - Authors: Forge (ChatGPT)
  - Why: Preserve exact current product verification and distinguish native custody from local replay
  - Summary: Stationary open-dock recovery and bounded paired-player access
  - Status: ready/local

---

# Stationary open-dock recovery and bounded paired-player access

## Supported Claim Or Question
- Supported Claim Or Question: Can a stopped open-dock journey retain its original custody and recover through fresh evidence, and can two real-player tickets use disjoint registered STANDARD docking columns without creating a second Fleet or weakening physical authority?
- Evidence Role: Current exact source and local Foundation verification, actual predecessor journal read-only recovery discrimination, and improved failed-phase independent diagnostics. No current native compilation, two-client trip or rejoin PASS.

## Provenance
- Known Source: [Task 003](003-canonical-mobility-integration.task.trace.md), [prior actual return and bounded client correction](003-20-native-call-observer-and-return-audit.trace.md), [dependency-ordered gates](../../../specification/engineering/001-2-dependency-ordered-gates.decision.trace.md). Same Forge holder and continuing Sigma instruction. Qualified pointerless incoming Workspace carrier `sim-block-tower-007` with twenty-one `-1` suffixes; archive SHA-256 `fbed149ea729dbef001256310979d691306a0cf1a7c776cff15feb490abbb236`, 2998 members compared byte for byte before edits in isolated workspace. Core 0.63.0. No new operator action requested.
- Preservation Basis: [Original actual return journal](003-20-verification/returned-material/client-2/foundation-v1.journal), [prior independent return audit](003-20-verification/returned-audit.json), [current revision](../../../../scripts/source-revisions/open-dock-recovery.json), [product diff](003-21-verification/canonical-source-revision.diff), [diagnostic host diff](003-21-verification/diagnostic-host.diff), [verification index](003-21-verification/verification-index.json). Actual journal SHA-256 `d53d57bd153dfc3f1d411d604f13ae2d0a917dcfc491a4008fad08bfc4f96130` unchanged before/after replay. Production 150, three replacements and two additions, 145 predecessor members unchanged, all 56 historical test files unchanged. All replay work on disposable copies.
- Provenance Limits: Prior native evidence applies only to actual returned source. Current host has JDK21, current native source compilation and actual physical/ACK behavior NOT_RUN. Local proof fixtures deliberately supply synthetic physical observations; these are not actual native motion, a completed prior EXIT, or a legitimate product building run. No claim that the prior unfinished EXIT would never have completed without test shutdown.

## Evidence Material
- stationary-open-dock-recovery
  - Material: [OpenDockRecovery](../../../../src/main/java/com/simblocktower/foundation/OpenDockRecovery.java), [NativeLiftAccess](../../../../src/main/java/com/simblocktower/neoforge/NativeLiftAccess.java), [focused source](003-21-verification/OpenDockRecoveryCheck.java), [58 controls](003-21-verification/open-dock-recovery-check.txt), [initial fixture error](003-21-verification/initial-focused-fixture-failure.txt).
  - Material Kind: Exact actual predecessor journal replay, narrow source change, negative controls and explicit synthetic physical evidence ports.
  - Description: Prior actual seal 7307, stationary ALIGHT revision38, original player order3 RIDING, NPC already at onward node, no active/quarantined/fenced physical effects. Old native rejoin explicitly supported IDLE and BOARD, not ALIGHT. New read-only review recognizes BOARD and ALIGHT only; exact nearest original opening group verified, matching car/owner/command/geometry, exact closed-to-open leaves and unchanged supports, current revisions and baseline, no quarantine/active operation/fence; bounded 256 revision lookup with no fallback from nearer invalid receipt. Actual original opening revision37 six cells recovered on copy, with no logical arming or EXIT. Distinguish offered boarding, retained rider, departing rider, preserving original ticket identity and phase. Retained must be deep; departing session disarmed. Current native dock/cabin/door/support/body/dimensions/loaded scope/foreign overlap and original NPC identity, fresh per-player session observation and separate actual EXIT proof remain required. No fabricated completion, no save mutation of original or generalized MOVING/CLOSING/OPENING recovery. Test synthetic rejoin then distinct synthetic exit, refusal on absent/denied/offscreen/stale/foreign or malformed receipt, actual journal and subsequent BOARD/checkpoint controls. Initial harness omitted required parking identity in negative constructed Car; corrected harness only. Current native ALIGHT recovery remains untested and may wait for safe observed pose and fresh session; actual returned final pose was not grounded.
- bounded-paired-player-dock
  - Material: [PairedPlayerDock](../../../../src/main/java/com/simblocktower/foundation/lift/PairedPlayerDock.java), [LiftCallSelection](../../../../src/main/java/com/simblocktower/foundation/LiftCallSelection.java), [LiftFleet](../../../../src/main/java/com/simblocktower/foundation/lift/LiftFleet.java), [NativeLiftAccess](../../../../src/main/java/com/simblocktower/neoforge/NativeLiftAccess.java), [focused source](003-21-verification/PairedPlayerDockCheck.java), [133 controls](003-21-verification/paired-player-dock-check.txt).
  - Material Kind: Bounded reviewed geometry, exact logical admission/custody controls and native adapter source, not native two-client results.
  - Description: Previously one active player ticket per service. Two permitted only for registered room-bound STANDARD capacity two with exact station identities and both distinct registered through columns (across1/2, depth9..16, rear seats at9, through13..15, landing16) and at least two queue cells at each stop. All four orientations, reject missing/wrong capacity, stop/queue/through/egress, cross-column footprint, duplicate or wrong custody, third admission denied while browsing independent. Existing Fleet FIFO and ticket owner retained; no separate seat journal, no invented physical proof. Actual entering/retained column cannot be reassigned to cross the other player. Serial boarding of offers, separate rear seat and current full foot footprint, restricted threshold and exit path; independent same/different destination tickets, partial EXIT preserves second ticket, waiting third can enter after first releases. Sole player on supported column can take direct exit; fallback old generic landing path for legacy exterior pose, mixed NPC/player path unchanged. Existing body collision, loaded support and session ACK are still required. Other profiles and diagnostic path not broadened. Local tests use actual Foundation owners and journal replay, synthetic physical ports. Native paired movement and actual second connected client not established; no capacity or speed acceptance inferred.
- failure-independent-owner-audit
  - Material: [host scenario](../../../../scripts/native_scenarios/positive_mobility.py), [Java diagnostic](../../../../scripts/native-positive/fixture/PositiveMobilityAudit.java), [activation controls](003-21-verification/activation-checks.txt), [actual sealed return replay without poses](003-21-verification/actual-owner-diagnostic-no-poses.txt).
  - Material Kind: Independent host diagnostic path and real owner replay of existing sealed return, local negative controls.
  - Description: Previously owner replay was contingent on valid pose stream. Now only qualified exact boundary/prefix and captured journal required; optional NPC body comparison from unique actual journal identity, explicitly UNAVAILABLE if not supplied, missing NPC reported separately. Diagnostic replay may identify original open receipt and custody roles without inferring native proof. Actual journal replay with no pose-derived body argument confirms ALIGHT rev38, receipt rev37 six cells, EXITING order3, NPC active, no reconciliation, rejoin_authorized=false. No original mutation. Copy collision negative preserves unrelated existing file; invalid envelope cannot replay. Strict positive oracle, actual native pose and exit/shared/rejoin requirements unchanged. Additional activation test exercises missing pose, available/unavailable body, existing unrelated copy and unqualified boundary. No authorization from diagnostic output.
- final-local-qualification-and-disposition
  - Material: [Foundation](003-21-verification/foundation.txt), [receipt](003-21-verification/foundation-receipt.json), [activation](003-21-verification/activation-checks.txt), [verification index](003-21-verification/verification-index.json), [paired selection regression](003-21-verification/PairedLiftCallRegressionCheck.java), [paired occupied regression](003-21-verification/PairedOccupiedCallRegressionCheck.java), [dependency-ordered gates](../../../specification/engineering/001-2-dependency-ordered-gates.decision.trace.md).
  - Material Kind: Final exact-source local qualification and explicit scope decisions.
  - Description: Production map SHA-256 `3ac777d1efea22886c8197f6d1394db4ae385d6add5b899599811e4e2b845602`; Foundation54/54 incl negative architecture, activation75/75, new recovery58 and paired133, revised call43 and occupied34 (new copies replace explicit prior single-player limitation assertions; original evidence unchanged), rerun earlier commissioning36 + late shared18 + ACK30 + clearance33 =117 unchanged prior controls. Total 385 focused checks across these eight harnesses, not all prior focused controls rerun. Actual owner diagnostics separately run. Preliminary fixture mistake corrected and retained; no relaxed proof thresholds. M1.2 explicitly includes common mobility for multiple actual players and NPCs; full player-led Core and first build flow belong to M1.4, setup bypass removal M1.5, per existing gate order, not a new milestone assignment. A bounded starting fixture is allowed for M1.2 technical mobility tests, never a substitute for target results or normal Play product construction. Current ordinary B legitimate initial playtest scenario still open. No new operator test requested this checkpoint; the next useful native run must discriminate the earlier corrected observer/input, shared actual NPC/player custody, client clearance/cadence, actual EXIT, exact rejoin; two real clients require their own supported test arrangement and are not inferred from one-client tests. Actual world region/playerdata from prior failed test not included in returned evidence; copied journal review cannot restore actual native world. Same Forge responsibility; Task003 open, no transfer or acceptance and no remote mutation.

## Preservation And Fidelity
- Preservation State: Exact predecessor archive members retained, current source and host changes, prior actual sealed journal and final local receipts bound by hashes.
- Fidelity Notes: Prior actual ALIGHT journey remains unfinished in original bytes. Synthetic later proof is not native completion. Local source identity does not qualify native compilation. Revised focused tests explicitly distinguish the intentional admission change from unchanged historical tests.
- Known Losses: Current actual native compile, callback/ACK/clearance behavior, mixed ride, actual two-client capacity, ALIGHT physical rejoin, actual native third start and playable initial product world remain unverified. No guarantee that the current supported physical pose can be recovered in every interrupted world.

## Interpretation Limits
- Does Not Prove: Full automatic positive native PASS, actual shared movement, new current native compile, actual completed prior second EXIT, two-client trip, or legitimate first-world player-led construction.
- Must Not Be Treated As: Playtest, human acceptance, Task/milestone closure, authorization from owner replay, or new operator handoff.
- Not Yet Used As: A native rejoin receipt or completed current native trip; prior individually completed trips remain separate scoped evidence.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [003-canonical-mobility-integration.task.trace.md](003-canonical-mobility-integration.task.trace.md)
  - Value: 5XgWcvtoT1VWHULBte3-7i14bNxitXdKdmBPaPcI8L8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: Af9sIWRVQ1HgXPeAMKknpGwyPh4_sS9ggvVQe7LvcKo