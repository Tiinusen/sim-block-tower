# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-05 19:39:16
  - Trace: [001-1-build-and-regression.task.trace.md](001-1-build-and-regression.task.trace.md)
  - Origin:
    - [relative](001-1-build-and-regression.task.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 12:57:55
  - Authors: Forge (ChatGPT)
  - Why: Record every active JVM invocation and retain the independent Windows blocker
  - Summary: Fresh exact local Foundation baseline
  - Status: ready/local

---

# Fresh exact active Foundation baseline – local scope

## Supported Claim Or Question

- Supported Claim Or Question: Does the unchanged current active source/test tree still satisfy the strict local JVM regression before independent transport diagnosis?
- Evidence Role: Current exact active-source local build and regression receipt; no new native run.

## Provenance

- Known Source: The preceding qualified progress checkpoint; exact [active Foundation runner](../../../../scripts/run_active_foundation.py), original [frozen manifest](../../../../experiments/preserved/frozen-baseline/source-manifest.json), current canonical tree, actual execution in a clean local working copy.
- Preservation Basis: [Full structured runner receipt](001-1-3-local-foundation-baseline.json) contains 177 input hashes, both compile commands/results, all 54 invocation outputs, runtime/compiler and negative control. The historical source/fixture evidence remains unchanged.
- Provenance Limits: Linux OpenJDK 21.0.12.1, not Windows JDK25, native adapter compilation not run here. Initial host Python startup emitted an unrelated spreadsheet-runtime warning before runner execution; no assertion/Java suite was bypassed; final process exit 0. No repeated run.

## Evidence Material

- local-baseline
  - Material: [Full receipt](001-1-3-local-foundation-baseline.json)
  - Material Kind: Actual clean active-source execution.
  - Description: `python -B scripts/run_active_foundation.py` verified frozen source identity, 94 Foundation and 56 test Java sources compiled in separate class directories with --release 21; all 54 invocation exit codes were 0 including HeadlessSaveSuite and HeadlessIntegrationSuite. ArchitectureGate and SourceMetrics both passed; introduced Foundation-to-test dependency negative control was rejected as intended. All 121 production source/resource inputs included in receipt, with adapter/resource membership validation only. Final runner exit 0; ACTIVE_FOUNDATION_JVM_PASS; NATIVE_NOT_RUN. No active source or test edit.
- gate-boundary
  - Material: [Windows disposition](../windows-durability/001-1-2-capability-blocker.evidence.trace.md), [native build and manual client result in existing activation lineage](001-source-activation.task.trace.md), [transport diagnostic](../transport-stability/001-1-boarding-expiry-diagnosis.task.trace.md).
  - Material Kind: Scoped interpretation.
  - Description: Fresh local baseline satisfies the local JVM prerequisite for independent local transport diagnostic work only. Strict Windows regression remains open at managed offline rotation, and new production source identity update mechanism is still needed before behavior changes; do not claim parent build/regression complete. Prior native v9/v10 scoped evidence remains separate. Current runner intentionally enforces the frozen identities, hence later changed product verification must use a reviewed identity scheme distinct from immutable migration validation.

## Preservation And Fidelity

- Preservation State: Entire structured receipt retained; generated classes, temporary worlds and disposable logs not transported.
- Fidelity Notes: All 54 invocation results retained, positive and negative controls distinct. Host startup warning noted above; no effect observed on suite outcomes.
- Known Losses: No new native binary, full process stdout outside structured receipt, Windows or power-loss evidence.

## Interpretation Limits

- Does Not Prove: Full Windows Foundation PASS, transport causal fix, new native build, M1.2 acceptance.
- Must Not Be Treated As: a change to the full product verification gate.
- Not Yet Used As: authorization for a speculative production change.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-build-and-regression.task.trace.md](001-1-build-and-regression.task.trace.md)
  - Value: -2r7KMOolC1cPN1WoCFZ77HqnivuE_BepccAa2gJKpU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: bCrP7dV04R2-Vse5osltWo7rqWpPgUIdhO48Qxe-w4Q