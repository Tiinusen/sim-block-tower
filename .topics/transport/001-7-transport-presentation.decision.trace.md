# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:10
  - Trace: [001-transport.trace.md](001-transport.trace.md)
  - Origin:
    - [relative](001-transport.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:00:20
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Visible transport quality and acceptance
  - Status: ready/local

---

# Visible transport quality and acceptance

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Visible transport quality and acceptance

- The user should see real coherent station/floor geometry, directional queue and NPC rotations, the car moving, actual boarding and physical arrival. Render, perceived speed, smoothness and button placement are separate explicit player judgments; headless PASS, geometry audits and logged steps cannot substitute.
- Material preference for a nicer car floor/ceiling, e.g. iron rather than perceived stone, is not a final material decision. Laboratory IRON_BLOCK floor/STONE_BRICKS ceiling and historical PoC texture/form are references. Preserve profile measurements, safety volume and physical bearing behavior independent of cosmetic choice.
- ZK improved local scheduling cadence; actual native speed and visual acceptance remain open. No artificial assumption that local Posts equal observed real seconds under load.

## Basis

D1 §10: v72 layout FAIL, v75.1 guided acceptance with safety exception; [ZK evidence](../verification/001-4-zk-local-candidates.evidence.trace.md).

## Consequences

Separate visual acceptance from technical evidence. Record player observations and measured native cadence in qualified Evidence, not an automatic new rule.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 355–359.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 387–387.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 417–421.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: iIEYQ3Qgv4pu-CEVvDGq6Yc21LvppQ4AGl3mVDxdXVU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: p58gaUIDIf1W_4ScRD7v6vyVBYgjuY1X-Q_rh3udjmE