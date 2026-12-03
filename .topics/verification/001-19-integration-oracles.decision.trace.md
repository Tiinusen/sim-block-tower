# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:47:16
  - Trace: [001-verification.trace.md](001-verification.trace.md)
  - Origin:
    - [relative](001-verification.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 20:08:03
  - Authors: Forge (ChatGPT)
  - Why: Restore exact inherited source details during semantic review; independent acceptance pending.
  - Summary: Integration and fault-injection oracles
  - Status: ready/local

---

# Integration and fault-injection oracles

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Integration and fault-injection oracles

- Three distinct layers per domain: pure rules/state machine with deterministic random walks/replay; contract tests for each actual adapter; end-to-end client/dedicated-server scenarios. Include world, inventory, entity, scheduler and concurrent actors. Preserve provenance labels S (owner rule), P (PoC finding), N (API documentation), M (model), R (actual runtime PASS/FAIL/BLOCKED/NOT_RUN).
- For every irreversible effect, run positive control then BeforeIntent, AfterIntent, BeforeWorld/InventoryEffect, AfterEffectBeforeAck, AfterAckBeforeDomainCommit and AfterCommitBeforeNotification. Record original operation ID, expected/observed before/after, real block/item counts, duplicates, save epochs and whether shutdown, injected abort or actual process kill. Unknown is not a successful physical receipt. A safe local fence is not proof of liveness.
- Keep dedicated gates for core/membership, terrain/loot, paid build and room edit, key and condo move, manager cash, registered chest theft, identity/navigation, active lift work, incident/guard, service/traffic, sleep/clock and multiple towers. Existing Conditions [establishment](001-10-establishment-construction.condition.trace.md), [people](001-11-people-transport-service.condition.trace.md), [cash/security](001-12-cash-security-acceptance.condition.trace.md), [recovery](001-13-recovery-conflicts.condition.trace.md) and [scale](001-14-release-scale.condition.trace.md) define scope.
- Historical D0 model fixes were a ghost tower after provisional relocation, zero/negative withdrawal credit and continued calendar effects during critical pause. Preserve as counterexamples, not allegations about PoC or current code. Each unresolved risk records scenario, invariant, owner/adapter, recovery and whether gameplay changes; only genuine product tradeoff goes to Sigma.

- Each of the 26 original cross-domain rows needs a positive and a negative scenario with observable facts, without requiring a distinct automated model for every row. Matrix arrows describe cause/communication, not permission to mutate a different owner. Retain the actual unresolved design stops through [design conditions](001-23-open-design-qualification.condition.trace.md), and distinguish dated R outcomes from the present gate.

## Basis

D1 §§21.16–21.17,21.22; [test discipline](001-1-test-discipline.decision.trace.md) controls manual ordering and evidence reuse.

## Consequences

Avoid full retest without material change, and do not invent acceptance from schema or test-model validation. Preserve model limitations and native results separately.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1136–1170.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1805–1814.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1707–1743.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1814–1821.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](001-verification.trace.md)
  - Value: SR48KNNBNx5BmwFKfAwJ2KvXRqJ5vU27PbAAwLAJvJc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 841rp6NRczG3DCmI_WMvIxMEm5cjJQBMLGl_MGgC3Ps