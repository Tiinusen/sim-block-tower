# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:11:15
  - Trace: [001-security.trace.md](001-security.trace.md)
  - Origin:
    - [relative](001-security.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:11:22
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Physical pursuit and intertower handover
  - Status: ready/local

---

# Physical pursuit and intertower handover

## Decision

- State: inherited rule
- Subject: Physical pursuit and intertower handover

- Follow observed fleeing player on actual paths, stairs, lifts, outdoors normal terrain/elevation with vanilla local path, last known target and bounded replan. No omniscient target or intertower teleport shortcut. Same queue and boarding, capacity and stops; may share cabin with target, but lift domain owns safe motion and security cannot arrest or fire during queue/boarding/fare/exit; resume after safe exit. Full cabin can lose trail. This intentionally differs from original exterior emergency-stairs-only guards.
- Already active guards can pursue beyond own building zone, no new reinforcements outside; deaths permanent, ordinary recruitment never joins old chase automatically. At suspect home-tower zone halt armed attacks, all but one return normally. One contact guard at reception bound to exact case. Home security may receive authenticated actual warrant and arrest/escort own member for actual handover; contact escorts to original tower cell. Must honor server/competitive settings. No functional home security: contact waits for actual target at reception, may arrest without weapon attack on foreign zone, bounded wait then return; warrant may persist separately. If suspect attacks own guards, home gets separate incident; contact withdraws, never participates in that fight.
- No indefinite pursuit, chain handovers or occupation; bounded search/wait and ordinary safe return on lost route/info/end. Open precise contact time, search duration, cross-PvP authority and home discovery coordination.

## Basis

D1 §17.3c, §20; [transport custody](../transport/001-3-passenger-custody.decision.trace.md).

## Consequences

Shared trip/queue owner, no duplicate pursuit movement. Actual handover and bounded fallback required.


## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 777–796.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-security.trace.md](001-security.trace.md)
  - Value: P-PGCqc2TMaHAjSkOUeobXcXyhcl4p2RpPharWQIOEc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: DycyqOBK6X4yQIqDO3gmpFfu17RjQrJB0IU3zdykJ6E