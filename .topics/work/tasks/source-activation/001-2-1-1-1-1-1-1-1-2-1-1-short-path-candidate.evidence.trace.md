# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 02:46:46
  - Trace: [001-2-1-1-1-1-1-1-1-2-1-short-path-and-cache-boundary.task.trace.md](001-2-1-1-1-1-1-1-1-2-1-short-path-and-cache-boundary.task.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-1-1-2-1-short-path-and-cache-boundary.task.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 02:52:42
  - Authors: Forge (ChatGPT)
  - Why: Preserve actual v3 JAR reinspection and scoped v5 preparation
  - Summary: Short-path runner and cache option: local verification
  - Status: ready/local

---

# Short-path runner candidate and measured cache boundary

## Supported Claim Or Question

- Supported Claim Or Question: Can the next scoped native attempt avoid ambiguous classpath failure and stale-runner confusion, while preserving all required verification boundaries?
- Evidence Role: Forge local source changes, actual returned Windows JAR reinspection, and synthetic/Linux control tests; no new native execution.

## Provenance

- Known Source: [Sigma's exact v3 result](001-2-1-1-1-1-1-1-1-2-sigma-v3-build-result.evidence.trace.md), [bounded Task](001-2-1-1-1-1-1-1-1-2-1-short-path-and-cache-boundary.task.trace.md), current v4 carrier SHA-256 `183ac1cdea8f7183e21298bfd0f4754dcb4069e58ef8eb1e3c76424317a72e34`, existing [output decision](../../../specification/engineering/001-1-1-1-1-clean-and-focused-test.decision.trace.md), retained START recipes and actual source.
- Preservation Basis: Compact decisive observations and code identities. The actual v3 JAR was checked again from the exact returned bytes using current inspect_jar against the 121 matching production inputs. Raw archive is retained in the conversation, not committed.
- Provenance Limits: Linux system Python 3.13 only for harness checks; actual Windows long-path handling, Gradle cache reuse, complete compiled dependency DAG and native lifecycle are not verified. v4 itself has not been demonstrated by this return.

## Evidence Material

- product-compile
  - Material: Original v3 candidate.jar SHA-256 `41bb46c7498bec5b676629190a16c82453394de5029a7855c3f9c00189e7e601`
  - Material Kind: actual returned artifact reinspection
  - Description: Independent local inspect_jar PASS, 117 top-level classes, 665 class files, 4 expected resources, Java class major 69, mixin boundary, no unexpected members. No JDK25 dependency traversal or Minecraft run.
- runner
  - Material: [runner](../../../../scripts/native_activation.py), [controls](../../../../scripts/activation_checks.py), [VS Code tasks](../../../../.vscode/tasks.json), [README](../../../../README.md)
  - Material Kind: candidate source
  - Description: v5 startup shows runner version and hash. New VS Code tasks require matching runner format before dist cleanup; this catches partial stale updates but not a completely stale pair. Scoped Test still excludes full Foundation replay; Build stays strict. Shorter run subdirectory uses the unique eight-character suffix, while receipt/export keep full ID. Gradle home is at dist/toolchain/g rather than a deep per-run path. Remove redundant Gradle clean in fresh staged project. Audit differentiates lexical escape, resolved escape, wrong suffix, missing/inaccessible, nonregular, and non-ZIP/JAR, records root-relative path, hash, byte size and original path length. Extended Win32 path IO is used for long absolute names. Approved allowed roots are only the exact Gradle caches and staged project build output. Actual error predicate in v3 is still unknown.
- cache-disposition
  - Material: active `CACHE_POLICY = 'disposable'` and separately controlled `user` option in runner.
  - Material Kind: technical option, not accepted operator policy
  - Description: Proposed narrowly bounded exception: retain only the verified Gradle distribution and Gradle-managed dependency/Minecraft development artifact caches in the dedicated owner-marked `%LOCALAPPDATA%/sbt-native` (Linux equivalent under XDG cache home). No project builds, worlds, evidence, repository outputs or global Gradle init configuration are promoted there. Reject unknown owner, redirected root, overlap with workspace and injected user-home configuration. All actual project outputs and staged projects remain in freshly removed dist; cached dependencies are not semantic source, and pinned distribution SHA is checked on reuse. Current policy remains disposable until explicit Sigma approval per the qualified review condition. Synthetic fixture checks exercise user option under a disposable test host path only. No external persistent cache created. Cold initial preparation can still take time; no measured warm-cache speed or equivalence to historical BAT timing yet.
- local-controls
  - Material: actual executed checks
  - Material Kind: local falsification and preservation
  - Description: 27/27 controls passed in 1.205s using `/usr/bin/python3` with clean PYTHONPATH/PYTHONHOME. Five new controls cover valid dependency roots and escapes/missing/not-jar, actual >260-character path on Linux, cache survival/ownership and workspace boundary, verified distribution reuse/corruption refusal, stale task mismatch before execution. Earlier runs with the container's instrumented Python hit timeout/short-client-control failures due to unrelated spreadsheet startup hooks, not silently counted as PASS. The clean interpreter run and final rerun passed. Preservation checks PASS (186 self seals,184 Parents, no cycles before this Evidence; preserved 93 historical source identities, 314 variants, 543 metadata records, 248 API double identities, frozen transfer 329 members). Four existing files changed, all 121 production and seven observer inputs byteidentical, no removed source files.
- changed-identities
  - Material: exact updated source hashes
  - Material Kind: identity record
  - Description: README.md SHA-256 `efc76f10ce36baade0c14d87b8ea56323ff11c5cd8d519219fcc6bcd0766d5a8`; .vscode/tasks.json SHA-256 `413c750d5329c965928b52199689a1efb7abe79870b47c0a6d1f4ae372d4ba09`; scripts/native_activation.py SHA-256 `0986aa370014f15a637558d4c5226d136c0dc30831cda6305f479ccda0abc207`; scripts/activation_checks.py SHA-256 `dfcd1dd8d0012d94523dc97a64d99afe3672e39920e3d75b4b6b1276e6654dd5`.

## Preservation And Fidelity

- Preservation State: Current project code and qualified source-activation lineage preserved; prior v3 and v4 package identities distinguish the actual Windows run from the unexecuted focused candidate. Temporary generated dist removed; original result and candidate JAR not committed.
- Fidelity Notes: This is a preparatory checkpoint; no test execution Handoff until Sigma decides the cache exception. Current existing cache boundary is not revised by this Evidence.
- Known Losses: No exact process time or cold/warm timing from this candidate on Windows. The exact v3 error predicate is not established.

## Interpretation Limits

- Does Not Prove: actual Windows long-path fix, reusable warm cache speed, full Windows Foundation PASS, native load/shutdown/restart or product acceptance.
- Must Not Be Treated As: a change to the accepted output/cache boundary, a production correction or permission to request a costly repeat run before the cache disposition.
- Not Yet Used As: closure of source activation or the current native experiment.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-1-1-1-1-1-1-1-2-1-short-path-and-cache-boundary.task.trace.md](001-2-1-1-1-1-1-1-1-2-1-short-path-and-cache-boundary.task.trace.md)
  - Value: 5tHvarl4K_-gwv31FU1LhujZ-5QLXBwMY3E5uNsJ60k

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: fq83oiqkUXAeCNTyvdh58RvbCeJ3n-PFVeCUm_j8gfE