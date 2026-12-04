# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:48:11
  - Trace: [001-engineering.trace.md](001-engineering.trace.md)
  - Origin:
    - [relative](001-engineering.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 15:23:31
  - Authors: Forge (ChatGPT)
  - Why: Retain exact native package-closure counterexample and separate corrected native result.
  - Summary: Native API and complete test-carrier incidents
  - Status: ready/local

---

# Native API and complete test-carrier incidents

## Supported Claim Or Question

- Supported Claim Or Question: Which earlier compile and packaging errors are preventable before manual execution?
- Evidence Role: Historical actual build/launcher evidence with separate target and package gates.

## Provenance

- Known Source: A0 B1.1 API incident and B1.1.1 packaging incident; D1 v75.3/3.1 historical introduction.
- Preservation Basis: Scoped extraction from the identified historical source ranges; original inputs are retained temporarily during review.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: `I0.18zk` historical baseline (provenance only).
  - Material Kind: Source-bound technical evidence and limitations.
  - Description: Scope and observations follow.
    - B1 actual `compileJava FAILED`, nine errors, raw log SHA fc4ca05296cce3950cf5e7129dcb744628cb66f5e51ff0f04b611fa90dc75216. Target 26.3 correction: `Blocks.WOOL.pick(DyeColor.RED)` not RED_WOOL; `entityTags()` not Villager.getTags(); `WorldClocks.OVERWORLD` from registry and `ServerClockManager.getInstance(clock).totalTicks()/setTotalTicks(clock,...)` not dayTime getters/setters. Test +48000 then +24000, restore original finally; no negative clock in young world. Clock/Timeline distinct from monotonic server gameTime. Actual B1.1 BUILD SUCCESSFUL in 8s, no gameplay before launcher completed. Local Java 21 37/37,3944/3944,17 parsed are distinct.
    - B1.1 launcher stopped step4 of5 in CONFIGURE-TEST-CLIENT.ps1: TEST-CLIENT-OPTIONS.defaults.txt omitted. B1.1.1 local bundle precheck passed with same bit-identical Java and suite ID SBT_A0_CROSS_DOMAIN_20261124_B1_1, separate package version. Actual Windows B1.1.1 initially NOT_RUN; do not erase later B1/B2 real evidence. Before delivery verify clean extracted manifest, defaults and required scripts, not just compile. Separate build, packaging, launcher, runtime, restart and export outcomes.
    - v75.3 real compile failure `ServerPlayer.serverLevel()` at LiftPreviewProbe:221, 26.3.0.103. v75.3.1 `(ServerLevel)player.level()` targeted fix, actual later compile succeeded; neither compile failure nor hotfix alone proves movement. Preserve real raw errors as version-specific leads; recheck current API before implementation, do not port obsolete test code.

- k3r4-standalone-source-closure
  - Material: [Exact build incident and correction identities](../../experiments/preserved/chunk-boundary-audit/evidence/early-actual-input/source-manifest.json), [actual historical helper](../../experiments/preserved/foundation-regression/src/test/java/com/simblocktower/foundation/OfficeProbeLayout.java).
  - Material Kind: Original native build diagnostics checked from exact raw export; original/corrected source manifests and Java member comparison.
  - Description: K3r4 source 124/124 verified but actual compileJava failed before client start with eight diagnostics, missing OfficeProbeLayout and consequent type-resolution errors. Local validation had used a helper from the core test classpath; delivered standalone main source omitted it. K3r4a retains all 115 original Java files byte-identically and adds precisely OfficeProbeLayout.java, 116 total; 125/125 corrected manifest hashes verified, actual corrected native result separately scoped in [K3 evidence](../verification/001-7-k3-method.evidence.trace.md). The historic standalone JDK21 API-double verifier reproduced missing class and corrected compile, not proof of actual NeoForge before r4a ran.
  - Material Limits: A complete hash manifest only describes delivered files, not transitive source/build closure. Compile the exact extracted standalone source set from an empty output/classpath with real target API where possible; mark explicit doubles separately. Do not borrow already compiled project/test classes. No new build of the actual Minecraft target was made in this migration.

## Preservation And Fidelity

- Preservation State: Inherited source observations are preserved in this artifact; original archives are temporary migration review inputs, not repository dependencies.
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Detailed trace, exact fixture setup and full code remain in the original material; no new native experiment here.

## Interpretation Limits

- Does Not Prove: Current native build, current toolchain qualification, any new native gameplay acceptance.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- `A0-B1_1-API-26_3-BUILD-INCIDENT.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/DOKUMENTATION/A0-B1_1-API-26_3-BUILD-INCIDENT.md`, lines 1–29.
- `A0-B1_1_1-PAKETERINGSINCIDENT-OCH-STARTGRIND.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/DOKUMENTATION/A0-B1_1_1-PAKETERINGSINCIDENT-OCH-STARTGRIND.md`, lines 1–38.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 11–15.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-engineering.trace.md](001-engineering.trace.md)
  - Value: v-TACm-4ZTebv30SOgk-fyOz64HDJiuSNJ9LOOMOBP8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: dbMqSUulZ8wEijSumb1Y7eYR6BBva2p3ys08qvkdPD4