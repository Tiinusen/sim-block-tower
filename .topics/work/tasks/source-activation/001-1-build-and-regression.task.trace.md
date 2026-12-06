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
  - Created At: 2026-12-05 19:39:16
  - Authors: Forge (ChatGPT)
  - Why: Resolve concrete Foundation/adapter build fitness and lifecycle composition seam before code changes
  - Summary: Activate source, target build and clean regression
  - Status: ready/local

---

# Activate source, target build and clean regression

## Objective

Create the one production source/build tree and a reliable local build/test boundary. Establish the baseline without redesigning or changing gameplay. Verify source closure from an empty output/classpath and keep historical probes and test support out of the product jar.

## Done Criteria

- Restore 329 exact members from the frozen source manifest and verify the source hashes; explicitly map 94 `src/main/java` foundation files, 22 adapter `src/main/java` files and three adapter production resources to the canonical production tree. Keep the 56 foundation test files and required compatibility fixtures in a test-only source set; do not make test helpers production dependencies. Record any path relocation, new composition file and actual byte changes; compare against original bytes, do not claim exact active source when edits exist.
- Establish actual matching target API/MDK and toolchain (historical `minecraft_version=26.3`, `neo_version=26.3.0.103` in both frozen launcher gradle.properties; verify the actual JDK, Gradle and dependency identities at execution). Use a reproducibly pinned build, not a mutable downloaded template presented as a verified release. Foundation historical JVM replay used JDK21 and is distinct from the native target.
- Add only the minimal ordinary mod entry/lifecycle composition needed to load and stop the actual runtime; existing probe `@Mod` entries (`FndProbe`, `RoomProbe`, `TransportProbe`) are test-only. Review `ServerFoundationRuntime.openBound`, `WorldSaveMarker`, `NativeScaffoldBlock.register` and `PlayerCarrierNetwork.register` for applicability; do not automatically activate unqualified adapters/profiles. No permissive world mutation predicate, test fixtures or synthetic receipts in product startup. Historical `TransportProbe` opens `openBound` with a fixture-specific permit; `FndProbe` has a diagnostic permit map; `RoomProbe` uses deny-all. Do not promote any to product authorization. Activation smoke can deliberately deny ordinary mutations until a real owner-backed policy is composed. Bind one save runtime, ensure start/post/stop events are owner-thread and identity scoped, remove stale callbacks on stop/failure, and verify dedicated server versus physical-client classloading. `PlayerCarrierNetwork.register` includes client handlers, the mixin config declares client-only `CarrierInputAccessor`; no dedicated-server client hook. Register scaffold/payloads only with the exact real mod composition, not twice via a probe. No automatic driver, room, lift, worksite, key or offscreen profile activation at startup. Runtime binding/ownership, event registration and teardown must be explicit, fail closed and use the canonical owners.
- `make build` and the existing VS Code build entrypoint perform the real build with outputs/caches/run state under `dist/main`; `make test` retains selected experiment behavior under `dist/test`, with a clear active regression invocation. `make clean` removes only disposable `dist`. Verify clean checkout/extracted build source closure; actual target compiler success, no API doubles or precompiled helper leakage. Inspect jar metadata, mixin registration, dependency and production-vs-test membership.
- **Known integration seam:** frozen `ArchitectureGate` enumerates all `src/main/java` and assumes every production class belongs to `com.simblocktower.foundation`. A merged production tree changes that assumption. Keep the 94 Foundation baseline classes under the same compiled dependency gate (explicit Foundation source boundary, not blanket skipping); add separate complete adapter/composition dependency membership, Foundation-to-adapter/Minecraft/test forbidden-edge checks, and a negative control that fails for an introduced forbidden Foundation dependency. Check that the gate still visits every Foundation class and the existing explicit layer DAG. Do not run jdeps only on a test or stale classpath, or weaken the old gate just to get green.
- Run the applicable historical 54 Foundation invocations against the active source/test tree (exact list in frozen replay receipt). Report every suite outcome, toolchain, exact input identity and any failure; do not rerun only until green. Run architecture import/owner controls and preserved witness checks relevant to the move. No requirement or oracle weakening for activation.
- Provide the exact candidate jar/build identity and a minimal reproducible native smoke recipe to the next child Task. A native boot result is not claimed here.

## Scope

- Ready for next assigned Forge within its qualified execution scope; adoption is satisfied. Before code writes, explicitly review planned changes against the [governing authority contract](../../../specification/architecture/001-1-authority-and-liveness.decision.trace.md), [ownership](../../../specification/architecture/001-2-domain-ownership.decision.trace.md), [layering](../../../specification/architecture/001-10-layering-and-ports.decision.trace.md), [physical effects and durable operation](../../../specification/architecture/001-4-durable-operation.decision.trace.md), and build/test boundaries. Compare the exact source to those constraints; if activation requires a behavior change, identify and defer it to its owning Task.
- No new feature, balance change, transport stability fix, new framework, split into per-domain Gradle projects, arbitrary API double, product-side testmod, or source archive duplication beyond the existing immutable preservation. A test failure is a result, not a reason to rewrite its expected outcome.
- Sizing: first local activation iteration is source/build closure; subsequent iterations only for concrete build/regression blockers. Native installation is the distinct sibling Task; coordinate exact jar identity.

## Dependencies

- Parent source activation Task and [actual Sigma adoption](../../../specification/verification/001-2-1-1-sigma-adoption.decision.trace.md). [Build boundary](../../../specification/engineering/001-1-build-output-boundary.decision.trace.md), [native build incidents](../../../specification/engineering/001-6-native-build-and-carrier-incidents.evidence.trace.md), [frozen Foundation replay](../../../specification/engineering/001-3-1-frozen-foundation-replay.evidence.trace.md), [test discipline](../../../specification/verification/001-1-test-discipline.decision.trace.md).
- [Frozen manifest](../../../../experiments/preserved/frozen-baseline/source-manifest.json) and exact [Foundation receipt](../../../../experiments/preserved/foundation-regression/evidence/frozen-foundation-replay-20261205.json). The existing historical test runner and MDK recipes are comparison input; no use of part-archives expected.
- Actual target dependency access, JDK/Gradle availability and matching NeoForge version must be checked; if unavailable, report the concrete target build blocker and preserve independent JVM outcomes.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-source-activation.task.trace.md](001-source-activation.task.trace.md)
  - Value: 7vqEyZLgVd5kgrJl2tCD_x4hRPFzfN9VJo9ItCdYqYE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: -2r7KMOolC1cPN1WoCFZ77HqnivuE_BepccAa2gJKpU