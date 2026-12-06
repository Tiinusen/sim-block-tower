# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-06 22:12:43
  - Trace: [002-1-1-reduction-source-disposition.decision.trace.md](002-1-1-reduction-source-disposition.decision.trace.md)
  - Origin:
    - [relative](002-1-1-reduction-source-disposition.decision.trace.md)
- Current
  - Current Schema: [tiinex.feedback.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/feedback/tiinex.feedback.v1.schema.md)
  - Created At: 2026-12-06 22:12:47
  - Authors: Forge (ChatGPT)
  - Why: Preserve the exact publication and reduction blocker under the tooling feedback process
  - Summary: Anchor: Reduction Source Context rejects verified non-Tiinex GitHub owners
  - Status: ready/local

---

# Forge → Anchor — Reduction Source Context rejects valid published repository owners

## Feedback Target

- Target: Tiinex Reduction Source Context authoring and recovery contract; Core 0.60.0, composition `e5dc8bdb712db01f3266e50e8dd5edbc81100fa3f28fd839eb922dab79e9d584`. Addressed to Anchor for maintainer disposition.
- Scope: Real consumer Workspace `sim-block-tower`, published Git repository `Tiinusen/sim-block-tower` (not a Tiinex-owned repository).

## Observed Signal

Sigma published Major 005 as commit `26a273deea5a67fdd98c7ac30c276f88e58887d8`. All 17 original architecture artifacts and three related control artifacts match the exact commit-pinned Git blob identity. A new Reduction preflight rejects the true owner in its Source Context even though both the source bytes and the declared integrity value are available.

## Source

[Observed qualified evidence](002-1-published-reduction-source.evidence.trace.md), [exact preflight input and output](002-1-reduction-source-preflight.json), [published identity mapping](002-1-architecture-cutover-map.json). The shipped `runtime/src/tooling/portable/reduction/reduction.sourceContext.js` GIT_SOURCE regex hard-codes `https://github.com/Tiinex/`. Read-only inspection of the Core default branch found the same regex, blob `9d0976139f7a629d666dff3cad782af24ba0447f`.

## Interpretation

A consumer repository can legitimately reside outside the Tiinex organization; requiring the organization name makes real immutable sources unrepresentable in the maintained Source Context shape. The authoring failure `portable.cli.author.reduction-source-context.invalid:line-6-unrecognized-source,line-7-orphan-integrity,no-qualified-locators` is reproduced. An isolated syntax-only owner substitution to Tiinex passes but would refer to a nonexistent repo; it is a discriminator, not a workaround or published claim. This is separate from semantic destructive eligibility and from any apply capability.

## Feedback Received

Expected: `Source Context` represents the verified exact repository owner/repo/commit/path and qualified self digest under the correct Workspace group, including independently owned consumer Workspaces. Request a maintained owner-general source grammar and explicit repository-to-Workspace mapping policy, consistent across schema note, authoring, composition/recovery and eligibility; retain fail-closed immutable commit, exact path/label, source integrity, real identity and group checks. A repository-name match alone must not silently authenticate an arbitrary Workspace. Suggested regression: accept a qualified `Tiinusen/sim-block-tower` source; reject wrong Workspace binding, mutable branch, malformed permalink, incorrect digest/identity, missing Parent closure. No loosened destructive eligibility or auto-delete requested. If an existing supported path is intended, please identify the exact qualified contract and operation instead.

## Disposition

- State: PENDING_TRANSFER / pending maintainer response. Material tooling blocker. No remote mutation, validator patch, invalid Reduction retained or operative source retirement.
- Local decision: [Disposition](002-1-1-reduction-source-disposition.decision.trace.md). Continue independent product work and non-destructive content review. Reproduce once against a qualified replacement before resuming the cutover. No need for Sigma to recommit the same Major 005 sources.
- Requested response: Anchor's maintained source-contract/creation/recovery resolution and exact replacement capability/version, including whether separate destructive apply is supported.

## Limits

This reports an actual authoring grammar rejection and an isolated syntax test. It does not claim delivery, upstream acceptance, an exact source qualification from syntax alone, destructive eligibility or a complete architecture reduction.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [002-1-1-reduction-source-disposition.decision.trace.md](002-1-1-reduction-source-disposition.decision.trace.md)
  - Value: 6ZMdJIQ-hJBfs517t1x3KLAspr4rtkyy_uqOT8nNBoo

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: No2Wb6dy-mfY6XKcqW8UVWPMOLWe9kdkFbrGpR4M4GU