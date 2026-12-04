# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:43:21
  - Trace: [001-time.trace.md](001-time.trace.md)
  - Origin:
    - [relative](001-time.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 13:43:25
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Controlled sleep fast-forward
  - Status: ready/local

---

# Controlled sleep fast-forward

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Controlled sleep fast-forward

- Beds can request acceleration of the shared Minecraft clock toward morning, even when vanilla would not allow sleep. SimBlockTower's server simulation decides if/how to accelerate, not vanilla `playersSleepingPercentage` or an immediate jump.
- Process due schedule, economy and incident events in correct order, bounded and idempotently; slow, pause or interrupt for critical incoming reception calls, bombs, fires and other events requiring player reaction. Even beds outside towers cannot bypass this when simulation is running. This is the intended Minecraft adaptation of the original Fast Mode, not an identical original mechanic.
- Begin only when **all online active SimBlockTower participants** are in bed and the simulation deems it safe. Ordinary nonparticipants and disconnected participants neither block nor trigger it. Participation comes from a server-owned player/tower register, not proximity or vanilla sleep percentage, and must not create new tower privilege levels. Stop/pause if a participant wakes or the simulation needs to intervene.
- Start with ordinary Minecraft beds inside registered towers. On first valid request, show one discreet message to relevant participants (e.g. “Someone wants to fast forward”); further sleepers in the same request do not repeat it, and new attempts have reasonable spam limiting. Beds outside towers need no new UI but cannot cause an unobserved global skip. Investigate existing NeoForge sleep/clock hooks; use a special bed block only if actual client/server evidence shows vanilla beds cannot provide reliable, understandable behavior.
- Exact acceleration speed, safety thresholds, registration mechanism, sleep connect/disconnect and concurrent request handling, backward `/time`, frozen daylight and save/reload details remain open. No due event may be skipped, duplicated or replayed after crash, and the all-online-active condition and one shared clock are not negotiable.

## Basis

D1 §4 distinguishes confirmed multiplayer and gameplay rules from proposed technical details; original manual Fast Mode is a comparison source.

## Consequences

The [fast-forward eligibility condition](001-2-1-fast-forward-eligibility.condition.trace.md) expresses the actual gate. One tower cannot independently advance the global calendar.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 184–190.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-time.trace.md](001-time.trace.md)
  - Value: ojB7YiGO2Q7kw62rgslDe0CAxyiYiYEZXlYuh9VXpnU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: AnpwelVWxTnPFnJIGLbH34khL8LrIennwuhAciaLD7w