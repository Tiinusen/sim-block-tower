# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 03:07:25
  - Trace: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-retained-cache-and-cleanup.task.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-retained-cache-and-cleanup.task.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-1-1-2-1-1-1-1-retained-cache-and-cleanup.task.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 03:10:22
  - Authors: Forge (ChatGPT)
  - Why: Preserve actual local v6 controls and source boundaries
  - Summary: Retained cache candidate verified locally
  - Status: ready/local

---

# Retained dependency cache and safe fresh-output candidate

## Supported Claim Or Question

- Supported Claim Or Question: Does the next runner preserve only the approved dependency cache while removing stale project output, and stop on incomplete cleanup?
- Evidence Role: Forge local source changes and Linux control verification; no new native run or Windows result.

## Provenance

- Known Source: [Sigma's v5 failure](001-2-1-1-1-1-1-1-1-2-1-1-1-sigma-v5-cleanup-failure.evidence.trace.md), [owning Task](001-2-1-1-1-1-1-1-1-2-1-1-1-1-retained-cache-and-cleanup.task.trace.md), [accepted output decision](../../../specification/engineering/001-1-1-1-1-1-retained-tool-cache.decision.trace.md), exact v5 workspace from its qualified checkpoint. Re-grounded operator process v2 prepare/audit/transfer positions and prior native candidate.
- Preservation Basis: Exact source changes and executed local checks; all prior artifacts retained. Original screenshot remains external to repository.
- Provenance Limits: Linux system Python only. Transient and persistent WinError-like failures simulated; actual Windows extended-path traversal and warm NeoForm performance not demonstrated.

## Evidence Material

- runner
  - Material: [runner](../../../../scripts/native_activation.py), [controls](../../../../scripts/activation_checks.py), [README](../../../../README.md), [VS Code tasks](../../../../.vscode/tasks.json), [clean](../../../../scripts/clean.py)
  - Material Kind: candidate source
  - Description: v6 retains only owner-marked `dist/cache` and removes all other dist entries. Legacy trees use extended Windows path spelling from their deletion root; retry filesystem failures five attempts with bounded backoff, stop on persistent failure or redirected root, preserve exclusive lock. No automatic migration/adoption of old cache, no unrelated process termination. Pinned Gradle archive is verified on reuse, Gradle home under cache/g, extracted launcher remains per-run, actual Gradle project build-output caching disabled. Scoped Test still excludes full Foundation replay; strict Build and two-boot native oracle unchanged.
- local-controls
  - Material: Executed system Python runner controls and migration verification
  - Material Kind: local falsification and fidelity checks
  - Description: 30/30 controls passed (1.216 s), including retained cache and old ZIP/class/world removal, unowned cache rejection, actual deep >260-character tree removal on Linux, simulated first failure then successful retry, simulated persistent failure stopping before Execution construction. Previous controls for concurrency, classpath identity, stale task, timeout, client signals and evidence export retained. An intermediate syntax/newline error was caught and corrected before the final clean PASS. `make verify-migration` passed: 190 self seals, 188 Parent relations before this Evidence, no cycles; 93 preserved source identities, 314 variants, 543 records, 248 API doubles, frozen transfer 329 members.
- changed-identities
  - Material: exact updated source hashes
  - Material Kind: source identity comparison
  - Description: `.vscode/tasks.json` SHA-256 `65a71d76d2ae982f39082e16f9e684cb07e64eae6b277ac46cbbe0107a26e24f`; `README.md` SHA-256 `b533464f2758cbc500bc12769b3796147a2c0c06c7e3ecbdfaef8006f34b065e`; `scripts/activation_checks.py` SHA-256 `318dbe745fba08cc5898531b2f80caadcdd90d494fa79cdad0bd923ee15ec4e5`; `scripts/clean.py` SHA-256 `95ac31e322a1d1d2e251b9d2fab15793be6e45f5bac65696c51a0552d3aaf22b`; `scripts/native_activation.py` SHA-256 `f7800b987adb4c4d3b2cc25aa48d59f51a6fd171b8dbd9af19f063d8eb0ce7cb`. All 121 production and seven observer files byte-identical to prior qualified workspace; no removed original files. No generated dist, raw ZIP or cache shipped.

## Preservation And Fidelity

- Preservation State: Existing project and historical evidence retained. Scope of changed artifacts is the harness and accepted cache policy; v5 screenshot recorded separately.
- Fidelity Notes: Cold initial setup may still take time; later reuse is a hypothesis requiring real Gradle target evidence. Previous v3 native compile/JAR evidence and Windows 52/54 Foundation outcome remain their own observation, not v6 success.
- Known Losses: No exact process/file-lock cause for WinError 145; no real target timings or v6 Minecraft lifecycle.

## Interpretation Limits

- Does Not Prove: actual Windows cleanup, dependency cache hit, performance, compiled dependency gate or native lifecycle.
- Must Not Be Treated As: a product change, full Foundation PASS or product acceptance.
- Not Yet Used As: closure of source activation or Windows portability.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-retained-cache-and-cleanup.task.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-retained-cache-and-cleanup.task.trace.md)
  - Value: W2Ea7UDkhsTS1Mj8fYBsgX0li8hb3xp8NjCm53uqTgw

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: gf8zGMvNj4VX7Q4cRs5PtoOgxfPCCamm0zDiqEiSeuM