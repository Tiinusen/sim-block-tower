# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-07 03:08:30
  - Trace: [002-1-1-1-interactive-mobility-profile.evidence.trace.md](002-1-1-1-interactive-mobility-profile.evidence.trace.md)
  - Origin:
    - [relative](002-1-1-1-interactive-mobility-profile.evidence.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-07 11:21:12
  - Authors: Forge (ChatGPT)
  - Why: Sigma clarifies current playtest dispatch
  - Summary: Ctrl+B human play and Ctrl+V verification
  - Status: ready/local

---

# Ctrl+B selects human play; Ctrl+V selects automated verification

## Decision

Apply Sigma's explicit distinction: Ctrl+B is the entry for ordinary production play or the currently selected bounded human playtest, Ctrl+V for the currently selected automated test. Forge owns the concrete tracked selection; Sigma should not navigate task menus for a current playtest. For the actual interactive mobility transfer, make the existing exact `mobility-playtest --candidate mobility-response` task the sole default build task. Retain the production-only launcher as the named Build main mod task and `make build`; the production source identity and strict verification are unchanged. Restore ordinary production as the default after audit unless a new explicit playtest is selected. An automatic technical gate intrinsic to a human playtest does not make it the default automated test.

## Basis

Sigma's current correction distinguishes playtests/production from automatic tests. The earlier [manual and selected test decision](../../../specification/engineering/001-1-1-1-1-1-1-1-manual-client-and-selected-test.decision.trace.md) remains valid for ordinary production mode, but its fixed Ctrl+B default is refined here. The [prepared playtest evidence](002-1-1-1-interactive-mobility-profile.evidence.trace.md) already qualifies the bounded candidate/model, not a native result. [Task config](../../../../.vscode/tasks.json), [host checks](../../../../scripts/activation_checks.py) and [instructions](../../../../experiments/capacity-and-shared-support/diagnostics/interactive-mobility/README.md) implement the narrow change. Both focused keybinding/recipe tests pass; full host run 55/56 with the unchanged two-second live-output heartbeat test timing out, also in isolation. Migration preservation checks pass. No timing threshold changed. No new native run, no candidate source change.

## Consequences

Ctrl+B in the supplied playtest carrier explicitly selects the same finite three-boot runner and exact overlay as the former named task; Ctrl+V remains transport-integration with no overlay. Ordinary production remains available separately with exact prior command. Retain the one host lock and failure export, candidate guards and capacity gate; only the task dispatch changed. This does not land the candidate or establish product acceptance. Formal bounded operator transfers use the existing transfer transition, not pointerless checkpoints.

## Review Conditions

Verify the actual selected command and runner at operator launch; retain partial/failed output and do not request duplicate runs. After result audit, restore production default or declare the next bounded playtest and select it explicitly. Investigate the pre-existing timing-sensitive host check independently if it affects actual execution; do not call the whole host suite green from this run.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [002-1-1-1-interactive-mobility-profile.evidence.trace.md](002-1-1-1-interactive-mobility-profile.evidence.trace.md)
  - Value: OVLSYAc08RxAbNABc8f_LlGmn12u8oT5f_X2-9DLbTU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: VQuy-kcVlQGwmh374F2UwvRXERPR2telKb0Mv0_iAbw