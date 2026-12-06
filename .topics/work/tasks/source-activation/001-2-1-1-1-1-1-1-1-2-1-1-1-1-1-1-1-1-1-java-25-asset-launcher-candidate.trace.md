# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 03:24:29
  - Trace: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-resolve-asset-launcher-toolchain.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-resolve-asset-launcher-toolchain.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-resolve-asset-launcher-toolchain.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 03:27:48
  - Authors: Forge (ChatGPT)
  - Why: Record exact corrected candidate and actual local checks before handoff
  - Summary: Targeted asset toolchain binding and Gradle falsification controls
  - Status: ready/local

---

# Java 25 asset launcher candidate

## Supported Claim Or Question

- Supported Claim Or Question: Can the next scoped native runner avoid the demonstrated `downloadAssets` mismatch by explicitly using the existing project toolchain?
- Evidence Role: Forge local source inspection, bounded correction and verification; native client execution remains outstanding.

## Provenance

- Known Source: [Actual v6 Windows result](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-sigma-v6-native-attempt.trace.md), [owning Task](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-resolve-asset-launcher-toolchain.trace.md), [retained START recipe](../../../../experiments/preserved/native-launcher-recipes/source/adapter/launcher-k3/00-START-K3-WINDOWS.bat), its `PREPARE-K3-MDK.ps1`, previous qualified operator Process and build/cache decisions. Exact received run identities matched before editing.
- Preservation Basis: Consulted actual upstream source at `neoforged/ModDevGradle@4d1d35e6d486baad9d92c81c5a1001c69d02f5ec`: [NeoFormRuntimeTask](https://github.com/neoforged/ModDevGradle/blob/4d1d35e6d486baad9d92c81c5a1001c69d02f5ec/src/main/java/net/neoforged/nfrtgradle/NeoFormRuntimeTask.java) declares `Property<String> javaExecutable` with Java 21 default; [DownloadAssets](https://github.com/neoforged/ModDevGradle/blob/4d1d35e6d486baad9d92c81c5a1001c69d02f5ec/src/main/java/net/neoforged/nfrtgradle/DownloadAssets.java) extends it. Read current upstream ModDevArtifactsWorkflow (blob `40b1723d3d350dff9eba06c0c057ca79864859ae`) which overrides the launcher for artifact creation when target Java >21 but not for asset preparation. Current 26.3 MDK settings (blob `7a488e36b12df617bde77356b63ed29c65977533`) enable Foojay resolver, unlike our locked settings. This explains a plausible prior difference, not proof of the exact old MDK version or cache. Version ref `2.0.149` did not resolve in GitHub; upstream source contract corroborates the exact v6 log, but is not independently established as the exact released binary.
- Provenance Limits: Linux/JDK21 local host only. No local JDK25, actual MDG plugin binary or Minecraft launch. Historical reserve archives not reopened.

## Evidence Material

- correction
  - Material: [observer build](../../../../scripts/native-client/build.gradle), [runner](../../../../scripts/native_activation.py), [VS Code tasks](../../../../.vscode/tasks.json), [README](../../../../README.md)
  - Material Kind: candidate source
  - Description: v7 binds `DownloadAssets.javaExecutable` through the observer's project Java toolchain provider, already version 25; logs actual selected executable. No second JDK installation or auto-provisioning introduced, no version changes, no change to product or observer Java sources. Cache/cleanup policy, native architecture gate, strict Build and two-boot oracle unchanged. Updated runner and expected task identity. Observer build SHA-256 `1dcd3fa1269ee233778add81df1e644ac4d34fbf1a65c21ad81caa982b0434a3`, runner `e3d04d794ec71a2838018c96864f95ef02055f9c41f4bae9f102ce9094293dd7`, VS Code tasks `89fa76ba595645f4a785c2a2d50ce238894448a81039f501d02d7fcb36a13362`, README `57b25c557fa4dadcef09f086f75c8f8b1b3a0683853c664d0c42a216897a242e`.
- binding-control
  - Material: Actual Gradle 9.2.1 offline fixture; Sigma-supplied distribution SHA-256 `72f44c9f8ebcb1af43838f45ee5c4aa9c5444898b3468ab3f4af7b6076c5bc3f` verified.
  - Material Kind: local falsification control
  - Description: Positive fixture implements the observed lazy Property<String> contract with an unavailable Java 99 default and the same binding block, substituting a fixture task type and local Java 21 toolchain for the real plugin and Java 25. `downloadAssets` selected the existing JDK21 and passed (exit 0; BUILD SUCCESSFUL in 5s). Removing the override in the otherwise identical fixture caused `downloadAssets` to fail evaluating `javaExecutable` on absent Java99 (exit 1; BUILD FAILED in 4s). This verifies Gradle provider/override semantics, not the actual NeoForge binary or asset retrieval. Logs retained locally during verification; no fixture build output shipped.
- regression-and-preservation
  - Material: Existing runner control suite, `make verify-migration`, source identity and returned JAR audit.
  - Material Kind: executed local checks
  - Description: 30/30 runner controls PASS (1.342 s). Migration guard PASS before candidate Evidence: 194 self seals, 192 Parent relations, no cycles; historical source/variant/metadata/API double and frozen transfer checks PASS. 121/121 production files and all 6 non-build observer inputs unchanged versus actual returned receipt. Returned candidate JAR independently passed ZIP integrity, SHA-256 and 665-class count. Generated local dist removed before manufacture.

## Preservation And Fidelity

- Preservation State: No prior artifact overwritten, no raw evidence ZIP, large JAR or generated cache added. This candidate follows actual Sigma Evidence and a pre-authored Task.
- Fidelity Notes: Keep the existing retained cache; v6 proved within-run NeoForm reuse, not cross-run performance. A further native operator attempt is justified by a targeted toolchain correction after verified compilation, not a claim that the native gate passed.
- Known Losses: Actual MDG 2.0.149 Java25 launcher resolution, assets, game start, exact product load, world closure/restart and warm cross-run timings remain unobserved.

## Interpretation Limits

- Does Not Prove: actual native startup or full Windows Foundation PASS, transport correction or product acceptance.
- Must Not Be Treated As: a substitute for the real target toolchain or as closure of source activation.
- Not Yet Used As: final approval of the lifecycle gate.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-resolve-asset-launcher-toolchain.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-resolve-asset-launcher-toolchain.trace.md)
  - Value: KIxk2jZmSwuk0oV_WoIfdJxg5jQ7HNtGi5ZorP-CqJk

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: PQLjxr-cv_9Szo3Ciwvo3bjxn2Hj-kOjjW-q-E4md1I