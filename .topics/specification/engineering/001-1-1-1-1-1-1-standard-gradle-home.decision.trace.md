# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 03:06:25
  - Trace: [001-1-1-1-1-1-retained-tool-cache.decision.trace.md](001-1-1-1-1-1-retained-tool-cache.decision.trace.md)
  - Origin:
    - [relative](001-1-1-1-1-1-retained-tool-cache.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 04:21:33
  - Authors: Forge (ChatGPT)
  - Why: Reassess custom cache after repeated Windows failures
  - Summary: Use ordinary Gradle home and stock Wrapper
  - Status: ready/local

---

# Reuse ordinary Gradle tooling for native builds

## Decision

- State: Forge bounded technical revision for the source-activation work, pending actual Windows evidence. Sigma previously approved an external tool/dependency cache, then explicitly permitted retaining a bounded cache in dist and emphasized that old results must not remain. In the current turn Sigma asks Forge to recover the proven recipe and land Ctrl+V. This is not a new product acceptance or an assertion that Sigma explicitly selected this exact path.
- Subject: Replace the custom Gradle dependency home used by v6–v8 with Gradle's ordinary existing user home (`GRADLE_USER_HOME` if explicitly configured outside the repository; otherwise the user's `.gradle`). This restores the observed historical mechanism, not a new project-owned cache outside the repository. Never delete or repair that home from the SBT runner. Leave any old owned `dist/cache` unused and clearly identify it as legacy disposable cache; ordinary actions still clear old builds, worlds, logs and evidence. No global installation or user settings edits.
- Use the stock Gradle 9.2.1 Wrapper generated from the exact hash-verified Gradle distribution, with pinned URL and distribution SHA-256. The small official wrapper JAR is existing repository infrastructure exception under `.gitignore`, not a product build or archive. Stage the wrapper and exact current sources into disposable projects. Restore the recovered MDK-style Foojay 1.0.0 resolver and ordinary toolchain discovery/provisioning; Java 25 remains required for product/client, helper JDK may differ. No manual JDK install requested.
- Keep Ctrl+B strict Foundation gate and Ctrl+V scoped native two-boot test. All current product and observer Java sources and the product JAR/architecture oracle remain unchanged. No cache retry masking, no new synthetic success.

## Basis

[Historical build comparison](../../work/tasks/source-activation/001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-1-1-1-1-1-1-1-historical-native-build-baseline-compared-with-v8.trace.md) and [repeat v8 failure](../../work/tasks/source-activation/001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-1-1-1-1-1-2-sigma-v8-repeat.evidence.trace.md). Exact recovered historical `settings.gradle` bytes in part-8 reference archive SHA-256 `fa86b5ef97b3263af2c84cf49956dab69715a7dff156b517388078c25222bd5d` contain the Foojay resolver. The current official 26.3 MDK settings read during v7 also specify the same resolver. Earlier successful client logs identify the normal user Gradle asset root. The cause of missing transforms in the custom retained cache is not established.

## Consequences

The runner uses the user-managed Gradle toolchain and dependency cache as standard build infrastructure; Gradle itself may download missing dependencies/toolchains according to pinned configuration. All actual repository output remains under dist, and stale output is removed before every default action. Existing normal Gradle cache is not assumed healthy; a target error is returned without deleting global data. First run may still require cold cache or asset setup.

## Review Conditions

Verify real Windows compilation, asset preparation, launch, automatic shutdown and same-save restart. Review warm/cold timing; do not treat local wrapper controls as native evidence. If normal user home is unavailable or conflicts with the cleanup boundary, stop before invoking Gradle and report exact diagnostic.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-1-1-1-1-retained-tool-cache.decision.trace.md](001-1-1-1-1-1-retained-tool-cache.decision.trace.md)
  - Value: YimQbbwr4qX7TfXs7BE_s5rC4AddCaBMFwl4R5wBbWA

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: LTdLwrnHw0niY2jt8HkR5MMhFsbKNIq2WQmJJ5N8svw