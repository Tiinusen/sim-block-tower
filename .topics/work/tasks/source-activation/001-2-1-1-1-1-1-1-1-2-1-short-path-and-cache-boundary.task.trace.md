# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 02:46:44
  - Trace: [001-2-1-1-1-1-1-1-1-2-sigma-v3-build-result.evidence.trace.md](001-2-1-1-1-1-1-1-1-2-sigma-v3-build-result.evidence.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-1-1-2-sigma-v3-build-result.evidence.trace.md)
- Current
  - Current Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 02:46:46
  - Authors: Forge (ChatGPT)
  - Why: Respond to the measured v3 build and audit failure
  - Summary: Short paths, exact runner identity and cache decision
  - Status: ready/local

---

# Shorten build paths and prepare a bounded dependency cache decision

## Objective

Use the actual v3 Windows receipt to correct the runner's fragile classpath audit and prevent confusion with an older runner. Preserve the latest focused v4 changes. Determine the shortest defensible path toward historical BAT-level experiment startup, without changing production code or silently overriding the accepted disposable-output convention.

## Done Criteria

- Re-ground and audit the exact v3 result, retain the successful target compilation and 52/54 Windows Foundation result under the actual v3 Handoff; do not claim v4 execution.
- Prepare shorter disposable Gradle home and run paths; identify classpath failures individually (missing/inaccessible, escape, non-regular file, non-JAR) with lengths. Preserve hash/containment checks and compiled dependency/DAG and two-boot lifecycle oracles. Show exact runner version and source identity at startup; detect stale executable versus newly applied VS Code task where possible.
- Verify locally using the actual returned candidate JAR, positive and negative path/identity controls, focused Test routing and strict Build. No claim of Windows path fix or native success before actual target evidence.
- Assess the old BAT recipe and actual NeoForm timing. Prepare a narrowly bounded persistent tool/dependency cache option only; default remains disposable until Sigma explicitly accepts the cache exception. Retain all actual project output and evidence in freshly cleaned dist. Do not request another expensive Windows run before cache disposition.

## Scope

Build and selected test tooling, technical decision preparation and evidence only. No product or observer source changes, no persistence guarantee changes, no historical source mutation, no remote mutation. The actual Windows classpath failure predicate and warm-cache timing are unverified. Full Foundation gate and native lifecycle remain open.

## Dependencies

- [Actual returned Windows result](001-2-1-1-1-1-1-1-1-2-sigma-v3-build-result.evidence.trace.md)
- [Focused candidate](001-2-1-1-1-1-1-1-1-1-1-1-focused-candidate.evidence.trace.md)
- [Focused test Task](001-2-1-1-1-1-1-1-1-1-1-lean-native-experiment.task.trace.md)
- [Current output boundary](../../../specification/engineering/001-1-1-1-1-clean-and-focused-test.decision.trace.md)
- [Historical lifecycle](../../verification-of-historical-evidence/001-16-native-test-lifecycle.evidence.trace.md)
- [Operator evidence process v2](../../../processes/operator-evidence/001-operator-evidence-process.trace.md)

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-1-1-1-1-1-1-1-2-sigma-v3-build-result.evidence.trace.md](001-2-1-1-1-1-1-1-1-2-sigma-v3-build-result.evidence.trace.md)
  - Value: YrnCRCHqdFMozfns3OndEjlJqWh25F3A5JGdK4nvTT4

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 5tHvarl4K_-gwv31FU1LhujZ-5QLXBwMY3E5uNsJ60k