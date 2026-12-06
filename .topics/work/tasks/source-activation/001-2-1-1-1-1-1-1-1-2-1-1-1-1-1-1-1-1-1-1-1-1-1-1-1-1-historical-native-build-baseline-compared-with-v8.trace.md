# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 04:02:50
  - Trace: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-1-1-1-1-1-1-sigma-v8-attempt-several-incomplete-gradle-transforms.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-1-1-1-1-1-1-sigma-v8-attempt-several-incomplete-gradle-transforms.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-1-1-1-1-1-1-sigma-v8-attempt-several-incomplete-gradle-transforms.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 04:04:07
  - Authors: Forge (ChatGPT)
  - Why: Recover decisive earlier Windows build observations before redesign
  - Summary: Historical native build baseline compared with v8
  - Status: ready/local

---

# Historical native build baseline compared with v8

## Supported Claim Or Question

- Supported Claim Or Question: Did the earlier working BAT method use a different Java version, and which observed environmental differences matter for the current activation?
- Evidence Role: Forge source and raw-log archaeology motivated by Sigma's v8 return and explicit observation that the earlier workflow was fast and worked on the same host.

## Provenance

- Known Source: `part-8.zip` → `SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip` → `EVIDENS/I0.18zj-NATIVE-CAPACITY-PASS-original.zip` and `EVIDENS/K3r10d-PASS-original.zip`; exact original nested ZIPs read directly without broad extraction. Both raw-result ZIP CRC checks pass. Also read `EVIDENS/I0.18zj-NATIVE-CAPACITY-SOURCE.zip` and compared exact launcher members against the migrated recipes.
- Preservation Basis: Qualified current v8 package oriented and grounded; read the actual Forge Role, retained-cache Decision, operator-evidence Process and audit position, and [native lifecycle Evidence](../../verification-of-historical-evidence/001-16-native-test-lifecycle.evidence.trace.md). Read both preserved START scripts, MDK preparation script and Gradle properties; compared to v8 runner, root build/settings/properties and actual v8 receipt. The historical raw logs add new independently recovered facts to the previously condensed method Evidence.
- Provenance Limits: Original downloaded MDK archive bytes not located or independently read in this audit; its SHA-256 is recorded by the historical setup log. The historical asset helper's exact Java executable and source of provisioning are not shown by the inspected logs. No new historical or current Windows execution.

## Evidence Material

- historical transport run
  - Material: `I0.18zj-NATIVE-CAPACITY-PASS-original.zip`, SHA-256 `38390c6c57eaf626f332f7253fd1201fd8d606e830cc8528b9848a24c2e00eb9`
  - Material Kind: original actual Windows raw evidence, 2026-12-03
  - Description: `k3-java.log` SHA-256 `f645f7ab8cfd17d21777f3f7db884e5e175c3ab73668fb5c2873df877e1cc387`: OpenJDK Temurin 25.0.5+8 LTS. `k3-build.log` SHA-256 `a616c17028483c5a4f95212c5f8ccdc325241ac5d38ce692fa442742c2efb683`: Gradle 9.2.1, all expensive NeoForm steps REUSE, total NeoForm runtime 0.84s, BUILD SUCCESSFUL in 11s. `k3-client.log` SHA-256 `80ce224d5a1af72b9c67b9f38234ea1133cf0324241bc34061545d17bfd525c6`: downloadAssets, runClient, Java version 25 in game, BUILD SUCCESSFUL in 2m14s (includes client execution). Export `PASS_M12_SHARED_CAPACITY_SCOPED`, saved complete, exit 0; no full M1.2 acceptance.
- earlier K3 run
  - Material: `K3r10d-PASS-original.zip`, SHA-256 `d0f459658e96e6b74330fcaedce9caed23ce21c5fa097146e2af7566a6c3126b`
  - Material Kind: original actual Windows raw evidence, 2026-12-02
  - Description: Same exact `k3-java.log` bytes and JDK. `k3-build.log` SHA-256 `4f41036034999212e5157867bcc456edfe4666737d09e03550ccd218ac9dcfb4`: Gradle 9.2.1, REUSE, NeoForm runtime 0.87s, maintenance under normal user `.gradle/caches/neoformruntime`, BUILD SUCCESSFUL in 12s. `k3-client.log` SHA-256 `5100a67c46ed401e49e0732cefc5cc87c3753883f99bce5a667e497568e2f6a1`: downloadAssets, runClient, game Java 25, BUILD SUCCESSFUL in 1m52s (includes client execution). Export `PASS_K3_BOUNDARY_ENTITY_STORAGE_SCOPED`, saved complete, exit 0; residual synthetic closure, G-U0 not passed.
- historical source and MDK identity
  - Material: `I0.18zj-NATIVE-CAPACITY-SOURCE.zip`, SHA-256 `24722af75f1e9188d283e90ad7226e1155bb79addce458417a893ae3403caa54`; [migrated recipe manifest](../../../../experiments/preserved/native-launcher-recipes/source-manifest.json)
  - Material Kind: original source and preserved exact recipes
  - Description: Three exact members match migrated bytes: `00-START-K3-WINDOWS.bat` (transport) `5989730521fec8f54af0976016ebc4c83f9a05c8cce6d26f0dc01fa44688d579`; `PREPARE-K3-MDK.ps1` `fa879b92f729b23dcac14226e477ae48264cdc60abcb891760d93cb8fa152a7f`; transport `gradle.properties` `57bab7ae33240a8896a13a5646dbeb883881f3562d8707250eb386e994f48ded`. Both original setup logs share SHA-256 `ae8f012f1ecc1a1320888bd66a081e44f349777083069dc2a6c73d70a3e047c8` and record downloaded MDK archive SHA-256 `350eb63193547da9f22be90bb0a3d0f9e1e6485b4dadc8a6c4f217cc5b8d2314`. Old launcher requires JDK25, Minecraft26.3, NeoForge26.3.0.103, uses marked `k3-work` template and standard `gradlew.bat build` then `runClient --no-daemon`; its MDK fetch used mutable main, not a reproducible pin. No custom GRADLE_USER_HOME in launcher. Old run was a single session, not two-boot activation.
- current comparison
  - Material: [Current native runner](../../../../scripts/native_activation.py), [settings](../../../../settings.gradle), [Gradle properties](../../../../gradle.properties), [build](../../../../build.gradle), parent actual v8 Evidence.
  - Material Kind: direct source comparison and observed results
  - Description: v8 creates per-run staged production and observer projects, overrides GRADLE_USER_HOME to retained `dist/cache/g`, re-extracts verified Gradle distribution each run, disables automatic toolchain download/detection, builds and inspects production JAR before a separate observer build and two boots. Old workflow inherited standard user cache and used MDK wrapper/configuration. Current v6 cold NeoForm setup 72.27s, warm observer 0.85s per previously preserved result; v8 configuration blocked by multiple missing transforms. Same JDK/Gradle versions disfavor a changed JDK as explanation. The two fast historical builds were warm; no evidence here of a fully cold <1min dependency install. The exact reason for cache modification is not established.

## Preservation And Fidelity

- Preservation State: Relevant historical raw observations, exact ZIP/member identities and already migrated source references now retained together in the current causal work lineage; no binary archives promoted to repository. Historical original raw logs remain in operator archives. Existing native lifecycle Evidence remains intact.
- Fidelity Notes: Maintain current canonical production code and separate observer; use historical MDK/toolchain/cache arrangement as a comparison baseline, not a wholesale revert or claim of current product acceptance.
- Known Losses: Exact original MDK bytes, its full settings, actual helper JDK selection, current host cache mutation source and cold/warm timing for a corrected native runner remain unresolved. All eight historic part files present by name; Python ZIP directory inspection failed for parts 2 and 6, but part 8 supplied the relevant exact sources and logs. No request for replacement archives is presently necessary.

## Interpretation Limits

- Does Not Prove: that normal user cache is necessary or sufficient, the cause of the current transform damage, or native success of current canonical code.
- Must Not Be Treated As: a new mandate to change the accepted retained-dist cache decision, a product acceptance, or a recommendation to weaken verification.
- Not Yet Used As: closure of source activation; next step is explicit method reassessment before asking Sigma to execute again.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-1-1-1-1-1-1-sigma-v8-attempt-several-incomplete-gradle-transforms.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-1-1-1-1-1-1-sigma-v8-attempt-several-incomplete-gradle-transforms.trace.md)
  - Value: mQrpv6qJqwtwNpPzf3oxfJRFVa3ZLYILCsjvRNW8x7U

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: LQQ7wW_hzLGw3ktSAVmlS8VWgn1QXfl4T9KNRga0Y3w