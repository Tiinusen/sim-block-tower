# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-05 21:27:35
  - Trace: [001-1-1-operator-build-test-workflow.decision.trace.md](001-1-1-operator-build-test-workflow.decision.trace.md)
  - Origin:
    - [relative](001-1-1-operator-build-test-workflow.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-05 22:06:30
  - Authors: Forge (ChatGPT)
  - Why: Correct observed operator workflow friction; retain dedicated classloading as a separate obligation
  - Summary: Selected integrated client test and visible disposable evidence
  - Status: ready/local

---

# Selected activation Test: integrated client and visible disposable output

## Decision

- State: accepted working direction from Sigma; target execution remains unverified.
- Subject: Revise only the selected activation-test route and IDE output visibility in the Parent [operator workflow](001-1-1-operator-build-test-workflow.decision.trace.md). Other Build/Test, preservation and Git constraints remain in force.
- Ctrl+B continues to build the ordinary production JAR, without test code. Ctrl+V now builds and inspects that exact product candidate and launches a separately staged test-only NeoForge observer in an isolated client, not a dedicated server. The observer does not open a second product runtime, set game rules, register production profiles or write game state. Create ONE new Creative Superflat world (any name) at the first launch. Do not interact thereafter. After normal shutdown and actual first-session journal/marker verification, automatically reopen the same disposable save; reject any other world. Dedicated-server classloading remains an unclosed verification obligation, not a claim satisfied by the integrated client or a mandate to obtain extra license consent now.
- Apply the established [native launch recipe](../../work/verification-of-historical-evidence/001-16-native-test-lifecycle.evidence.trace.md): separate game directory, exact pinned build inputs, session-qualified request/claim/terminal markers, guarded environment, bounded progress, normal client stop, actual process exit plus independent persisted evidence. A failed stage must not authorize the next boot. On timeout ask the isolated client to stop normally; use bounded process-tree termination only if graceful stop fails, classify as failed/incomplete, never as clean shutdown.
- `dist/` must be visible in VS Code but Git-ignored and excluded from search. All generated work is disposable. A new verified test result is published to `dist/test/SBT-ACTIVATION-LATEST.zip` atomically, retaining its original per-run ZIP. Print the actual absolute return path. On latest-copy failure print the verified original; on ZIP-export failure explicitly report raw diagnostics and do not request an older latest result. No ZIP, generated cache or large blob is committed.

## Basis

Sigma's Windows attempt using Ctrl+V reached the old dedicated-server EULA gate, then reported `Minecraft EULA not accepted; native test not started` and printed a result path that was not visible in VS Code. This is operator-reported screenshot evidence, not a native product failure or proof of the ZIP's bytes. The old launcher and `.vscode/settings.json` in carrier 004-1-1 confirm the consent gate and explicit `**/dist` hiding rule. The established client startup method and both 00-START-K3-WINDOWS.bat variants already exist in the migration. No part archives need recovery for this change.

## Consequences

The previous implementation choice of a dedicated server for the selected default Test is superseded; no consent is fabricated or written. Separate future dedicated-server verification requires explicit lawful setup when relevant. The previous screenshot exposed a source-grounding and operator-interface defect, not a change of product authority. Apply the [role retrospective convention](../../roles/001-3-role-retrospective.decision.trace.md): check governing native recipes before changing operator workflows; keep Forge accountable for preparation and audit. No new role or Process is necessary for this correction. The actual first Windows client run is still required; an unexecuted candidate or locally tested harness is not native PASS.

## Review Conditions

Review after first actual Windows build/client return or if world creation, restart, timeout, normal shutdown, result export, or output routing fails. Use qualified migrated evidence before external historical archives; if a material gap requires exceptional archive recovery, incorporate useful exact source and its semantic interpretation under the owning artifact.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-1-operator-build-test-workflow.decision.trace.md](001-1-1-operator-build-test-workflow.decision.trace.md)
  - Value: pwaKQqZZBLCmH8pEe7Mr0teSIxlSNhxNOqYxVKgchyM

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: fveyR6xqcUT7AIbGpGn5BV_gKkvdsNSiDwgLmGXLyIs