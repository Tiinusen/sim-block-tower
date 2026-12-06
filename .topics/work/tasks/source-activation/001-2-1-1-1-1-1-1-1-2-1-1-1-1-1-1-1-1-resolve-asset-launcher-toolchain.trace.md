# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 03:23:38
  - Trace: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-sigma-v6-native-attempt.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-sigma-v6-native-attempt.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-sigma-v6-native-attempt.trace.md)
- Current
  - Current Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 03:24:29
  - Authors: Forge (ChatGPT)
  - Why: Establish bounded causal work before implementing the correction
  - Summary: Bind asset preparation to verified Java 25 before native start
  - Status: ready/local

---

# Resolve the Java toolchain boundary of asset preparation

## Objective

Remove the demonstrated `downloadAssets` Java 21 launcher mismatch so that the already compiled and inspected production candidate can proceed to the actual isolated Minecraft client, without introducing a second required JDK or another unrelated regression.

## Done Criteria

- Audit the returned v6 run against the exact candidate and preserve the failed asset step and within-run cache reuse separately from actual native or warm cross-run success.
- Check the existing Java 25 target, retained MDK/START recipe, actual Gradle failure and upstream task contract. Bind only the observer asset preparation to the project-selected Java 25 launcher; preserve Gradle 9.2.1, MDG 2.0.149, NeoForge 26.3.0.103 and Minecraft 26.3. Do not silently downgrade, add auto-provisioning or broaden installation requirements.
- Demonstrate the binding semantics with the actual pinned Gradle distribution where feasible, and distinguish a local fixture from a real MDG/native launch. Rerun runner controls and verify production and observer Java source identity.
- Preserve the owned dependency cache and disposable output policy. Continue exact product JAR inspection, independent native layer checks, separate observer, real two-boot lifecycle oracle and failure evidence. No repeat full Foundation before Ctrl+V.
- Deliver a qualified bounded Handoff only if local candidate checks pass. The subsequent actual operator run must identify the new runner, pass asset preparation, attempt client startup and return evidence including cache reuse/timings. Do not claim startup, shutdown, restart, cross-run performance or product acceptance before actual observations.

## Scope

Build/test harness, documentation and owning work lineage only. No product implementation or observer Java behavior changes, no weakening of strict Build or managed-headless durability, no remote mutation.

## Dependencies

- [Actual Sigma v6 result](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-sigma-v6-native-attempt.trace.md)
- [Retained tool cache decision](../../../specification/engineering/001-1-1-1-1-1-retained-tool-cache.decision.trace.md)
- [Operator evidence process v2](../../../processes/operator-evidence/001-operator-evidence-process.trace.md)
- [Native launcher lifecycle historical evidence](../../verification-of-historical-evidence/001-16-native-test-lifecycle.evidence.trace.md)

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-sigma-v6-native-attempt.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-sigma-v6-native-attempt.trace.md)
  - Value: -dxPwBLfOzCRF8YGaldhvBFvG_5FkUF-2FABnr6YqE8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: KIxk2jZmSwuk0oV_WoIfdJxg5jQ7HNtGi5ZorP-CqJk