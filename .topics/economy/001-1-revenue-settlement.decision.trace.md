# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:07:37
  - Trace: [001-economy.trace.md](001-economy.trace.md)
  - Origin:
    - [relative](001-economy.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:07:38
  - Authors: Forge (ChatGPT)
  - Why: Complete exact source-delta review and maintain one semantic owner; preserve historical limitations without implementation.
  - Summary: Revenue events, ownership and contract settlement
  - Status: ready/local

---

# Revenue events, ownership and contract settlement

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Revenue events, ownership and contract settlement

- Every tower has own finances/currency, inspectable reception computer statement. Stable event ID, category, owner, due time, source/cause, exact value, paid/unpaid part and materialization state. Expectation, completed service, contractual due, physical settlement and debt distinct; no generic tick-income. Building material/labor/demolition/start fee and reuse transparent, no double debit/refund or free order switching.
- Office/lease: unique valid not-yet-charged period under actual operational contract; no income merely from key click or nonarrived manager. Condo sale/move unique final case/revision, no duplicate sale; full original refund on separate departure, unpaid liability persists; direct voluntary move only net price difference (illustration 80k→100k +20k), Office future rent, no retroactive or duplicate payment. See [room tenure](../rooms/001-3-tenure-relocation.decision.trace.md).
- Customer business: qualified actual completed service/purchase per visit, not forecast, queue or attendance alone. Hotel/cinema/ballroom: explicitly defined stay/ticket/event and actual reservation/service, no duplicate nights. Room profile states entitled party and distinct tower-payment trigger. Retail period/rent versus turnover unresolved across historical sources; never collect both without deliberate rule. Service facilities without customer revenue get only defined cost/debt, not invented managers. Maintenance reception/entrance repair credit is explicit exception, gift offsets debt first, not automatic global penalty.
- Revenue events create due/local cash not spendable treasury. One manager may consolidate own lots in one actual visit; no fictitious manager where no role specified. Incident loss only qualifying actual failed/interrupted case, handled by [arrest compensation](001-6-arrest-compensation.decision.trace.md). Physical money is retained, journal controls rather than replaces it.
- Settlement phases: authorize, reserve, actually move stacks if needed, durable receipt, close; interrupted unresolved transfer remains visibly fenced pending reconciliation, not both paid and refunded. Same operation ID idempotent on duplicate click, no shared atomic commit across SavedData/inventory/chunk.

- Paid visit completion and its local income occurrence share the exact room/lease/value transaction; a free service does not create a cash source. Cumulative earned statistics are not a spendable balance. The historical I0.6a model verified this with synthetic service/custody observations, not native payment.

## Basis

D1 §§18,18.4–18.5; D1 §14 supplies tenure. Historical PoC PAPER rent envelope is not safe physical cash. A1.12 §9.3 preserves money UX not double authority.

## Consequences

Use Economy owner and actual qualified receipts; [cash transport](001-2-manager-cash.decision.trace.md) defines liquidity. Exact balance/prices and collection profiles remain open.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 839–857.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 867–867.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 916–936.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 945–960.
- Historical `I0.6a-DOMANKONTRAKT.md` — SHA-256 `12f8ea11eb36702434d6d78527eeda40b6a47983c2b2381dfe035c70c4ef4e1b`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-economy.trace.md](001-economy.trace.md)
  - Value: _-4sUlTScGSw5LO_LeBWtVVtX3ToKj7IKScNRUG872w

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 8WQa23s-cE5CC9VI1AtSH2fNCK3ByWUoyGwHxJjiQ_M