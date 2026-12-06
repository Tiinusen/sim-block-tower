# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 01:53:25
  - Trace: [001-1-1-1-1-clean-and-focused-test.decision.trace.md](001-1-1-1-1-clean-and-focused-test.decision.trace.md)
  - Origin:
    - [relative](001-1-1-1-1-clean-and-focused-test.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 03:06:25
  - Authors: Forge (ChatGPT)
  - Why: Preserve Sigma explicit revised output policy before implementation
  - Summary: Retain only qualified tool and dependency cache in dist
  - Status: ready/local

---

# Retain a bounded dependency cache inside dist

## Decision

- State: Accepted Sigma operator direction, 2026-12-06. Sigma explicitly permits preserving cache within dist rather than moving it to a permanent external location.
- Subject: Revise only the cleanup/cache portion of the Parent. Both default actions still remove prior project builds, compiled test outputs, test worlds, logs and evidence. Keep one explicitly owned cache at `dist/cache/` for the pinned Gradle distribution and Gradle-managed dependency/Minecraft development artifacts; no actual product/test outputs or evidence there. No global user cache or external persistent storage is introduced.
- Preserve the shared exclusive action lock, fail closed for unresolved cleanup/redirect/ownership failures, display actual progress and produce no stale result on initialization failure. Handle legacy disposable output safely, with bounded retry on Windows and long-path-aware file operations. Never follow redirected directories or forcibly terminate unrelated host processes.
- Ctrl+B strict product gate and Ctrl+V scoped native oracle remain unchanged. The cache is disposable by explicit operator action, not canonical project material, and is Git-ignored. Cached bytes do not replace candidate identity checks.

## Basis

Sigma: "de kan fortsatt ligga i dist men vi kan göra så att inte hela dist rensas utan bara de som inte behöver behållas mellan testerna och huvud körningen"; old evidence ZIPs and multiple compiled tests must not remain. Subsequent v5 screenshot shows WinError 145 during deletion of a legacy Gradle dependency-cache directory. Cache exception responds to the prior review condition, not a change to product behavior.

## Consequences

`dist/cache` survives ordinary actions; other entries are removed before a new execution. First use may require cold setup. Preserve externally any evidence needed before running again. No promise of a measured warm-cache speed or successful Windows deletion without target evidence.

## Review Conditions

Review first v6 target run, actual cache hit and clean result behavior. If a directory remains busy after bounded retries, report exact failure and no new result; do not skip cleanup or weaken verification.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-1-1-1-clean-and-focused-test.decision.trace.md](001-1-1-1-1-clean-and-focused-test.decision.trace.md)
  - Value: s1OfzAaHI0B6Hl_x9PjUX3pJkG_uKfsQHnwynXkLfuE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: YimQbbwr4qX7TfXs7BE_s5rC4AddCaBMFwl4R5wBbWA