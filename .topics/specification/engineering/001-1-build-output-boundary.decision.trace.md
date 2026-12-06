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
  - Why: Distinguish local migration checks from canonical Core qualification and fail closed under Python optimization.
  - Summary: Build output and repository boundary
  - Status: ready/local

---

# Build output and repository boundary

The operator explicitly requested VS Code compatibility, a Git-friendly source repository and a single disposable output directory. This is repository policy, not game implementation.

## Decision

- State: accepted operator direction; experiment routing partially qualified, main source port deferred
- Subject: One main source tree and disposable build output

- Keep shared editor configuration in `.vscode/`; source, scripts, authored assets and current `.topics/` artifacts can be committed after review. Do not commit generated binaries, package exports, caches, local Minecraft run worlds or logs.
- Route all main builds, dependency caches and run outputs to `dist/main/`; route experiment builds, dependencies, logs and disposable worlds to `dist/test/`. `dist/` is entirely removable; `lib/` is reserved for indispensable non-downloadable compilation inputs. One default VS Code build task and one default test task delegate to `Makefile`. The current `make build` intentionally stops until the main source has been consolidated. `make test` runs the selected historical headless contract (currently guided-lift), not a native Minecraft test. `make clean` removes only `dist/`. Native and Windows build routing are not yet qualified. During candidate preparation, `make verify-migration` is a separate read-only check of local artifact seals, Parent identities, acyclic rooted graph and selected historical source reconstruction; run it before a handoff. It is explicitly a SimBlockTower migration-profile guard, not a generic Tiinex validator. Use the exact carried Core tooling for canonical qualification; a supplemental PASS alone cannot authorize product work. Assertion-based maintained checks refuse Python optimized mode rather than silently bypassing checks. The default build/test tasks are unchanged.
- Use one main project and minimal reusable experiments under `experiments/`; keep experiment-specific evidence beside its code and otherwise indispensable preservation under `experiments/preserved/`. Keep unique image and sound assets under `assets/` pending rights and integration review. Use `source-manifest.json` for machine-readable byte provenance, not another semantic authority. `.topics` owns all decisions, results, reusable lessons and limitations; root README is only an entry point.
- ZIP archives, including `evidence.zip`, are transport or temporary migration inputs and are not committed. Extract and qualify all useful unique material before retiring the originals. Reduce telemetry against its producer and oracle; retain important failures, exact measurements, scope and non-reproducible witnesses, not every routine row. An exact historical source or a verified patch may be cheaper and more useful than full raw output. No future reliance on archived ZIPs to understand current knowledge. The inactive [frozen source transfer](../../../experiments/preserved/frozen-baseline/source-manifest.json) is exactly recoverable for inspection and experimental reproduction (`make test EXPERIMENT=frozen-source`); it is not another active main tree. Active source consolidation/port, actual build routing and implementation remain deferred.

## Basis

Current operator instruction: use VS Code and Git, keep generated builds out of commits, route built files to `dist`, and retain a main project with reusable test learning. The frozen I0.18zk baseline uses separate JVM scripts and native launchers; their existing routes have not yet been converted.

## Consequences

Initial `.gitignore`, editor settings and a scoped clean action can be prepared before migration review. The later source port must inspect and adapt every actual build/test script and qualify output routing, including Windows and native tooling. No game implementation or native build acceptance is implied by this configuration.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-engineering.trace.md](001-engineering.trace.md)
  - Value: cRo_CQPt5FG88h8Dm5eewyjkr1YbaBajZGRFzi3bDNg

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: F6PDqjk7xRjvCwkhz-QOorJuU6wNXlLamE8E3br1m40