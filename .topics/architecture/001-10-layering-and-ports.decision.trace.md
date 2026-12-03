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
  - Created At: 2026-12-03 19:53:01
  - Authors: Forge (ChatGPT)
  - Why: Restore exact inherited source details during semantic review; independent acceptance pending.
  - Summary: Module boundaries and dependency fitness
  - Status: ready/local

---

# Module boundaries and dependency fitness

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Module boundaries and dependency fitness

- One NeoForge mod in one server process; modular bounded contexts, not microservices, generic framework, one Gradle project per domain or a GodManager. Logical levels: typed API/domain rules and records, application use cases/sagas, budgeted execution, NeoForge/vanilla ports and read-only views. Keep bootstrap/composition, infrastructure/serialization, assets and tests separately accountable.
- Dependencies adapters → application → domain; application → ports implemented by adapters. Domain imports its own rules, small immutable typed API values and standard Java, not ServerLevel, ItemStack, networking/rendering, other domains’ mutable aggregates/repos or a global singleton. Public DTOs not a write backdoor. No cycles. Shared small typed contracts acceptable; no common giant mutable store. Common vocabulary includes typed resource IDs, operationId/correlationId, expectedRevision, fact ID, idempotent terminal receipt, Pending/Blocked/Rejected/Completed, GameTime versus real service time, actor authority, physical permit, materialization state and schema/migration version. Logical register identity, intended cell and actual observed world must not be collapsed into one truth source; an absent physical item/entity does not automatically invalidate a register, and a desired block state is not a completed build.
- Player command is intent with resource ID, arguments, actor, expected revision. Server authenticates, applies current owner rule, creates durable case and publishes result/view. Views can lag and display current/pending/blocked and reason; menus refresh revisions. No direct client authority. Domain event bus is not NeoForge event bus.
- Fleet owns dispatch/boarding/stops/work access; motion adapter only physical execution. Trip owns outcome, Movement local navigation. Reuse shared queue and person/crew/guard systems; Operations can express 18 room families as data profiles with small special behaviors. Presentation/telemetry cannot affect economic or world outcomes; physical bearing scaffolds are not decoration.
- Fitness controls: forbidden imports, dependency cycles, public APIs and inventory of actual Minecraft writes, documented bounded adapter exceptions with no business authority. Reject direct setBlock from rooms/crew/security/economy, teleport/setPos from employment/security/reception, item-event balance mutation, per-job path engines and unrevisioned mutating client commands.

## Basis

D1 §§21.0a–b,21.9; [single ownership](001-2-domain-ownership.decision.trace.md) defines responsibilities; names and package structure are design guidance, not a requirement to duplicate existing classes.

## Consequences

Check shared boundaries against actual source before changing classes. No new framework, owner or build-module reorganization authorized. Before cross-domain change, update the affected scenario, authoritative owners, bilateral contracts, recovery outcome and relevant acceptance probes. A new forbidden dependency needs architecture review rather than a local hotfix. Existing supported balance/UI changes do not require domain redesign.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1078–1135.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1516–1555.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: X1k_5w5bz3P6IelC6_TIWvdo-mPDAGwSPAExg7nXnxo

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: rEhSZzwTVPsgG6LbX8PFa72eIwiDCvsdBDgFxn-JWqw