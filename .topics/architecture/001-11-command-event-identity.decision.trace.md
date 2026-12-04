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
  - Created At: 2026-12-03 16:52:49
  - Authors: Forge (ChatGPT)
  - Why: Consolidate exact historical source-body comparison into the existing domain boundary; no new implementation.
  - Summary: Durable commands, facts and lifecycle identity
  - Status: ready/local

---

# Durable commands, facts and lifecycle identity

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Durable commands, facts and lifecycle identity

- Commands return Accepted, Rejected(reason), Pending(reason), or already recorded terminal result. Authenticate actor/tower/authority, rule-profile/schema version, causal ID and time domain before each irreversible decision; stale quotes/menus reject or reprice. Check monotonically increasing resource revision at commit, not just at menu opening; concurrent accepted commands must be equivalent to a clear serialization. Repeating the same operation ID with the same canonical payload returns the recorded outcome; reuse with a different payload is a conflict and must be rejected. Distinct subcases have distinct idempotent IDs; correlationId connects the chain. Accepted or committed domain decision is not a physical receipt; effects have distinct outbox IDs.
- Publish immutable fact with eventId, schemaVersion, occurredAtGameTime, operationId, optional towerId, resourceId/revision, cause and payload. Consumer records processed effects; no assumed exactly-once delivery. Never pass private mutable object references.
- Persistent records carry typed aggregate ID, monotonic revision, schemaVersion, validated data and terminal tombstones when needed. Distinguish TowerId (globally unique, independent of name/F0), CoreIssueId, PlayerUuid, PersonId, EntityBindingId, RoomId, DesignRevision, CellKey, CellRevision, OrderId, WorkTaskId, ShaftId, CarId, StopId, TripId, LegId, LeaseId, KeyId, RevenueEventId, CashLotId, TransferId, InventoryContainerId, IncidentId, EventOccurrenceId, OperationId and CorrelationId. Prevent accidental interchange at compile time where practical; a PlayerUuid is never a PersonId. CellKey follows the canonical world/dimension boundary in [physical resources](001-3-physical-resources.decision.trace.md). Identity survives names, chunk/entity, UI and item loss. Migration explicit, backup and dry run; no promised automatic PoC migration or downgrade; future/unknown data diagnosed/fenced. Defaults cannot invent value, persons, property or towers.
- Terminal reasons distinguish death, moving out, termination, logout, unload, missing body and persistence fault; never collapse into null/remove. Lifecycle Setup→Running once; Core Issued/Provisional/Activated or Invalidated; order Quoted/Reserved/PendingPhysical/Verified/Closed or Cancelled/Superseded/Blocked; room Planned/Building/Available/Leased/Operating/Paused/Editing/Disabled; lease Offered/Reserved/Active/Ending/Closed and key Available/Issued/ReturnDue/Retired; trip Planned/EnRoute/Waiting/Boarding/Riding/Arrived or Blocked/Cancelled; fleet Operating/DrainRequested/AccessGranted/WorkValidated/Operating or Faulted; lot Earned/Prepared/Carried/Queued/CashierProcessing/Deposited or Dropped/PickedUp/Lost; incident Observed/Classified/Assigned/Investigating/Resolved/Expired, possible arrest/detention; sleep Requested/Eligible/Advancing/Interrupted/Completed/Abandoned. Semantic design states, not demands to rename concrete enums.
- Only owner advances transition; physical result uses [durable operation](001-4-durable-operation.decision.trace.md). No arrival on schedule, duplicated key, old repair after supersession, debt solely from alert or cash credit from menu/rendering.

- Historical source-body comparison through frozen I0.18zk: the journal frame-validation guard is owner-thread, read-only and non-nesting, including replay validation before the journal becomes healthy. Open requires the exact ordered module manifest; only explicitly reviewed historical prefixes are recognized, never arbitrary missing modules. The inbox checkpoint retains applied exact effect identity and payload; outbox recognition of an already acknowledged effect is historical identity, not permission to issue a fresh effect. These are inherited implementation constraints, not evidence that all cross-domain transactions are qualified.

## Basis

D1 §§21.0g,21.1a,21.11; common identifiers and state names preserve cross-domain traceability. Domain decisions own game rules.

## Consequences

Keep stable IDs across retry, recovery and migration. Explicit event/version/identity boundaries remain relevant even if current source uses different class or field names.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1307–1329.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1234–1254.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1587–1611.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: jOedJA1ULkhtiMMiYooDUTIRtLeOu242d1VdwOMChtE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: bXv2t3zsly2o9s0AUtNtsvIuRBmc6ZxQoDhTc9EzGuY