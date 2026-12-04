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
  - Created At: 2026-12-03 14:11:20
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Visible arrest, imprisonment and release
  - Status: ready/local

---

# Visible arrest, imprisonment and release

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Visible arrest, imprisonment and release

- Nonmember suspect during Yellow/Red; actually identified ongoing violence/sabotage is distinct confirmed threat. Close actual encounter of nonresisting suspect → server-owned arrested/escort → guard transports via ordinary capacity and safe routes → actual cell lock. No remote teleport or duplicate arrest for two guards. Compensation created once at actual arrest per [economy debt contract](../economy/001-6-arrest-compensation.decision.trace.md).
- 24 Minecraft hours from real imprisonment, shared calendar, safe release on expiry; full bail payment, authorized member release, evacuation or emergency admin recovery can release earlier. Separate unpaid debt persists on nonpayment release. Durable case binds guard/player, route/ticket, cell reservation, timer, debt and release. Logout/dimension change/dead guard/broken cell must not reset time, duplicate charge or permanently imprison; exact fallback for full cell, offline prisoner and dead escort open.
- Cell interaction right-click opens HUD only for actual prisoner: remaining time, debt, Pay compensation/bail and Contact Reception. Full physical payment releases immediately; zero debt behavior open. At actual cell insertion one automatic arrest report via shared phone exchange (missed call not after-notice, does not stop time). Contact request short ring (proposed 1–2 minutes, units/balance unresolved), correct tower/floor/room to answerer, max one active per prisoner, no click extension, bounded repeat cooldown. No teleport or control of another cell.
- Release button outside prisoner reach, server membership and exact cell/case validated. Unauthorized presence inside room after configurable short warning leads to arrest; leaving before threshold normally no case. Nonmember release-button attempt immediate arrest basis, not gunfire. Escape before arrest or cell escape becomes actual pursuit/rearrest; no remote relock. Evacuation release suppresses immediate intrusion rearrest just for being inside during exit.

## Basis

D1 §§17.3–17.3b. [Phone exchange](../reception/001-3-telephone-exchange.decision.trace.md).

## Consequences

Arrest, custody, debt, timer and release remain distinct effects, not one opaque flag. Admin emergency release is recoverable not normal route.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 747–776.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-security.trace.md](001-security.trace.md)
  - Value: 0vBXp1rf7McHNa0R90wSuuBoCJF2_xp4_-DiILbK2lc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: ZXpQ2OpNPC9EoTFz9VSH-1ujm_mRYbAVAAlaSRGMhxk