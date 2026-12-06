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
  - Created At: 2026-12-03 15:23:34
  - Authors: Forge (ChatGPT)
  - Why: Retire published non-semantic migration administration after explicit adoption; retain external and frozen recovery
  - Summary: Exact historical source recovery and evidence retention
  - Status: ready/local

---

# Exact historical source recovery and evidence retention

## Decision

- State: accepted operator direction; migration acceptance remains separate
- Subject: Preserve useful technical meaning without permanent delivery-archive dependency

- `.topics` owns the current semantic model. Each rule, shared contract, open question and evidence claim has one governing owner; other artifacts consume that owner rather than maintaining another version. Preserve applicable source as active source, minimal experiments or exact source patches, not a second production tree. Code and evidence material support implementation, reproduction and investigation, not a competing semantic authority.
- Preserve exact source identity and member locators where provenance or reproduction needs them. [Source provenance](../../../experiments/preserved/source-provenance/source-members.json) identifies the original baseline and referenced historical members. Historical locators are citations and exceptional recovery handles, never ordinary work instructions.
- Reduce telemetry with knowledge of its producer and final acceptance oracle. Count distinct scenario identities rather than repeated result rows; distinguish provisional PASS before cleanup from final results, model/JVM from native execution, and one participant's repeated trips from simultaneous distinct participants. Preserve meaningful negative observations even where an experiment can be rerun. Rerunning source is not proof of an identical stochastic native result. Use `experiments/<experiment>/evidence/`, or `experiments/preserved/<subject>/` only where there is no natural experiment owner.
- The eight historical part archives may remain with Sigma as an external reserve for exceptional future investigation. They do not need to be copied into the repository or carried to every Forge. The goal is to preserve useful knowledge and necessary material, not every repeated historical document, obsolete implementation, checksum list or generated delivery output. The temporary migration review registers have served their bounded purpose; recover their exact 15 files only when needed from the [published pre-adoption tree](https://github.com/Tiinusen/sim-block-tower/tree/70833ca76518abb2a035a6fbcc9751cbf26094cd/sources/adoption). Do not carry them in the active working set or create permanent administrative review history. Material that is only useful for reconstructing old history can stay in the external reserve. Missing originals must not be described as examined.
- The inactive [frozen source transfer](../../../experiments/preserved/frozen-baseline/source-manifest.json) reconstructs all 329 original KALLKOD members and 328 original checksum entries. `make test EXPERIMENT=frozen-source` restores them in disposable dist/test. This is not active product source, a build or semantic acceptance. The [migration acceptance](../verification/001-2-migration-acceptance.condition.trace.md) is satisfied; preserve the immutable reusable code/assets and actual evidence through the subsequent source/build boundary.

## Basis

Sigma's archive-retirement, low-bloat and single-semantic-authority requirements, including the explicit clarification that parts 1–8 will remain available externally if exceptional recovery is necessary. The inherited historical recovery contract requires useful knowledge and relevant witnesses to survive, not wholesale import of delivery archives.

## Consequences

Do not commit historical packages or require routine external archive recovery. The 15 non-artifact temporary adoption files are retired from active use after acceptance, with exact recovery from the verified published tree; no semantic artifact is deleted or destructive Reduction eligibility asserted. The [adoption Decision](../verification/001-2-1-1-sigma-adoption.decision.trace.md) owns the accepted residual uncertainty. Keep meaningful reproducible witnesses and exact provenance where useful; do not lose an unreviewed material obligation or the sole useful witness. Archive retirement from active use is distinct from destruction, and product work remains governed by the shared gate.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-engineering.trace.md](001-engineering.trace.md)
  - Value: cRo_CQPt5FG88h8Dm5eewyjkr1YbaBajZGRFzi3bDNg

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 84dWENACZLyPqkXKJtPYm9ohw9LaoMrXzlbWr6gmoJw