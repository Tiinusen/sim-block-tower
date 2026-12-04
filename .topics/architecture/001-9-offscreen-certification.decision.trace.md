# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:43:44
  - Trace: [001-architecture.trace.md](001-architecture.trace.md)
  - Origin:
    - [relative](001-architecture.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:05:19
  - Authors: Forge (ChatGPT)
  - Why: Consolidate exact historical delivery plans and clarify player-facing purpose, evidence and decision boundaries; no new implementation.
  - Summary: Logical completion certificates and distinct physical receipts
  - Status: ready/local

---

# Logical completion certificates and distinct physical receipts

A tower should keep developing while nobody is nearby. That does not mean an absent Minecraft room can be assumed to have been safely built, visited or repaired. This contract defines when logical completion may legitimately support later operation and when real-world proof is still required.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Logical completion certificates and distinct physical receipts

- Selected static method separates ManagedRegionCertificate (revocable revision-bound domain mandate), OperationalCommissionReceipt and WorldEffectReceipt for same underlying Plan/OperationId. A certificate is not an observed block or body. Must specify global owner/cells including protected AIR, blockentities/service points, routes/support, prior actual snapshot/known inputs, correct plan/claim, legitimate purchase/material/work schedule, control of permitted mutation paths, rejoin boundary, body/dynamic vanilla/visibility policy. Unknown or partially loaded dependencies → ineligible, not guessed permission.
- WORK_IN_PROGRESS + PENDING/PARTIAL: planning/work only. LOGICAL_WORK_DONE without certificate + PENDING_UNLOADED: no new operational credit. CERTIFIED_LOGICAL_COMPLETE + PENDING_MATERIALIZATION: only approved logical follow-on effects of an explicitly accepted product profile, otherwise disabled. Physical readback → PHYSICALLY_VERIFIED without redoing work, commission or revenue. INVALIDATED/CONFLICT/QUARANTINED blocks future dependent operation; preserve foreign blocks/prior log, no speculative compensation or new credit.
- Legitimate edit AFTER safe rebind is new input, invalidates affected cells and routes through ordinary damage/work/maintenance, no stale replay erasing it. Unknown conflict BEFORE safe rebind invalidates certificate assumptions. Read entire dependent volume before write; preserve conflict, halt only related materialization/business gate. If it already created economic effects, that is a negative counterexample to the authority method, not fixed by later readback.
- Access channels closed from registration before arbitrary first callback order; short local managed-cell MaterializationBarrier during reconciliation only, release after verified rebind. Normal legal player/world edits allowed outside fence. No general immunity, force-load, or static fixture pretending to prove active body safety.
- A1.11 sand probe falsified player-only claims/fences: ingress may originate outside target list. Require dependency-closed verification volume (target and protected air, neighbor/gravity/fluid/piston/explosion/redstone/door/BE/route/support dependencies and permitted ingress); finite halo alone is no guarantee. Actual product profile activation requires full current proof from last safe loaded observation through true unload, partial load and first tick. CERTIFICATE_INELIGIBLE local pending before revenue is a safe fallback, NOT accepted solution to product parity.
- Mandatory G-U0 before offscreen commissioning: representative functional room with real door/service/route/support and at least two chunks; actual legal player edits and relevant natural dynamic mutations, identical legitimate inputs/ticks loaded versus truly unloaded; attempt to falsify certificate before rejoin fence. Require real room commission, identical legitimate income IDs/times, no fake world receipts, correct materialization, preserve foreign block and later legal edit. If method cannot guarantee this, stop activation and reconsider it before dependent implementation. No third static pair, disguised income, retrospective compensation or blanket wait as product parity solution.

- Historical I0.17f plan explicitly distinguished actual external vanilla events from counterfactual events that would have occurred if an absent chunk had ticked. It recommended the former as an interpretation, not a new approved game rule. Compare equal legitimate actual inputs/ticks; retain known earlier input effects, including support removal, and do not invent a hypothetical physical mutation or discard already scheduled latent input as harmless. Pending block/fluid ticks, moving/falling entities and other external dependencies may falsify closure before exposure. If the eventual method cannot satisfy D1/A1.12 with ordinary free vanilla play, expose the exact contradiction and obtain a product decision rather than silently relaxing parity. This is an historical design boundary, not evidence that the present method resolves it.

## Basis

A1.12 §§11.9,13.2–13.3,15.1. Static A1.11 method PASS_SCOPED; newer K3 evidence adds bounded ingress/storage, not universal room closure. [Chunk lifecycle](001-8-chunk-lifecycle.decision.trace.md) supplies physical readiness.

## Consequences

M2 owns representative closure proof. M1 must not activate unsupported offscreen effects or design a second logic path. Existing proof must be reused and negative observations remain applicable.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 324–326.
- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 347–368.
- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 398–404.
- `BEVIS-OCH-BESLUT.md` (historical source locator) — archive member `DOKUMENTATION/BEVIS-OCH-BESLUT.md`, lines 108–114.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: jOedJA1ULkhtiMMiYooDUTIRtLeOu242d1VdwOMChtE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: lT-S5Mp8q6CMwM-TCPV56i9TalERqttqqSXyiDycZTE