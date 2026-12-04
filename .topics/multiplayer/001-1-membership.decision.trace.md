# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:11:31
  - Trace: [001-multiplayer.trace.md](001-multiplayer.trace.md)
  - Origin:
    - [relative](001-multiplayer.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:11:32
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Persistent membership and administrator succession
  - Status: ready/local

---

# Persistent membership and administrator succession

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Persistent membership and administrator succession

- Host preparation/Start distinct from tower administrator (actual registering player). Administrator approves applications and excludes members through computer; approved member has ordinary full access except member administration. No further normal role tiers. Each player at most one tower, persists across offline/unload until explicit leave or exclusion. Remove authority, not person/world state.
- Administrator voluntarily leaving → random eligible remaining approved player member even offline, never NPC. If none, active administratorless tower; nonmember may apply for atomic takeover, only one success. Logout is not succession. Authenticate all server commands, concurrent purchase/key cannot duplicate. Explicit late allocation/start lifecycle in [tower establishment](../tower/001-tower.trace.md).
- Authorized player may buy whistle through security to request physical warn/remove unauthorized outsider via existing trips/entrance. Not arbitrary removal of member, kick, teleport, arrest or weapon authorization. Refusal after warning may create separate security case. UX/interval/targeting open.

## Basis

D1 §20 and §§2–3. Existing roles Sigma/Forge are project roles, unrelated to gameplay membership.

## Consequences

Keep atomic server registration, durable membership and explicit authority revocation separate from physical NPC/player presence.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1044–1052.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1071–1071.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-multiplayer.trace.md](001-multiplayer.trace.md)
  - Value: 0W_n3UuFfExgbbjnFJFA4XInZhaMAvVDVybwCYISFJo

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: MiJF8f7PUfqtClpeKM48d5E1GRB_V5ezJLCSwRU2O5w