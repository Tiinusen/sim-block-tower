# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:48:11
  - Trace: [001-engineering.trace.md](001-engineering.trace.md)
  - Origin:
    - [relative](001-engineering.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 15:00:22
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Reference assets and porting boundaries
  - Status: ready/local

---

# Reference assets and porting boundaries

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Reference assets and porting boundaries

- Preserve actual PoC art, sound events, textures and useful UX; no wholesale copy of legacy global construction, lift, render, world-write or cleanup ownership. BlockDisplay is presentation only, never sole collision/support or economic receipt. Reuse tested mechanism in its current owner with named negative regression, local control and targeted native probe for changed adapter; verify foreign cell/inventory untouched and original IDs retained. Do not retest unaffected long historical suites.
- Extracted PoC files include tower_note_100000.png and tower_gold_coin_1000.png, associated items/models JSON, 12 OGG plus sounds.json and language files; exact byte hashes in POC-EXTRAKT/SHA256-RESURSREGISTER.json. Source recipes PhysicalCoins, CoinMath, CoinTender, ModSounds, ConstructionCellAuthority, BuilderWorksiteGuard, ConstructionWorkPlanner and ConstructionCrew. Resource extraction is not license clearance or runtime registration proof; inspect provenance and rights before redistribution, adapt to actual NeoForge version. Separate test and production asset status.
- Historical recipe families R1–R10, dock handoff and ground anchoring are lookup leads: person/binding, native scaffold, guarded write, express door, full-body board/exit, three-wide queue and single button, logical/physical split, scoped positive/negative/cleanup, physical carrier deck and client ACK. Reuse in current domain, not historical fixture geometry or shared lab owner. A0 B1/B2 normal save, hopper, actual world edit and rejoin are limited evidence. See [transport recipes](../verification/001-18-intermediate-exchange-recipes.evidence.trace.md), [construction evidence](../construction/001-9-historical-scaffold.evidence.trace.md) and [A0 B2](../verification/001-20-a0-b2-cross-domain.evidence.trace.md).

## Basis

Historical A1/11 and A1.1/16 source audit; D1 §21.5. Exact original is retained, no new asset rights asserted.

## Consequences

Use qualified original source and asset review at actual porting time. No gameplay or source port during migration.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [11-REFERENSRECEPT.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/11-REFERENSRECEPT.md`, lines 1–44.
- [16-POC-SEDLAR-MYNT-LJUD-EXTRAKT.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/16-POC-SEDLAR-MYNT-LJUD-EXTRAKT.md`, lines 1–20.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-engineering.trace.md](001-engineering.trace.md)
  - Value: oOHcW0JYvijZcNwgR2dRCg1BW9n9wjtej62tpxvrjOI

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: rdG4HHXtcEGzegybsQaSIt_uoshF7UDYhfB4uRNBn9Y