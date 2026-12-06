# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.handoff.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/handoff/tiinex.handoff.v1.schema.md)
  - Created At: 2026-12-06 01:33:18
  - Trace: [001-2-1-1-1-1-1-1-1-forge-to-sigma-native-diagnostic.handoff.trace.md](001-2-1-1-1-1-1-1-1-forge-to-sigma-native-diagnostic.handoff.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-1-1-forge-to-sigma-native-diagnostic.handoff.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 02:46:44
  - Authors: Forge (ChatGPT)
  - Why: Preserve exact returned result under actual v3 Handoff
  - Summary: Sigma Windows v3: actual compile and classpath failure
  - Status: ready/local

---

# Sigma Windows v3: actual product compile and blocked classpath audit

## Supported Claim Or Question

- Supported Claim Or Question: Which exact candidate ran, what did the Windows execution establish, and where did time and failure occur?
- Evidence Role: Forge audit of Sigma-returned original execution receipt, logs, candidate JAR, distribution and screenshots; not a new Forge execution.

## Provenance

- Known Source: Sigma returned `SBT-ACTIVATION-RESULT-20261206T023038Z-f1224191.zip` SHA-256 `30308fcd53522b812becbbf0cd510717f6a428839a2a60874c731c61858adfd2`; Gradle archive SHA-256 `72f44c9f8ebcb1af43838f45ee5c4aa9c5444898b3468ab3f4af7b6076c5bc3f` (135535598 bytes), screenshot SHA-256 `a43fdf503f0b484f91d2b4a5d3fae40c75bb5bd9b92d46dd223a98c3165b91ec` and `6faced479b0f299ac40be3e5f57be8121c383a7c836355639ce54882e44c7744`. Sigma reports about 120 s Foundation and about 120 s build; earlier BAT experiments reached client in under one minute even when dependencies appeared uncached. Actual historical cold-cache equivalence not established.
- Preservation Basis: ZIP integrity tested and every 139 recorded input identity checked against the exact earlier v3 carrier (`b30c9e311f8265a674f4033ce66c9d17b523aef9193a9eb69ba9f0eef5a7f430`), 121 production + 11 build + 7 observer. Exact v3 runner `00f0e0ed5d25883a4c2824e663efdd73ac831a8001a02e18aef11678d89cc609` matches. Focused v4 carrier differs in runner and checks only among recorded inputs; no result proves v4 ran. Do not infer why previous executable was used.
- Provenance Limits: No Windows process or filesystem inspection by Forge. User-reported timing is approximate except Gradle/NeoForm log times. All new receipts describe v3, not the current v4 focused handoff.

## Evidence Material

- windows-foundation
  - Material: Foundation receipt and log, run `20261206T023038Z-f1224191`.
  - Material Kind: actual Windows regression result
  - Description: JDK25.0.5; two compilations passed; 52/54 invocations exit 0 including CheckpointRetentionSuite, ArchitectureGate, SourceMetrics; negative control true. Only HeadlessIntegrationSuite and HeadlessSaveSuite exit 1 with AccessDeniedException at WindowsFileSystemProvider.newFileChannel / HeadlessSave.forceDirectory / initialize. No relaxation of durability; strict Foundation remains open.
- build
  - Material: gradle-build.log, gradle-version.log, dependency-graph.txt and candidate.jar in original return.
  - Material Kind: actual target compile and artifact inspection
  - Description: Gradle 9.2.1, JDK25.0.5, NeoForge 26.3.0.103, ModDevGradle 2.0.149. BUILD SUCCESSFUL in 124s; compileJava, processResources, jar and activationClasspath exit 0. NeoForm createMinecraftArtifacts total 78.81s, including decompile 22.74s, patch 5.70s, applyNeoforgePatches 4.92s, transformSources 9.91s, recompile 7301 sources 27.43s and other 8.11s. Product JAR SHA-256 `41bb46c7498bec5b676629190a16c82453394de5029a7855c3f9c00189e7e601`; 117 top-level classes, 665 class files, 4 expected resources per producer inspection. Exact JAR bytes hash matches receipt. No full post-build dependency or native DAG audit, no client boot.
- audit-failure
  - Material: receipt.json error and eight previously verified compile artifacts.
  - Material Kind: actual failure boundary
  - Description: Classpath escape or non-jar input at Gradle cache error_prone_annotations-2.48.0.jar; original absolute path 275 characters. Earlier accepted entries 235–244 characters. Existing combined predicate checks regular file, .jar suffix and relative containment after resolve; length suggests Windows path handling but exact failed predicate not established. Gradle had succeeded; do not claim product compilation failed. Native and client NOT_RUN. Export succeeded.
- cache-and-recipe
  - Material: [historical START](../../../../experiments/preserved/native-launcher-recipes/source/adapter/launcher-k3/00-START-K3-WINDOWS.bat), [focused workflow](../../../specification/engineering/001-1-1-1-1-clean-and-focused-test.decision.trace.md), [native runner](../../../../scripts/native_activation.py).
  - Material Kind: source comparison
  - Description: Historical BAT checks candidate and JDK then reuses package-owned MDK and does not override GRADLE_USER_HOME; its one-session test does not replay Foundation. Both v3 and v4 allocate a fresh Gradle user home deeply under a per-run directory; v4 cleans dist. Full cache relocation outside dist requires explicit Sigma decision under the existing qualified decision.

## Preservation And Fidelity

- Preservation State: Compact decisive observations and exact original archive, Gradle and candidate identities retained; original bytes remain in chat transfer, not committed. All product/observer inputs match both v3 and current v4.
- Fidelity Notes: Prior actual Handoff is Parent; focused v4 execution remains unobserved, not silently reclassified. The JAR exists but no later oracle passed. Timing comparison with historical BAT remains an operator observation.
- Known Losses: Absolute local paths and complete raw logs not copied into repository. Failure predicate and native behavior remain unknown.

## Interpretation Limits

- Does Not Prove: actual cause of classpath rejection, native start/stop, warm-cache performance or Windows Foundation closure.
- Must Not Be Treated As: a successful full activation or acceptance, proof of a v4 run, or permission to change persistence rules.
- Not Yet Used As: closure of source activation or full Windows portability.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-1-1-1-1-1-1-1-forge-to-sigma-native-diagnostic.handoff.trace.md](001-2-1-1-1-1-1-1-1-forge-to-sigma-native-diagnostic.handoff.trace.md)
  - Value: mrWOhPbS9N1LJ6-FhHSiccG4p_Vf-W2mE7ckhNC36_Y

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: YrnCRCHqdFMozfns3OndEjlJqWh25F3A5JGdK4nvTT4