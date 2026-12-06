# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 04:21:33
  - Trace: [001-1-1-1-1-1-1-standard-gradle-home.decision.trace.md](001-1-1-1-1-1-1-standard-gradle-home.decision.trace.md)
  - Origin:
    - [relative](001-1-1-1-1-1-1-standard-gradle-home.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 04:48:11
  - Authors: Forge (ChatGPT)
  - Why: Sigma requests production/manual Build and swappable Test
  - Summary: Manual production client and selected native test
  - Status: ready/local

---

# Separate ordinary manual play, selected experiment and strict verification

## Decision

- State: explicit Sigma direction for ordinary manual whole-mod Ctrl+B and independently swappable active Test; Forge bounded implementation choice below. Actual new candidate Windows execution pending.
- Ctrl+B builds and inspects the ordinary production JAR, then opens a disposable production-only Minecraft client for operator-directed play. No test observer, test-control files, automatic world creation, automatic exit or automatic restart. No artificial timeout on operator play; all preparation steps remain bounded. User closes the client normally; logs are exported when it exits. No existing user save is touched. Product JAR remains in `dist/main/mod/` and the manual game directory in `dist/main/`. This is a scoped development action, not release acceptance.
- Ctrl+V runs exactly one explicitly selected experiment/test/suite. A small versioned selection file identifies the active native scenario; a registry binds each known scenario ID to its isolated source and execution entry. Unknown or invalid selection stops before cleaning or launch. New scenario definitions must own their own oracle and limits. Do not execute other scenarios implicitly or load their test mods into product builds. Initial selected scenario remains the demonstrated lifecycle smoke.
- Preserve the strict full Foundation/regression and preservation gate as a separate explicit `make verify-product` / runner `--mode build` action. It remains mandatory for full activation/product acceptance; default manual Build and scoped Test report NOT_RUN for checks they skip. Retain the actual compile, exact JAR and compiled dependency/Foundation architecture checks in both default actions.
- Retain standard Gradle wrapper, ordinary Gradle user home and Foojay toolchain resolution from the Parent, not new cache repair. Keep all project outputs and saves disposable, cleaned at next default action, and Git-ignored. No game semantics, feature enablement, remote mutation or approval of product acceptance follows.

## Basis

[Actual Sigma v9 result and new direction](../../work/tasks/source-activation/001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-1-1-1-1-1-1-1-1-1-1-1-sigma-v9-pass.evidence.trace.md) demonstrates both boots, automatic exit, preferences and same-save restart. Sigma explicitly asks for swappable active tests and production/manual Ctrl+B rather than a mega-suite. The two Windows managed-headless failures are still open; gating free play on them would prevent the requested development action. Strict product verification is retained as a distinct explicit command, not weakened.

## Consequences

New test scenarios can be registered independently, with selection and exact sources recorded in receipts. Manual client launches the exact inspected ordinary JAR in a separate launcher project with no test observer. Only the currently activated production features are available; this is not a claim that all historical gameplay has been composed. Manual worlds are disposable and cleared by the next default action. Keep needed evidence before rerunning.

## Review Conditions

Verify the manual client loads only the intended mod, permits operator-controlled play and normal exit. Verify selected test regression against the already demonstrated v9 behavior and verify that changing selection cannot execute an unselected test. Do not infer native outcomes from local runner controls. Do not close Foundation or dedicated-server gates from manual use.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-1-1-1-1-1-standard-gradle-home.decision.trace.md](001-1-1-1-1-1-1-standard-gradle-home.decision.trace.md)
  - Value: LTdLwrnHw0niY2jt8HkR5MMhFsbKNIq2WQmJJ5N8svw

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 1AMVr66AsrkY5Q-2U-gk5uyDA0ZCCXvmLSHJYs83iSg