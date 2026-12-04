# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 16:53:06
  - Trace: [001-4-durable-operation.decision.trace.md](001-4-durable-operation.decision.trace.md)
  - Origin:
    - [relative](001-4-durable-operation.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 20:12:29
  - Authors: Forge (ChatGPT)
  - Why: Complete exact source-delta review and maintain one semantic owner; preserve historical limitations without implementation.
  - Summary: Port authority and receipt boundaries
  - Status: ready/local

---

# Port authority and receipt boundaries

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Port authority and receipt boundaries

- Port names in D1 are design contracts, not actual Java names or requirement for new modules. Setup: authenticate actor/core/revision; unique registered tower/start, no client preview proof. Construction: accepted order and cell intents after payment, not actual block completion. CellObservation: read actual loaded block/BE/collision, return unknown/unloaded; does not decide what belongs there. CellMutation: valid expected revision, owner lease, original operation and before/after, freshly compare and read back. Recheck the permit, expected cell revision, owner, actual before-state and collision on the server thread immediately before the write. External divergence refuses write (EXTERNAL_DIVERGENCE); post-write mismatch (POST_WRITE_MISMATCH) is not Built. Requested/Validated is intent only; WaitingForChunk has no write or force-load; Reserved/Applying is a durable attempt whose actual before/after must be reconciled after restart; Verified is observed completion at the current revision; Conflict/Paused retains safe wait; Cancelled/Superseded loses write authority. SavedData#setDirty is not a multi-store transaction. Registration too needs physical readback, not caller assertion. AlreadyMatches may fulfill original verified target, no extra write/payment. Multi-cell operations resumable, not atomically saved across chunks.
- TripCommand returns unique trip/leg, not arrival. EntityBinding: server registry and safe actual observation confirm UUID/generation; early EntityJoin only own persistent identity, no world reads or new chunks before safe tick. The early callback reads only the entity’s own persistent PersonId/UUID/generation/TripId and the server binding registry; a second safe server-thread phase establishes physical reachability and the sole movement assignment. Old generation rejected, uncertain saved original fenced; rebind must eventually materialize safely without forcing original chunk. LiftReservation: capacity token is not boarded; physical envelope and correct dock/exit separately required.
- Revenue: unique due/service occurrence and earned claim, not spendable cash. CashTransfer: original lot, carrier, service slot, registered chest, transfer ID and conserved actual inventory readback; unknown/offline carrier blocks or reconciles. InventoryObservation is local fact, not disk atomicity; unsupported path not guessed. Security consumes verified outsider withdrawal receipt, not GUI open. Calendar cursor/due occurrence distinct from processing tick. Each physical receipt binds owner, expected revision, operation/step/attempt epoch, source observation and verifier generation; reject stale and payload conflict without mutation.
- Keep [durable operation](001-4-durable-operation.decision.trace.md), [treasury](../economy/001-4-treasury-rebind.decision.trace.md) and [world claims](../construction/001-6-spatial-plan-composition.decision.trace.md) authoritative over subjects. Apply same principle to normal physical item, NPC body and movement adapters. D1 proposes port semantics, A1.12/current implementation qualify exact method; not evidence every port exists.

- The D1 conceptual effect outcomes are `Applied`, `AlreadyApplied`, `NeedsLoadedChunk`, `Conflict`, and `Uncertain`; none alone replaces physical readback or a durable domain commit. Recovery may safely resume or compensate only under matching owner/revision, otherwise fence that operation. Keep server-wide SavedData (e.g. CoreIssueId, `MinecraftServer#getDataStorage`) distinct from dimension-specific storage. These are version-qualified design/API leads, not a requirement to reimplement the current JournalEngine. `ResourceHandler<ItemResource>` and `Transaction.openRoot()/commit()` may qualify local transfer, not independent disk-save atomicity. Review exact target version and actual adapter routes.

- Frozen `WorldCellsPort` source comparison adds a negative-only room-exposure gate: even completely verified writes cannot establish functional exposure while a scoped rejoin fence is held. A true return is not a room/body certificate. The guarded wrapper forwards observations and advisory preflight, then independently tests domain authority at actual compare/write; a refusal guarantees no write. `UNCHECKED` preserves the durable attempt protocol for adapters without preflight. A WAIT must not reserve resources, move a body or mutate the world. Earlier ports without these methods do not justify skipping final authority or claiming availability.

- Earlier direct inbox acceptance committed the frame itself; the frozen planner composes validated domain events and exact inbox acceptance into one Transition under the command lane. Reusing an effect key with a different payload is rejected, an identical replay is not a new domain action. Include accepted-effect state in checkpoint/replay; do not keep a second delivery history or independently ACK a not-yet-durable consumer.

## Basis

D1 §§21.3,21.3a,21.18,21.24; A1.4/24 sections A/B/E. See [layering](001-10-layering-and-ports.decision.trace.md) and [commands](001-11-command-event-identity.decision.trace.md).

## Consequences

One owner per transition, one observation/receipt boundary; no adapter may infer business success or make hidden direct effects.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1612–1647.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1783–1794.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1379–1409.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1744–1766.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1834–1843.
- `24-A1.4-EFFEKTKEDJA-RESURSORDNING-OCH-RECOVERY.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/24-A1.4-EFFEKTKEDJA-RESURSORDNING-OCH-RECOVERY.md`, lines 1–38.
- `24-A1.4-EFFEKTKEDJA-RESURSORDNING-OCH-RECOVERY.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/24-A1.4-EFFEKTKEDJA-RESURSORDNING-OCH-RECOVERY.md`, lines 61–82.
- Historical `EffectInbox.java` — SHA-256 `96884239ca14e4670a506f84f718e29a0fd9ad81f4d9317517f92bbfe4035333`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `EffectInbox.java` — SHA-256 `cffd1e1f397a5f007186e05977292da25e12a080cd1808f466713a766209b96a`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-4-durable-operation.decision.trace.md](001-4-durable-operation.decision.trace.md)
  - Value: m5BV0C1lnhtCu97HrAnM3H2pjdBRAAuQnj39WmKirmc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 1v8wRpK6V_syM-5TSLzXwlM5XawkBZqqyPw3VhpDndE