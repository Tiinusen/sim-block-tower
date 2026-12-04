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
  - Created At: 2026-12-03 13:43:14
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Shared telephone exchange
  - Status: ready/local

---

# Shared telephone exchange

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Shared telephone exchange

- Right-click a free phone to choose the recipient tower and type a private message, independent of competitive/PvP mode. Ordinary messages ring for one Minecraft game hour from sending, even if the sender leaves. Unanswered messages disappear without automatic missed-call notices.
- Fire witnesses may call as they discover fire; each call is short-lived with ringing bursts. About 1–2 minutes is a proposed value, not fixed balance. Bomb threats ring much longer; 1–3 game hours is a proposed interval, not a fixed number.
- Telephony never owns incidents. An unanswered bomb threat does not delay the incident's detonation; an unanswered fire report does not stop the fire. Other witnesses can call later. All four phones share one queue and timeout policy.
- In competitive/PvP mode a free phone may initiate an allowed player bomb threat against another tower, subject to security and sabotage rules.
- Security calls the common reception exchange once on a player's incarceration. The prisoner may request further short-lived incoming calls from the cell HUD, naming the Security Office and floor. Expiration creates no automatic notice or release; repeated clicks cannot extend active calls or spam the exchange without limits. About 1–2 minutes remains proposed balance.

## Basis

D1 §3.2 distinguishes player messaging, incident notifications and arrest calls.

## Consequences

The calendar defines time; incident state and custody remain independent of phone delivery or answering. Exact non-final ring times remain explicitly open.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 143–154.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-reception.trace.md](001-reception.trace.md)
  - Value: PirEwRofDYUdI0d33_o5SsUecMHrlMKC1Z3ELee1DKc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: RLcQCyD3WH8mkbrVzLm3BLJ3xSFstV6DSafR8kZ2aEQ