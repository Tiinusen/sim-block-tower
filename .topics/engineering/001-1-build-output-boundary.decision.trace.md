# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:48:11
  - Trace: [001-engineering.trace.md](001-engineering.trace.md)
  - Origin:
    - [relative](001-engineering.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 13:48:12
  - Authors: Forge (ChatGPT)
  - Why: Consolidate durable verification or repository semantics without beginning product implementation.
  - Summary: Build output and repository boundary
  - Status: ready/local

---

# Build output and repository boundary

The operator explicitly requested VS Code compatibility, a Git-friendly source repository and a single disposable output directory. This is repository policy, not game implementation.

## Decision

- State: accepted operator direction; implementation of build routing pending
- Subject: One main source tree and disposable build output

- Keep shared editor configuration in `.vscode/`; source, scripts, authored assets and current `.topics/` artifacts can be committed after review. Do not commit generated binaries, package exports, caches, local Minecraft run worlds or logs.
- All supported build paths, including Java core, NeoForge/native adapters and test package creation, must direct generated files to repository-root `dist/`. Put ephemeral Gradle state, compilation outputs, package staging, logs and test-run work beneath that root where the relevant tool supports it. A clean action removes `dist/` without deleting source, accepted evidence or semantic artifacts. Build infrastructure must explicitly enforce routing; `.gitignore` alone does not enforce it.
- Use one main project. A manual test package is a reproducible derived artifact for a specific question with exact source manifest and raw-result export, not a separate permanent source tree. Promote useful selected raw evidence to durable evidence storage with provenance after review; never clean its only copy.
- During migration the exact I0.18zk baseline archive is a local preserved audit reference, not a generated build. It must remain recoverable, but should not be accidentally committed as a redundant complete legacy delivery. Before removal from the carrier or Git-excluded local path, verify external availability and durable reference closure. Original evidence and source snapshots are not automatically disposable just because their extension is ZIP.

## Basis

Current operator instruction: use VS Code and Git, keep generated builds out of commits, route built files to `dist`, and retain a main project with reusable test learning. The frozen I0.18zk baseline uses separate JVM scripts and native launchers; their existing routes have not yet been converted.

## Consequences

Initial `.gitignore`, editor settings and a scoped clean action can be prepared before migration review. The later source port must inspect and adapt every actual build/test script and qualify output routing, including Windows and native tooling. No game implementation or native build acceptance is implied by this configuration.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-engineering.trace.md](001-engineering.trace.md)
  - Value: oOHcW0JYvijZcNwgR2dRCg1BW9n9wjtej62tpxvrjOI

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: cTv1OZ7IBLY87UPzpcjyA6xV1sOVO4POKbynw34k2xM