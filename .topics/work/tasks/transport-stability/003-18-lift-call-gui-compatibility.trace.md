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
  - Created At: 2026-12-08 00:05:57
  - Authors: Forge (ChatGPT)
  - Why: Preserve exact Sigma return and bounded correction
  - Summary: Positive native compile failure and GUI API correction
  - Status: ready/local

---

# Returned positive mobility compile failure and bounded GUI API correction

## Supported Claim Or Question
- Supported Claim Or Question: What stopped Sigma's actual positive native test, and can the exact observed API mismatch and its corresponding observer mismatch be corrected without changing the positive behavior gates?
- Evidence Role: Fresh operator return audit and first discriminating correction; no new native success claim.

## Provenance
- Known Source: [Previous test handoff](003-17-1-forge-to-sigma-positive-mobility.handoff.trace.md), [preparation](003-17-positive-native-fixture-and-scenario.trace.md), [Task 003](003-canonical-mobility-integration.task.trace.md). Qualified incoming retained carrier with 18 `-1` suffixes, Workspace archive SHA-256 `c8aaf067bc6a1727740caa4897d3554fb49aad06af97a9a792e7f4e368853f79`; all 2831 members matched retained Workspace before edits. Sigma supplied `SBT-ACTIVATION-LATEST(2).zip`, SHA-256 `816e0f1c0dbfa8df1d5ecc0d43d6ef458aea40ae1ebe9f8cf7b121513e8c17fd`. One bounded operator execution result received; technical owner remains Forge.
- Preservation Basis: [Original returned receipt](003-18-verification/receipt.json), [actual Gradle build log](003-18-verification/gradle-build.log.txt), [return hashes](003-18-verification/returned-export-index.json), [source revision](../../../../scripts/source-revisions/lift-call-gui-compatibility.json), [verification index](003-18-verification/verification-index.json). All four raw export members retained byte-identical (log members stored with .log.txt names because existing export excludes .log); original attached ZIP remains external. All 148 production, 18 build and 10 observer input hashes matched exact predecessor, selected scenario and runner identity as expected. One production replacement, one test-observer replacement, 56 historical test sources unchanged.
- Provenance Limits: Exact native target failed before JAR creation and any client boot; no actual observer compilation, fixture installation, commissioning, menu, movement, grounded EXIT or restart. Locally JVM21; corrected source not compiled against pinned JDK25/NeoForge 26.3.0.103. No changes to product motion, permission or test oracle.

## Evidence Material
- returned-failure
  - Material: [Gradle version](003-18-verification/gradle-version.log.txt), [architecture compilation](003-18-verification/compile-native-architecture-gate.log.txt), [actual build log](003-18-verification/gradle-build.log.txt), [receipt](003-18-verification/receipt.json).
  - Material Kind: Actual target failure, exact matched input identity.
  - Description: Run 20261207T235830Z-1c5f38a0, JDK25.0.5.8, Gradle9.2.1, Minecraft26.3, NeoForge26.3.0.103. Architecture-gate compilation and Gradle version stages exit0, Minecraft artifacts loaded/reused, compileJava fails at LiftCallScreen.java line19 Minecraft.setScreen(LiftCallScreen), one reported compiler error; gradle-build exit1. Receipt BLOCKED_OR_FAILED; build/native/client NOT_RUN fields mean no qualified build or native/client result, not no build attempt. Positive fixture and subsequent stages never entered. Earlier 136-member native pass not current pass. Operator correctly returned fresh failure without retry; bounded execution completed.
- correction
  - Material: [Product diff](003-18-verification/canonical-source-revision.diff), [observer diff](003-18-verification/observer-revision.diff), [NeoForge 26.2 migration primer](https://github.com/neoforged/.github/blob/main/primers/26.2/index.md), [26.3 GUI API reference](https://aldak0.ru/javadoc/26.3.x/net/minecraft/client/gui/Gui.html).
  - Material Kind: Narrow API compatibility correction grounded in actual compiler and public migration reference; not exact pinned recompile.
  - Description: Minecraft screen ownership moved to Gui; use mc.gui.setScreen in ordinary LiftCallScreen, mc.gui.screen() in actual test observer instead of removed mc.screen. The second issue is source-review prevention, not a compiler-observed observer error. Public 26.3 nearby API docs also support mouseClicked and useItemOn shapes; not proof of pinned .103 observer compilation. No other speculative API edits; no changed behavior criteria or fixture. Production map 148 members `914138d01b3d7016ec019d2e23cc5f8505da5b0e9ff501e9ff46e809c1358f14` after correction. Local activation suite 71/71; previous Foundation 54 and focused 436 inherited on unchanged Foundation source and test inputs, not rerun here. Native compile is still first target gate.
- next-disposition
  - Material: [Task 003](003-canonical-mobility-integration.task.trace.md), [test preparation](003-17-positive-native-fixture-and-scenario.trace.md), [estimate/stop controls](../../../specification/engineering/001-2-1-1-progress-stop-and-estimate-control.decision.trace.md).
  - Material Kind: Bounded correction/retry disposition.
  - Description: One actual target attempt blocked by a narrow API mismatch; not an unsuccessful movement experiment. One correction with concrete compiler and adjacent public API evidence. A single next V invocation is justified because no local exact native compilation exists; retain positive-mobility selection and automatic gating, all movement and rejoin discriminators, no manual debugging or independent empty run. Further failure requires review of actual cause; do not mechanically repeat or weaken criteria. No reliable calendar or turn countdown until native positive evidence and legitimate player-led producer, previous estimate not reduced by this correction. No new milestone or Task acceptance, no remote mutation.

## Preservation And Fidelity
- Preservation State: Exact original return members and hashes, narrow source diffs, local activation result preserved in Task-linked evidence.
- Fidelity Notes: Distinguish observed product compiler failure from inferred observer mismatch. Adjacent docs and host controls are not target compile proof. Existing behavior and test gates preserved.
- Known Losses: No corrected native compile, observer run, actual positive world or movement evidence; no original ZIP duplication or generated JAR.

## Interpretation Limits
- Does Not Prove: Native PASS, commissioning, player/NPC mobility, cadence, grounded exit, rejoin, ordinary player-led construction or acceptance.
- Must Not Be Treated As: Playtest, successful correction on target, Task closure, or authority transfer.
- Not Yet Used As: A positive native result or acceptance.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [003-canonical-mobility-integration.task.trace.md](003-canonical-mobility-integration.task.trace.md)
  - Value: 5XgWcvtoT1VWHULBte3-7i14bNxitXdKdmBPaPcI8L8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: Ky4fu8Ka7q_8s7B2Q5vLvZhff3K5WxTgvcd8qRwx4H0