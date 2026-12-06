# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 19:04:01
  - Trace: [001-7-1-current-specification-and-evidence-budget.decision.trace.md](001-7-1-current-specification-and-evidence-budget.decision.trace.md)
  - Origin:
    - [relative](001-7-1-current-specification-and-evidence-budget.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 21:53:05
  - Authors: Forge (ChatGPT)
  - Why: Record Sigma explicit publication signal and unblock immutable pre-reduction sources
  - Summary: Stable carrier Major as publication checkpoint
  - Status: ready/local

---

# Stable carrier Major as publication checkpoint

## Decision

Sigma's carrier convention is explicit: Forge advances to the next available carrier Major when a stable working state is ready for Sigma to commit; a long continuation suffix identifies ongoing, not yet stabilized work. Use the actual observed same-prefix namespace and qualified Major allocation, not an arbitrary renamed continuation. Signal the exact scope of stability and outstanding gates. Major is not a declaration that all milestones or the entire product are accepted, nor proof that Sigma has published the bytes.

For reductions that require immutable published source references, prefer a meaningful stable pre-reduction publication checkpoint over prolonged attempts to find unpublished revisions in Git. Ask for the publication through that Major carrier; establish the actual commit and verify the exact source identities through read-only retrieval before destructive reduction. A publication request never authorizes Forge to mutate the remote repository.

## Basis

Sigma explicitly clarified the Major convention after the architecture reduction was blocked on exact published source identities. The [first reduction](../../reductions/001-architecture-baseline.trace.md) retains the original architecture Decisions and declares its consolidated reading provisional. The stable pre-reduction checkpoint preserves those source bytes and the compact evidence retention pilot; publication enables their subsequent exact immutable references.

## Consequences

Advance Major only at an identified stable boundary and explain why a commit is useful. Preserve original sources until operative equivalence, surviving dependency closure and destructive eligibility are qualified. After publication independently establish the exact commit and source bytes. Do not equate transport Major, publication or mechanical integrity with semantic acceptance or product verification. Continue ordinary work in the existing carrier lineage between meaningful stable boundaries.

## Review Conditions

Revisit if the observed carrier namespace conflicts, the committed source bytes differ, the archive cannot be recovered, or the checkpoint is not actually stable enough for its declared purpose. Do not invent immutable source links or silently advance a Major to hide incomplete work.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-7-1-current-specification-and-evidence-budget.decision.trace.md](001-7-1-current-specification-and-evidence-budget.decision.trace.md)
  - Value: XPA5Lu7QNiJwU50HUHtO2a4C2VfWJwPdhOh1wOU8uOI

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 8pnJv1ADGjZSXRZfZfKihKXgW6GDQXTKCNyobzAaYZ0