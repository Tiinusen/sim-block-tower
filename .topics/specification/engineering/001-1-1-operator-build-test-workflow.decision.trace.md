# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 13:48:12
  - Trace: [001-1-build-output-boundary.decision.trace.md](001-1-build-output-boundary.decision.trace.md)
  - Origin:
    - [relative](001-1-build-output-boundary.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-05 21:27:35
  - Authors: Forge (ChatGPT)
  - Why: Record explicit Sigma workflow requirements and advance deferred build boundary
  - Summary: Default VS Code workflow and isolated output
  - Status: ready/local

---

# Operator build and test workflow

## Decision

- State: accepted explicit Sigma direction; actual Windows routing and native lifecycle are still unverified.
- Subject: Current default build/test interface and disposable repository output. This decision advances the historical deferred-build/default-test clauses of its Parent; preservation and repository constraints remain in force.
- Ctrl+B means ordinary production Build (not a test mod); Ctrl+V means the currently selected bounded Test. The existing operator VS Code key mappings are expected; provide task definitions and optional user keybinding examples, never silently change user-global preferences. Ordinary builds publish the verified product JAR under `dist/main/mod/`; test work, worlds and evidence exports under `dist/test/`. Both tasks may use independent verification outputs in `dist/test/`. Generated work, caches, downloaded tools and outputs stay under `dist`; no root clutter. `make clean` discards that output only. An existing ordinary historical source/asset is not made disposable by this rule.
- Normal client-test interaction is at most creating one new test world; dedicated-server tests can create the world automatically. Human input beyond that needs a specific reason (for example license consent or actual human observation). Use bounded deadlines for test steps, ordinary shutdown and bounded failure termination, and automatic evidence packaging on reached success/failure paths. Preserve evidence before requesting cleanup; do not make test runs depend on the operator debugging or manually collecting a collection of logs. Build and Test remain distinct; no production test scenario, test-only mod entry or permissive mutation policy.
- No generated ZIPs, jars, caches, world data, large generated blobs or raw routine telemetry in commits. Use small durable receipts and qualified semantic material; transport ZIPs remain outside Git. Existing historical material may only be reduced under the established preservation boundary. No remote commit/push authorization follows from this decision.

## Basis

Sigma explicitly specified Ctrl+B, Ctrl+V, automatic world tests, timeouts, automatic shutdown and easy evidence delivery, a clean root, disposable dist and no ZIP or large blob commits in the current activation conversation. Existing [build boundary](001-1-build-output-boundary.decision.trace.md), [native test lifecycle](../../work/verification-of-historical-evidence/001-16-native-test-lifecycle.evidence.trace.md) and [test discipline](../verification/001-1-test-discipline.decision.trace.md) supply technical limits.

## Consequences

The selected activation smoke is initially an isolated dedicated server with two automatic boots of the same disposable world, so no client world creation is needed. First use may require express Minecraft EULA consent; do not fabricate it. The launcher can fail before native execution and must distinguish that from a test result. Historical headless experiments remain separately callable. The activation build source-identity gate is specific to the current Task, not a permanent ban on future source evolution. The actual Windows toolchain and routing require operator-run evidence. Do not treat script preparation as native PASS.

## Review Conditions

Revisit when a new native test needs human interaction, builds leave dist, an export is too large or fails, a deadline fails to terminate the process, or generated material is staged. Correct the actual launcher or policy owner rather than creating duplicate work instructions.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-build-output-boundary.decision.trace.md](001-1-build-output-boundary.decision.trace.md)
  - Value: F6PDqjk7xRjvCwkhz-QOorJuU6wNXlLamE8E3br1m40

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: pwaKQqZZBLCmH8pEe7Mr0teSIxlSNhxNOqYxVKgchyM