# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:43:10
  - Trace: [001-reception.trace.md](001-reception.trace.md)
  - Origin:
    - [relative](001-reception.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 16:23:43
  - Authors: Forge (ChatGPT)
  - Why: Consolidate and correct an unaccepted migration candidate against exact frozen D1 clauses; independent review remains pending.
  - Summary: Base lobby security
  - Status: ready/local

---

# Base lobby security

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Base lobby security

- Once reception is complete and operating, each tower has at least one active, visible lobby guard even without a separate Security Office.
- This guard is ordinary durable security staff with the same identity, Movement Controller, incident register and search/removal rules as later guards. Normally guards the lobby, not a free tower-wide patrol network.
- Normal post staffing and cost are part of reception operation. Security Office extends security capacity, arrest cells and coverage elsewhere.
- During Yellow Alert the lobby guard may join the same coordinated search and returns to the lobby when the case ends. If the guard dies, the vacant post, need for replacement recruitment and temporary security gap must be visible. The guard is not an extra cashier and cannot bypass serialized cashier service. Shift/replacement design may not create extra free active lobby guards; replacement timing and cost remain balance data.

## Basis

D1 §3.1 explicit architectural gameplay decision.

## Consequences

Do not create a special independent guard simulation; use the common person, travel and security contracts.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 123–123.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-reception.trace.md](001-reception.trace.md)
  - Value: Fwrk95GzkOnF1SXrQcWFd8Ozr20IYO8J39HSKPKDTbk

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: tS47hXNAhrgA97zPBAQqo8kL_V8VgG-Q3aCu_DTDIEA