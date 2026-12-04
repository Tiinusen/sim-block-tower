# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:47:16
  - Trace: [001-verification.trace.md](001-verification.trace.md)
  - Origin:
    - [relative](001-verification.trace.md)
- Current
  - Current Schema: [tiinex.condition.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/knowledge/condition/tiinex.condition.v1.schema.md)
  - Created At: 2026-12-03 13:47:20
  - Authors: Forge (ChatGPT)
  - Why: Clarify distinct inactive source transfer, semantic acceptance and retirement boundaries.
  - Summary: Semantic migration acceptance
  - Status: ready/local

---

# Semantic migration acceptance

## Condition Identity

- Condition Name: Semantic migration review gate
- Condition Kind: prerequisite
- Condition State: not-evaluated
- Canonical Identifier: simblocktower.continuity.semantic-migration-acceptance.v1

## Condition Statement

- Condition: The complete inherited requirement, technical design, implementation knowledge, evidence and other relevant documentation has been extracted into correctly related, current English Tiinex artifacts; common semantics are consolidated without losing detail, contradictions are explicitly resolved or retained as open, all source clauses are accounted for, and prior conversation reviewers have approved that nothing material is missing. All historical delivery archives must be dispensable: unique useful code, assets, reduced evidence and semantic lessons are preserved without routine archive lookup, and discardable output is excluded from Git.
- Plain-Language Meaning: The old documents cannot be retired as active authority, development Tasks cannot be created under `work`, and actual product implementation cannot begin until the operator's independent review boundary is satisfied. Retain the original inputs until their useful content is independently accepted as preserved; archive retirement requires explicit closure of the useful-content disposition, not just external recoverability.

## Evaluation Boundary

- Evaluation Scope: One complete SimBlockTower migration from I0.18zk; compare the exact frozen archive and subsequent explicit owner decisions with the current Tiinex semantic model.
- Inputs Needed: Exact original I0.18zk and historical inputs held temporarily by migration reviewers (not tracked Git material), [source identities](../../experiments/preserved/source-provenance/source-members.json), exact source manifests, [temporary archive-member triage](../../sources/adoption/archive-member-triage.json), [candidate range map](../../sources/adoption/first-pass-source-map.csv), [source section inventory](../../sources/adoption/source-section-inventory.csv), explicit disposition for every material clause, review of shared definitions/relations and conflicts, qualified artifact and Parent integrity, including explicit rooted acyclicity and local-link verification (`make verify-migration` is a supplemental read-only check; portable namespace qualification alone does not establish this), previous-conversation review and applicable operator acceptance. Current incomplete candidate map is not sufficient coverage evidence. The archive-family inventory, source and asset manifests, producer-aware evidence reductions and negative observations require review. The inactive [frozen source transfer](../../experiments/preserved/frozen-baseline/source-manifest.json) reconstructs all 329 original KALLKOD members and their source/resource identities without enabling a product build. Verified transfer is not new gameplay implementation, semantic acceptance or permission to delete the original material. Active source consolidation, target build/resource closure and destructive retirement remain distinct from the semantic review gate; no product implementation is authorized.
- Evaluation State: not-evaluated

## Branch Outcomes

- If Satisfied: Treat the reviewed artifacts as the active semantic representation, retire the superseded source documents from active maintenance using qualified reduction where applicable, remove temporary migration maps and source links once review is closed, establish Project-descended epics/milestones and bounded Tasks under `work`, then resume authorized product work.
- If Not Satisfied: Continue only documentation migration, source reconciliation and explicitly authorized repository preparation; preserve the legacy governing documents and no development Tasks or actual implementation.
- If Unknown: Do not assume acceptance; preserve exact source and missing-review status. Ask for review only after complete material is prepared, not for routine technical steering.

## Interpretation Limits

- Currentness: This condition records its evaluation at creation, not all future evaluations. Record a qualified successor with independent review and operator acceptance before treating this gate as satisfied. Resolve that evaluation lineage; do not rewrite all dependent Decisions or infer acceptance from the newest file.

- Does Not Prove: Full migration, retirement eligibility, authorization to delete source bytes, a closed product milestone, or implementation permission merely because artifacts validate.
- Must Not Be Inferred: Technical takeover approval from the earlier grounding audit is approval of the new semantic migration. They are separate gates.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](001-verification.trace.md)
  - Value: 2_ENtpWXnuzu0lGYQ5BBnHvFxYDSSnj-lq_M0RynLVM

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: zU3NuHRrKrvJrt3A1LYDi0RxWnDga81uaro-Ud72j8o