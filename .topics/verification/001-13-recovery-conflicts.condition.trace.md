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
  - Created At: 2026-12-03 18:50:54
  - Authors: Forge (ChatGPT)
  - Why: Refine inherited semantic coverage against exact D1 and baseline source; independent review pending.
  - Summary: Cross-domain restart and conflict acceptance
  - Status: ready/local

---

# Cross-domain restart and conflict acceptance

## Condition Identity

- Condition Name: Cross-domain restart and conflict acceptance
- Condition Kind: prerequisite
- Condition State: not-evaluated
- Canonical Identifier: simblocktower.verification.recovery-conflicts.v1

## Condition Statement

- Condition: Preserve the 14 F01–F14 D1 fault sequences as distinct observable safety AND liveness conditions. Recover the original case under its owners, not an additional recovery authority.
- Plain-Language Meaning: Evaluate the inherited product boundary below; this is not a Task or a new test order.

## Evaluation Boundary

- Evaluation Scope:
  - F01 Core relocation races Autostart: Lifecycle serializes CoreIssueId, placement revision and the single global Start epoch; Geometry receives location facts only after valid Core registration. Either valid move before start or one start; replay must not create two towers or consume a newly issued post-start allocation.
  - F02 admin resignation/offline: persist chosen eligible player, same replay; logout not resignation, adminless if none.
  - F03 partial land prep before treasure: same difference/epoch/cell revisions/one treasure ID; no repeat excavation or duplicate loot.
  - F04 legal edit races repair: stale repair rejected, current cell observed; temporary classification cannot cancel lease.
  - F05 stop during drain/park: Fleet owns drain/park/access-granted and permit generation; Construction retains the original order; only Gateway writes shaft/car blocks. At restart reconcile actual car position, passenger manifest, bodies and permit; keep both work and car volume fenced until safe, without timeout teleport or blind start.
  - F06 unloaded old entity: monotonic PersonId binding generation; stale entity rejected; reconcile queue, manifest and actual observation before activation.
  - F07 manager dies during cashier commit: unique death, disjoint deposit/drop, cancel remaining slot; exact lot reconciliation on ambiguous save.
  - F08 outsider transfer crosses chest/journal/incident saves: Treasury/Item Boundary proves actual withdrawal, actor and acknowledged value transfer; Security consumes one unique durable outsider-theft fact. No alarm for an attempted or denied transfer; no unobserved unsupported path silently accepted. Full cross-save guarantee remains open.
  - F09 full/destroyed/absent chest/hopper/remainder: one treasury, exact value, local fence for unknown transfer; external old-copy spending not covered by unproven global guarantee.
  - F10 Condo Disable/transfer interruption: one lease transition, separate idempotent money and key/arrival; debt survives empty treasury, no double residence/refund.
  - F11 escort interrupted by logout/guard death/no cell/evacuation: security custody and trip/fleet proof, explicit blocked/released, no teleport or duplicate detention.
  - F12 sleep during critical phone and cashier: calendar barrier before event; same occurrence, 3–4 seconds actual service not skipped.
  - F13 UI closes instantly: client stable menu proof separate from actual transaction; without ACK not menu PASS; repeated click no duplicate business effect.
  - F14 unknown/migrated save or uncertain physical effect: verify schema, owner, original revision/outbox; isolate resource when safe, no blind reset/write. Also A1.12 §7 conflicts: 3 builders in one tile with SCC/backoff/real retreat; midspan scaffold-to-floor abort retains fence; car+builder+client NACK no false drain; same absolute world cell across towers one claimant; cross-tower escort no nudge; passenger input/logout no unsafe release.
- Inputs Needed: [Ordinary recovery](../architecture/001-13-ordinary-recovery.decision.trace.md), [physical resources](../architecture/001-3-physical-resources.decision.trace.md), [durable operation](../architecture/001-4-durable-operation.decision.trace.md), [chunk gate](001-5-chunk-method-gates.condition.trace.md). Original D1 design rows are DESIGNED/NOT_RUN historically, not latest runtime status; reconcile with individual later Evidence. Use fresh observation and actual negative/recovery outcome.
- Evaluation State: not-evaluated

## Branch Outcomes

- If Satisfied: Each affected original completes or reaches a legitimate terminal outcome without duplicate/unsafe effect, and independent work continues. Mark actual safety and liveness separately.
- If Not Satisfied: Record failed invariant, original ID, owner, cause and re-evaluation condition. Escalate only actual method/authority conflict; do not replace safe stop by false success.
- If Unknown: Do not widen evidence or declare acceptance. Retain the exact source and unresolved question.

## Interpretation Limits

- Does Not Prove: All fourteen cases have been executed or passed; prior D1 paper review supplies design coverage only.
- Must Not Be Inferred: Design coverage or validation of this artifact constitutes product acceptance. A previously accepted scoped result is not to be rerun without a material question.

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1255–1284.
- [TEKNISK-DESIGN.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 94–127.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](001-verification.trace.md)
  - Value: SR48KNNBNx5BmwFKfAwJ2KvXRqJ5vU27PbAAwLAJvJc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: JSm1av3AujIw4k7pyfrvShGrObYWEG03yclI3qm2UEA