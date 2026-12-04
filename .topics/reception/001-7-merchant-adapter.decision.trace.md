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
  - Created At: 2026-12-03 19:38:16
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Vanilla merchant interaction recipe
  - Status: ready/local

---

# Vanilla merchant interaction recipe

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Vanilla merchant interaction recipe

- Preserve real MerchantScreen, no fake GUI/credit. At right-click suppress duplicate hand interaction and record short-lived player/Villager UUID/tower/role intent. PoC delayed open by two server ticks, not inside interaction event.
- Revalidate online player, membership/role, current dimension, actual distance (PoC max eight blocks), living same station Villager and authority. Prepare valid Villager profession (PoC level-one Librarian). Initialize vanilla offers using getOffers before setOffers(custom); setTradingPlayer before openTradingScreen with real MerchantMenu. Only intended offers visible. Both delayed event order and legitimate trader identity matter; do not copy only half the fix.
- Cancel UI intent on unload, invalid range, client close or revoked authority; never hold world locks waiting for GUI, no mutation on menu open. Stable client menu ACK distinct from actual TradeWithVillagerEvent and durable economic receipt. Two ticks/profession/range historical recipe, not fixed product constants.
- Historical bulk offers used 1/8/16/32/64 physical denominations and their exact total; this is a reuse recipe, not a new fixed offer catalogue. A successful server trade (TradeWithVillagerEvent) supplies the observed transaction, not the menu. Actual maintenance trade gives one idempotent credit. PAPER receipt cosmetic; scan may clean up processed papers only, cannot credit. Real currency and registered treasury ownership follow [currency transfer](../economy/001-3-currency-transfer.decision.trace.md). No periodic normalizeTreasury, synthetic rent envelope as cash proof or second spendable balance.

## Basis

A1.12 §§9.1–9.4 and BEVIS §6. Historical PoC ReceptionTrades.prepareMerchant/open, SimBlockTowerMod.scheduleTrade/deliverTradingMenus, ReceptionServices.spawnAt, CoinMath/CoinTender/PhysicalCoins and R7.54 sources in exact reference archive. Prior human approved experience does not establish full native product behavior.

## Consequences

Future integration shows actual stable MerchantScreen for a Villager without previous offers, single valid trade with no duplicate credit across logout/rejoin, exact tender and real inventory/transfer. Cashier/merchant activation follows actual [reception commissioning](../tower/001-5-initial-lobby.decision.trace.md); a player exchange is distinct from a [manager service visit](../economy/001-2-manager-cash.decision.trace.md). Reuse main owner and [test discipline](../verification/001-1-test-discipline.decision.trace.md).

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `TEKNISK-DESIGN.md` (historical source locator) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 128–173.
- `BEVIS-OCH-BESLUT.md` (historical source locator) — archive member `DOKUMENTATION/BEVIS-OCH-BESLUT.md`, lines 21–24.
- `BEVIS-OCH-BESLUT.md` (historical source locator) — archive member `DOKUMENTATION/BEVIS-OCH-BESLUT.md`, lines 104–107.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-reception.trace.md](001-reception.trace.md)
  - Value: PirEwRofDYUdI0d33_o5SsUecMHrlMKC1Z3ELee1DKc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: Sq5QnOvlLS2r0i26s4kwRpUnGBE8KYHer9yo-inXbtk