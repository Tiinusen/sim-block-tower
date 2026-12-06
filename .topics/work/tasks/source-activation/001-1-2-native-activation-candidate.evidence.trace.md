# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-05 19:39:16
  - Trace: [001-1-build-and-regression.task.trace.md](001-1-build-and-regression.task.trace.md)
  - Origin:
    - [relative](001-1-build-and-regression.task.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-05 21:28:19
  - Authors: Forge (ChatGPT)
  - Why: Retain actual local evidence and precise Windows execution dependency
  - Summary: Pinned ordinary mod candidate, JVM and launcher-control results
  - Status: ready/local

---

# Native activation candidate and bounded operator launcher

## Supported Claim Or Question

- Supported Claim Or Question: Can the prepared canonical sources be composed into a minimal ordinary mod candidate, with a reproducible native build/lifecycle launcher ready for the first real Windows run?
- Evidence Role: Candidate preparation and actual local JVM/runner results only. Native target compilation, packaging, Windows execution and Minecraft remain unverified.

## Provenance

- Known Source: Carrier 004-1 and the [initial activation Evidence](001-1-1-initial-source-activation.evidence.trace.md); existing frozen launcher metadata targets Minecraft 26.3 / NeoForge 26.3.0.103. Official dependency references used during preparation: https://maven.neoforged.net/releases/net/neoforged/neoforge/26.3.0.103/ and https://plugins.gradle.org/plugin/net.neoforged.moddev/2.0.149 . Actual target downloads and compilation not observed in the local environment.
- Preservation Basis: Exact [composition map](../../../../experiments/preserved/foundation-regression/activation-composition-map.json), [new JVM receipt](../../../../experiments/preserved/foundation-regression/evidence/active-foundation-composition-20261205.json) and [candidate receipt](../../../../experiments/preserved/foundation-regression/evidence/native-activation-candidate-20261205.json).
- Provenance Limits: Linux/OpenJDK21; JDK25 preflight failed. Gradle and real NeoForge dependency resolution/compilation not executed. Runner tests are synthetic control tests, not actual native results. No remote changes.

## Evidence Material

- minimal-composition
  - Material: [SimBlockTower.java](../../../../src/main/java/com/simblocktower/neoforge/SimBlockTower.java), [mod metadata](../../../../src/main/resources/META-INF/neoforge.mods.toml), [pinned build](../../../../build.gradle).
  - Material Kind: Candidate source and exact additive identity map.
  - Description: Two new production members only; original 116 Java classes and three resources remain byte-identical. Candidate registers scaffold, binds one save-scoped ordinary runtime on server start, pumps Post, detaches and stops with explicit error reporting, and uses deny-all ordinary mutation permission. No driver, room, lift, worksite, player carrier network or diagnostic profile installed. Client-only mixin remains side-scoped; actual dedicated/client loading not yet verified. Pinned Gradle 9.2.1 distribution SHA-256, ModDevGradle 2.0.149, NeoForge 26.3.0.103, JDK25 target. Candidate not claimed compilable until actual compiler result.
- regression-and-control
  - Material: [new JVM receipt](../../../../experiments/preserved/foundation-regression/evidence/active-foundation-composition-20261205.json) and [runner controls](../../../../scripts/activation_checks.py).
  - Material Kind: Actual independent Foundation regression and synthetic local verification logic controls.
  - Description: All 54 historical invocations passed again against the active Foundation tree, with negative dependency control passing. Seven additional runner controls passed locally: source membership, archive traversal, lifecycle failures, corrupt/truncated journal, restart/stale marker, dependency coverage/forbidden edges, failed command/timeout and ZIP evidence receipt (last control groups multiple assertions). Explicit JDK25 preflight failure exported a result ZIP; actual target build and native both NOT_RUN. No API doubles used for a native claim.
- operator-runner
  - Material: [launcher](../../../../scripts/native_activation.py), [VS Code tasks](../../../../.vscode/tasks.json), [README](../../../../README.md).
  - Material Kind: Prepared, locally control-tested execution candidate.
  - Description: Separate ordinary build and selected test; clean isolated project, actual dependency and JAR inspection, independent JVM and actual compiled Foundation gate, pinned toolchain, automatic dedicated two-boot smoke of the same new loopback world with journal boundary and persisted marker/readback checks. Step deadlines, failure termination and evidence export. Explicit EULA consent required; local scoped consent receipt can be discarded with dist. Windows termination, Gradle invocation, native installation, actual marker paths and client execution are unverified. Run only on a clean extracted source workspace; do not touch an existing save or user-global Minecraft installation. First real Windows run should use selected test; return one SBT-ACTIVATION-RESULT ZIP even on failure. Client check remains a separate requirement if needed, transport not activated.

## Preservation And Fidelity

- Preservation State: Candidate source, scripts, exact source maps and compact local receipts in Workspace. Disposable downloads/builds and synthetic-result archives excluded from carrier and Git.
- Fidelity Notes: Prior actual source and historical receipts preserved. Actual local PASS limited to JVM and control logic. Role/workflow changes are recorded by their own semantic Decisions rather than by this Evidence.
- Known Losses: No actual Windows process or target JAR; no real native journal or marker yet. Export cannot be guaranteed if Python cannot start, storage fails or process is externally killed. Target source/API, runtime side safety, actual build output and dependency identities await execution.

## Interpretation Limits

- Does Not Prove: Target build, native start/stop/restart, client runtime, actual Windows routing, product acceptance, transport correction or completed parent Tasks.
- Must Not Be Treated As: Actual native PASS, a final playable product, role transfer, new product rule, or remote mutation authorization.

- Not Yet Used As: A native build or lifecycle verification receipt; the Windows operator run has not occurred.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-build-and-regression.task.trace.md](001-1-build-and-regression.task.trace.md)
  - Value: -2r7KMOolC1cPN1WoCFZ77HqnivuE_BepccAa2gJKpU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 5Oy2epNf64TXCPp1PCpCqXk9QLBP71jZPCt4svfDFz0