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
  - Created At: 2026-12-05 20:40:12
  - Authors: Forge (ChatGPT)
  - Why: Preserve actual local activation results and separate remaining target dependency gate
  - Summary: Initial canonical source transfer and active Foundation regression; native target blocked
  - Status: ready/local

---

# Initial source activation and Foundation regression

## Supported Claim Or Question

- Supported Claim Or Question: Can the canonical main/test source tree be established from the frozen source and independently compile and pass the historical Foundation verification list before the actual target build?
- Evidence Role: Actual partial source activation and local JVM execution receipt; explicitly not a native build or completion of the parent Task.

## Provenance

- Known Source: Received pointerless sim-block-tower carrier 004, exact qualified Workspace snapshot SHA-256 `24f02bba1bb1f86c479f03c9ecffa24e824176922f856a119eb2efee48e600b4`; exact frozen source manifest, original test runner and Foundation replay receipt.
- Preservation Basis: Immutable 329-member restoration, machine-readable relocation and byte-change map, actual clean compiler and 54 individual invocation receipts, negative-control result and preserved-witness check output.
- Provenance Limits: Forge local Linux/OpenJDK 21.0.12.1; no actual JDK25, Gradle or NeoForge compile, no independent or native verification, no remote mutation.

## Evidence Material

- source-transfer
  - Material: [Frozen source manifest](../../../../experiments/preserved/frozen-baseline/source-manifest.json) and [activation source map](../../../../experiments/preserved/foundation-regression/activation-source-map.json).
  - Material Kind: Exact source membership and SHA-256 mapping.
  - Description: All 329 restored members and 328 original checksum entries verified. 94 Foundation Java, 22 adapter Java and three adapter production resources copied byte-identically to canonical src/main; 56 Foundation test Java copied to src/test, 54 unchanged and two test tools changed. ArchitectureGate now takes explicit active source and clean Foundation class roots, still applies the full original layer DAG and rejects every non-Java/non-Foundation dependency. SourceMetrics takes explicit Foundation root and preserves original ceiling. Compatibility fixtures are reconstructed only under dist/test from the frozen manifest. No product algorithm, adapter, resource or rule changed. Probe Java and API doubles are outside main.
- active-jvm-regression
  - Material: [Actual activation regression receipt](../../../../experiments/preserved/foundation-regression/evidence/active-foundation-activation-20261205.json), [active runner](../../../../scripts/run_active_foundation.py).
  - Material Kind: Actual clean independent javac and JVM invocation results, scoped negative control and witness checks.
  - Description: `make test-active-foundation` compiled 94 Foundation sources from an empty classpath with `javac --release 21 -encoding UTF-8 -proc:none` and separately compiled 56 test sources against only those clean classes. All 54 historical invocations exited 0 in original order without retry. ArchitectureGate checked 94/94 sources and 10016 dependency rows, same original layer edges. Negative control in disposable copied source introduced a compiled SimulationManifest to ArchitectureGate test dependency; rejected with the expected external/test dependency assertion. SourceMetrics retained 94 files and the original review ceiling. `make test EXPERIMENT=preserved-witnesses` exited 0, retaining expected zi mismatch and K3 extra uncorrelated identity as historical limits. Default `make test` unchanged. The new runner is baseline-bound by design, not a future unrestricted native regression entry.
- target-blocker
  - Material: Actual environment observations and receipt native block; both historical launcher gradle.properties target Minecraft 26.3 and NeoForge 26.3.0.103.
  - Material Kind: Local toolchain and dependency resolution negative observations.
  - Description: JDK21 only, no Gradle executable/cache. Requests to maven.neoforged.net and services.gradle.org failed DNS resolution. Reviewed openBound, WorldSaveMarker, stop/post, PlayerCarrierNetwork, NativeScaffoldBlock and client-only mixin boundary. Native lifecycle entry and pinned real build intentionally deferred instead of promoting a fixture permit, mutable MDK template, API double or unverified client/server composition. Deny-all ordinary mutation remains the planned initial smoke policy, not implemented. `make build` and VS Code still fail explicitly rather than claiming success. No jar, actual adapter dependency compilation, metadata/mixin inspection, native smoke or Windows build routing verified. Next iteration needs exact target toolchain/dependencies and minimal owner-scoped lifecycle composition followed by clean actual target build, complete adapter/composition dependency membership and jar inspection. Transport correction remains outside this Task.

## Preservation And Fidelity

- Preservation State: Exact source map, active-source/test files, original preserved source and machine-readable execution receipt in the same complete local Workspace.
- Fidelity Notes: Original frozen bytes untouched; only two tests adapted for the boundary and new test invocation added. README and VS Code build label clarify partial activation. Commands and captured stdout/stderr/exit results retained. Generated classes, restored working sources, and temporary files remain disposable dist output, not carried as sources.
- Known Losses: No retained JVM class binaries; native dependency resolution beyond DNS and actual target API/classloading not observed. Historical witness checks are not new native replay. Separate adapter compiled checks and other native fitness controls remain open.

## Interpretation Limits

- Does Not Prove: Actual NeoForge target buildability, real lifecycle binding, jar contents, native start/stop/restart, Windows routing, transport stability or M1.2 acceptance.
- Must Not Be Treated As: Parent or child Task closure, human acceptance, new normative product direction, transport bug correction or authorization to mutate a remote repository.

- Not Yet Used As: A native build or lifecycle smoke candidate; source activation remains open pending actual target qualification.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-build-and-regression.task.trace.md](001-1-build-and-regression.task.trace.md)
  - Value: -2r7KMOolC1cPN1WoCFZ77HqnivuE_BepccAa2gJKpU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 4D_jycVyi97q6cssxmtHWgyAe5xOH-DTowztoRtk2cI