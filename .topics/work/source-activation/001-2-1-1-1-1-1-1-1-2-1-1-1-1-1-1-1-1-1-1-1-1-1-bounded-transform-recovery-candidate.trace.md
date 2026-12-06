# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 03:48:08
  - Trace: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-1-1-1-recover-gradle-transform-cache.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-1-1-1-recover-gradle-transform-cache.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-1-1-1-recover-gradle-transform-cache.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 03:51:30
  - Authors: Forge (ChatGPT)
  - Why: Preserve locally verified preparation before operator execution
  - Summary: v8 bounded Gradle transform recovery candidate
  - Status: ready/local

---

# v8 bounded Gradle transform recovery candidate

## Supported Claim Or Question

- Supported Claim Or Question: Does the candidate recover from the specific v7 missing transform output without broadly discarding the retained cache or suppressing ordinary build failures?
- Evidence Role: Forge local implementation and verification under the actual parent Task, not target-native Evidence.

## Provenance

- Known Source: Actual Sigma v7 Evidence, qualified parent Task, existing retained-cache Decision, operator-evidence v2 typed audit/disposition/prepare/transfer positions, existing v7 runner and local control suite.
- Preservation Basis: 140/140 returned input identities matched before changes. 121/121 production and 7/7 observer files unchanged. Only runner, runner checks, VS Code task version and README changed. Pinned Gradle 9.2.1 distribution SHA-256 `72f44c9f8ebcb1af43838f45ee5c4aa9c5444898b3468ab3f4af7b6076c5bc3f` independently checked.
- Provenance Limits: Linux and local fixture, no live Windows or JDK25 available.

## Evidence Material

- candidate
  - Material: `scripts/native_activation.py` SHA-256 `4c7db9f842b0a0d7199bdd6dc12754e1b23a74398188f2413f596934f735a314`; `scripts/activation_checks.py` SHA-256 `befe9d09df75132354e325e9916f094b896174d2681772b912047217ab353933`; `.vscode/tasks.json` SHA-256 `72543394970087e66e2f92be2155ff7d9a75fef9065956378bdb3af103504bb3`.
  - Material Kind: actual implementation
  - Description: v8 permits one recovery across production/observer build before client boots, only for a nonzero exited Gradle command with one exact repeated missing transformed output and existing results.bin report. Independently requires exact owned cache directory, safe nonredirected ancestors/descendants, valid transform key, absent output and actual metadata. Removes whole affected transform entry, preserves all other dependency cache and initial failure log, retries exact command once with separate log. Unrelated failures, multiple entries, unsafe paths, timeout, deletion failure or second failure remain failures. No retry after client launch. Existing scoped and strict gates unchanged.
- controls
  - Material: `/usr/bin/python3 -B scripts/activation_checks.py`
  - Material Kind: executed local checks
  - Description: 34/34 PASS, 2.704 s. New checks use actual child processes for recovery and retry limit, reject foreign path, traversal, changed signature, multiple entries, output no longer missing, redirected descendant, unrelated nonzero and failed retry. Full actual v7 Gradle log parsed successfully after replacing only its Windows absolute workspace path with an equivalent local nested fixture; 12 reports all refer to one exact object.
- pinned-gradle-probe
  - Material: Isolated real Gradle 9.2.1 Linux fixture, JDK21, offline.
  - Material Kind: executed real Gradle causal control
  - Description: Local Maven repository with probe:fixture:1.0, minimal POM and manifest-only JAR. `buildscript { repositories { maven { url = uri('repo') } }; dependencies { classpath 'probe:fixture:1.0' } }; tasks.register('probe') { doLast { println 'SBT_CACHE_PROBE_OK' } }`; run pinned Gradle `--offline --no-daemon --no-build-cache --console=plain --stacktrace probe` in isolated owned home. First build passed. Deliberately removed only `transformed` from the generated instrumented-fixture transform leaving Gradle metadata; next real build exited 1 with matching immutable workspace missing output and results.bin. v8 recognizes the flat layout on Linux (Windows nested workspace path modeled separately); actual runner first attempt exit 1 in 5.018s, targeted repair, same command retry exit 0 in 4.761s, transformed output re-created. First log SHA-256 `aaf3d67ae85daadad61e6dc27d9a02d5e62bd5128d9c1fe1b29a7bdd3d32dd53`. This tests real regeneration with pinned Gradle, not the actual Windows MDG classpath, JDK25 or Minecraft.
- preservation
  - Material: `make verify-migration PYTHON=/usr/bin/python3`
  - Material Kind: executed local checks
  - Description: PASS before candidate Evidence: 198 self seals, 196 Parent relations, no cycles; historical source/variant/metadata/API double and frozen transfer identity checks PASS. Generated local outputs removed.

## Preservation And Fidelity

- Preservation State: No prior artifact overwritten; no raw ZIP, cache or compiled mod/test output shipped.
- Fidelity Notes: Prior actual v6 production and observer compilation remains evidence for that version. Actual v7 never reached asset download. The single targeted retry is not equivalent to ignoring an error; both outcomes retained.
- Known Losses: Actual cause of v7 cache damage, Windows cache regeneration, successful warm timing, MDG asset launcher, client lifecycle and Windows headless gates remain unknown.

## Interpretation Limits

- Does Not Prove: actual Windows regeneration, native startup, shutdown/restart, Foundation PASS, transport correction or product acceptance.
- Must Not Be Treated As: a broad authorization to delete dependencies or silently retry arbitrary failures.
- Not Yet Used As: closure of source activation.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-1-1-1-recover-gradle-transform-cache.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-1-1-1-recover-gradle-transform-cache.trace.md)
  - Value: cbvEy3EOMv6S5dT_2BNqBTbE6QK2hUd0tRR8HNkomYo

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 00IP62nxm-VGiviT7Up57xRBGC6RW7iKF5-8zryRnIg