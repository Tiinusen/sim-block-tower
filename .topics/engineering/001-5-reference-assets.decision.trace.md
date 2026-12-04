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
  - Why: Retain bounded historical asset and helper mechanisms without reviving old runtime authority.
  - Summary: Reference assets and porting boundaries
  - Status: ready/local

---

# Reference assets and porting boundaries

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Reference assets and porting boundaries

- Preserve actual PoC art, sound events, textures and useful UX; no wholesale copy of legacy global construction, lift, render, world-write or cleanup ownership. BlockDisplay is presentation only, never sole collision/support or economic receipt. Reuse tested mechanism in its current owner with named negative regression, local control and targeted native probe for changed adapter; verify foreign cell/inventory untouched and original IDs retained. Do not retest unaffected long historical suites.
- Extracted PoC files include tower_note_100000.png and tower_gold_coin_1000.png, associated items/models JSON, 12 OGG plus sounds.json and language files; exact byte hashes in POC-EXTRAKT/SHA256-RESURSREGISTER.json. Source recipes PhysicalCoins, CoinMath, CoinTender, ModSounds, ConstructionCellAuthority, BuilderWorksiteGuard, ConstructionWorkPlanner and ConstructionCrew. The byte-unique images and OGG files are now preserved under [PoC resources](../../assets/poc/source-manifest.json), [DevKit resources](../../assets/devkit/source-manifest.json) and [historical visual observations](../../experiments/preserved/visual-observations/source-manifest.json). Fifteen original and forty additional selected recipe/test source files are preserved under [PoC recipes](../../experiments/preserved/poc-recipes/source-manifest.json) and [additional source selection](../../experiments/preserved/poc-recipes/retained-test-source-manifest.json), including reception, grounding, lift geometry, shaft routing, queues and construction guards. Four historical screenshots are witnesses, not product textures: corridor queue appearance, Q59 aborted fixture (not PASS), missing client options and a module-loading failure. Lossless WebP reduces their total from 4531568 to 1729366 bytes; decoded RGBA hashes are identical, original PNG container/metadata are not preserved. The original [MIT license notice](../../assets/poc/LICENSE-original) is preserved byte-identically from the PoC extraction and matches the R7.79 DevKit LICENSE (SHA-256 `8f1dabd88850dfa579147b6b4a3b94d485212e9dd43c1f300b00d60da8c4315d`). Keep the copyright and permission notice with substantial copies of the original software. This is provenance for that material, not proof of rights in independently sourced audio or other third-party assets. Resource extraction is not license clearance or runtime registration proof; inspect provenance and rights before redistribution, adapt to actual NeoForge version. Separate test and production asset status.
- Historical recipe families R1–R10, dock handoff and ground anchoring are lookup leads: person/binding, native scaffold, guarded write, express door, full-body board/exit, three-wide queue and single button, logical/physical split, scoped positive/negative/cleanup, physical carrier deck and client ACK. Reuse in current domain, not historical fixture geometry or shared lab owner. A0 B1/B2 normal save, hopper, actual world edit and rejoin are limited evidence. See [transport recipes](../verification/001-18-intermediate-exchange-recipes.evidence.trace.md), [construction evidence](../construction/001-9-historical-scaffold.evidence.trace.md) and [A0 B2](../verification/001-20-a0-b2-cross-domain.evidence.trace.md).

- Historical R7.79 resource dependency closure: [51 visual metadata JSON records](../../assets/devkit/visual-metadata-manifest.json) (43 additional files, eight already retained) include blockstates and item/block models; preserve these with the textures rather than leaving images without geometry. Original historical resource checker passed against exact original PoC registry/resources in scratch. `make test EXPERIMENT=preserved-resources` independently validates 76 distinct retained resource/rights files by SHA-256, JSON, OGG magic, the four reception props (bell, phone, monitor, printer; 1–20 elements within 0–16 cell coordinates, referenced custom textures and two languages), and the two retained currency denominations. Four exact historical loot fixtures and the asset checker/generator are in [historical resource source selection](../../experiments/preserved/poc-recipes/checks/historical/source-manifest.json). This retained check does not compile or inspect the current registry; old visual metadata is reference material, not proof of actual registration or approval of every DevKit block.

- Preserve the [84 historical declarative dialogue definitions](../../assets/poc/historical-dialogs/source-manifest.json) as UI presentation references only. Their old command actions, wording, layout and choices are not current game rules or registered product assets. The [34 additional historical helpers](../../experiments/preserved/poc-recipes/selected-historical-helpers/source-manifest.json) provide bounded reusable mechanisms: survey eligibility requires actual owned work, not blank terrain; projection requires the actual marker and relevant viewer; a thin snow layer is a distinct guarded cleanup case, not permission to clear fluid, block entities, full snow or powder snow. Historic lift failure debounce required two consecutive fully observed detach outcomes and reset when unloaded or healthy; historic stall monitoring used a .55-block stable anchor and 60 ticks. These constants illustrate observed-state handling, not approved present thresholds or automatic rescue authority. Apply the current physical and ownership contracts. Exact source fidelity is verified by `make verify-migration`; no native registration or build is claimed.

## Basis

Historical A1/11 and A1.1/16 source audit; D1 §21.5. Exact original is retained, no new asset rights asserted.

## Consequences

Use preserved recipe source and asset review at actual porting time. No main-mod source port or gameplay implementation during this migration.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `11-REFERENSRECEPT.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/11-REFERENSRECEPT.md`, lines 1–44.
- `16-POC-SEDLAR-MYNT-LJUD-EXTRAKT.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/16-POC-SEDLAR-MYNT-LJUD-EXTRAKT.md`, lines 1–20.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-engineering.trace.md](001-engineering.trace.md)
  - Value: v-TACm-4ZTebv30SOgk-fyOz64HDJiuSNJ9LOOMOBP8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: GTUhi4t3cTIv1JjOtE4J3g1TpiJ5v_Al-Y5D67qMFvI