# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 03:07:23
  - Trace: [001-2-1-1-1-1-1-1-1-2-1-1-1-sigma-v5-cleanup-failure.evidence.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-sigma-v5-cleanup-failure.evidence.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-1-1-2-1-1-1-sigma-v5-cleanup-failure.evidence.trace.md)
- Current
  - Current Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 03:07:25
  - Authors: Forge (ChatGPT)
  - Why: Establish bounded corrective work before implementation
  - Summary: Separate retained dependency cache from fresh output
  - Status: ready/local

---

# Separate reusable dependencies from fresh project output

## Objective

Implement the explicitly accepted cache exception and address the observed legacy cleanup failure without changing the product, selected native oracle or strict Build gate.

## Done Criteria

- Keep only one validated tool/dependency cache at `dist/cache`; remove all other entries from dist before every default Build, Test or ordinary clean, including old result ZIPs and staged compiled tests. No cached product JAR or test world is treated as current output.
- Perform exclusive, bounded cleanup, using Windows extended paths for legacy deep trees and retrying transient failures. Refuse redirected or unowned cache, incomplete deletion and overlapping execution. Do not terminate unrelated processes or silently reuse stale output.
- Use the persistent cache for pinned Gradle distribution and managed dependencies/development artifacts; keep staged project build and observer outputs disposable. Verify the pinned archive on reuse; avoid Gradle project build-output caching.
- Preserve startup identity and actual native compilation, JAR/dependency/layer inspection and two-boot lifecycle oracle. Ctrl+V skips unrelated full Foundation suite; Ctrl+B retains it. Test positive and negative controls for preservation, cleanup, failure and cache reuse locally.
- If ready, deliver a genuine Forge-to-Sigma Handoff for one bounded run. Preserve returned observation and any subsequent timing; do not assert Windows or performance PASS from local controls.

## Scope

Build/test harness, documentation and qualified work artifacts only. No product or test observer behavior changes; Windows managed-headless durability failures remain unresolved; no remote mutation.

## Dependencies

- [Sigma v5 observation](001-2-1-1-1-1-1-1-1-2-1-1-1-sigma-v5-cleanup-failure.evidence.trace.md)
- [Sigma accepted cache exception](../../../specification/engineering/001-1-1-1-1-1-retained-tool-cache.decision.trace.md)
- [Operator evidence process v2](../../../processes/operator-evidence/001-operator-evidence-process.trace.md)
- [Previous scoped candidate](001-2-1-1-1-1-1-1-1-2-1-1-short-path-candidate.evidence.trace.md)

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-1-1-1-1-1-1-1-2-1-1-1-sigma-v5-cleanup-failure.evidence.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-sigma-v5-cleanup-failure.evidence.trace.md)
  - Value: SL1ul9k_ucHjhNaZJyHQC-b368KJKiIDvK-5_tL9tTU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: W2Ea7UDkhsTS1Mj8fYBsgX0li8hb3xp8NjCm53uqTgw