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
  - Created At: 2026-12-03 16:52:50
  - Authors: Forge (ChatGPT)
  - Why: Consolidate and correct an unaccepted migration candidate against exact frozen D1 clauses; independent review remains pending.
  - Summary: Durable sagas and fair scheduling
  - Status: ready/local

---

# Durable sagas and fair scheduling

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Durable sagas and fair scheduling

Every long-lived saga identifies owner, operation/step ID, world/dimension/tower, expected revision/payload hash, allowed predecessor phases, one safe next microstep, durable intent boundary, physical receipt source, BLOCKED/UNLOADED/NO_ACK/UNKNOWN transitions, released short leases versus retained physical fences, event/revision wakeup, retry age/fairness, retry/ACK generation, partial commit/compensation and restart diagnostics. A process case persists NextStep, PendingEffect and CompensationEligibility rather than copies of another domain’s authoritative data. A completed real player effect cannot be magically undone (for example a theft notification cannot recover already transferred coins). Distinguish reservation expiry from completion and retain real safety fences. Do not hide these in a local `isStuck` rule.

`READY`/`PENDING_UNLOADED` is not actual tick progress. Update `lastDurableProgress` only for confirmed phase, real position or work changes, not jitter or identical retries. Wake `BLOCKED_EXTERNAL` on relevant chunk/claim/body/route/fence changes or budgeted diagnostics, not scanning at 20 Hz. Per-tower and per-case priority/aging prevents normal jobs starving because another domain is blocked; a real external blocker may remain.

At I0.18zk `SimulationDriver` selects bounded work and `WorkRound` distributes it; `CAUGHT_UP` is a cursor, not completion of all operations. `runtimePost` requires normal session-local Post ordinal and explicit driver; jump/ACK/pump is not multiple server ticks. `ServerFoundationRuntime` observes then drives, or lane-only under the older default. No parallel simulation loop.

## Basis

D1 §21.0g; A1.12 §§3.1–3.2; IMPLEMENTATION §2 records current implementation constraints.

## Consequences

An apparent safe stop must have a real route back to normal activity once legitimate prerequisites return. Local wait cannot starve independent towers. Full retention, profiling and remaining recovery are not proven by this contract.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [TEKNISK-DESIGN.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 66–73.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1234–1254.
- [IMPLEMENTATION.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 22–27.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: X1k_5w5bz3P6IelC6_TIWvdo-mPDAGwSPAExg7nXnxo

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: OtuN5EeAsOrOtZNZ_9XxvgpNPqCZz0h9wOMrgX7Rur4