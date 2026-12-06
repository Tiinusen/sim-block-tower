# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-05 19:38:11
  - Trace: [001-source-activation.task.trace.md](001-source-activation.task.trace.md)
  - Origin:
    - [relative](001-source-activation.task.trace.md)
- Current
  - Current Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-05 19:39:18
  - Authors: Forge (ChatGPT)
  - Why: Prepare bounded native lifecycle checks on actual target build, without advancing gameplay
  - Summary: Verify real NeoForge lifecycle on the activated build
  - Status: ready/local

---

# Verify real NeoForge lifecycle on the activated build

## Objective

Run a bounded actual Minecraft/NeoForge lifecycle smoke against the exact product jar from the build-and-regression child. Prove the ordinary mod can load, bind one save-specific server runtime, stop cleanly and restart the same disposable world, without using a diagnostic fixture as an implementation substitute.

## Done Criteria

- Exact candidate jar, source/build receipt, Minecraft/NeoForge/JDK/Gradle identities and launch configuration are known. Test package, scripts and all required defaults are checked after clean extraction; no hidden previous work directory/classpath or probe mod is used.
- In a disposable world under `dist`, start actual server/runtime, observe successful mod load and a single correctly bound runtime and journal/save identity. Where a client is required for actual runtime/mixin loading, use the matching client and document the host. Record genuine errors, timeouts, process exits and logs separately from compile results.
- Stop through ordinary lifecycle and verify resource closure and persisted state; restart the same world, verify identity and compatible readback without duplicate registration or silent global reset. No tower setup bypass, automatic simulated arrival, fake build/receipt or unqualified native profile activation. No claim beyond observed startup/lifecycle and the explicitly checked save boundary. Distinguish real final journal seal ACK, native marker persistence and ordinary world-save restart readback; test dedicated server classloading and client if required by actual registration. A failed drain/timeout or stale callback must not become a clean stop; preserve original journal and marker evidence, never rewrite or delete an ambiguous save to make the smoke pass.
- Provide one compact reproducible receipt with the exact source/build/run identity, logs or decisive negative observation, commands and scope. If actual native execution is unavailable, state NOT_RUN and the exact missing dependency; do not substitute a JVM/model PASS or call the parent complete.

## Scope

- Planned and blocked only on the actual build-and-regression deliverable and qualified execution scope; adoption is satisfied. This is native activation smoke only, not loaded mobility acceptance, actual paid construction, offscreen equivalence or final gameplay. No production transport fix or game-rule change.
- Review [durable operation](../../../specification/architecture/001-4-durable-operation.decision.trace.md), [authority and liveness](../../../specification/architecture/001-1-authority-and-liveness.decision.trace.md), [ordinary recovery](../../../specification/architecture/001-13-ordinary-recovery.decision.trace.md), [native test lifecycle](../../verification-of-historical-evidence/001-16-native-test-lifecycle.evidence.trace.md) and [build incidents](../../../specification/engineering/001-6-native-build-and-carrier-incidents.evidence.trace.md) against the actual candidate before executing.
- Use the existing native test/launcher lessons, bounded deadline, reliable exit/export and negative reporting. Forge owns setup, evidence collection and analysis; request a single consolidated Sigma execution only if no qualified native environment is available to Forge. No routine operator debugging.

## Dependencies

- [Build and local regression](001-1-build-and-regression.task.trace.md) must supply an exact candidate and real target compiler result. No dependency on future transport-stability or unavailable historic part archives.
- Parent source activation Task and actual build identity, [Engineering build boundary](../../../specification/engineering/001-1-build-output-boundary.decision.trace.md), [Foundation baseline replay](../../../specification/engineering/001-3-1-frozen-foundation-replay.evidence.trace.md), [test discipline](../../../specification/verification/001-1-test-discipline.decision.trace.md). Actual Minecraft/NeoForge run environment is an execution dependency, not assumed available.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-source-activation.task.trace.md](001-source-activation.task.trace.md)
  - Value: 7vqEyZLgVd5kgrJl2tCD_x4hRPFzfN9VJo9ItCdYqYE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: Nt2gyTopkCuf4gBVrbV5wEtoDwGi32pwtFt85GUTux8