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
  - Created At: 2026-12-03 13:43:45
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Simulation authority, safety and liveness
  - Status: ready/local

---

# Simulation authority, safety and liveness

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Simulation authority, safety and liveness

- Authoritative simulation state owns intent, rules, identity and capacity. Physical vanilla blocks, NPC/player bodies, inventories, doors and protections remain actual conditions. Adapters may refuse or delay, not autonomously issue `ARRIVED`, `BUILT`, `DEPOSITED` or currency. GUI, BlockDisplay and sound never count as physical receipts.
- Safety: stale or invalid orders cannot mutate blocks or CashLots, complete trips, duplicate NPCs, close unsafe cabins or remove supports under bodies.
- Liveness: when prerequisites become true and scheduling is fair, our own locks must not prevent progress. A persistent external block or actual occupied volume may remain locally blocked, with visible reason and recovery path; independent operations and towers continue.
- A safety stop alone is not finished behavior. No suite proves global deadlock freedom in real Minecraft.

## Basis

A1.12 §1 establishes this boundary; D1 §1 defines the product-level physical/logical distinction.

## Consequences

Recovery must be original-operation aware, scoped and safe. Never use global resets, blind writes or false acknowledgments to claim progress.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 5–10.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 65–82.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-architecture.trace.md](001-architecture.trace.md)
  - Value: jOedJA1ULkhtiMMiYooDUTIRtLeOu242d1VdwOMChtE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: I8UVkpkUZ-3opXW18qlB7fGjRJ-LDZGAnj7TVZZk6a0