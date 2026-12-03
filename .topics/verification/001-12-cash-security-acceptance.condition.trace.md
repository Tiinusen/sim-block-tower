# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:47:16
  - Trace: [001-verification.trace.md](001-verification.trace.md)
  - Origin:
    - [relative](001-verification.trace.md)
- Current
  - Current Schema: [tiinex.condition.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/knowledge/condition/tiinex.condition.v1.schema.md)
  - Created At: 2026-12-03 19:01:08
  - Authors: Forge (ChatGPT)
  - Why: Restore exact acceptance boundaries from D1 §22–23; independent review pending.
  - Summary: Value, custody and security acceptance
  - Status: ready/local

---

# Value, custody and security acceptance

## Condition Identity

- Condition Name: Value, custody and security acceptance
- Condition Kind: prerequisite
- Condition State: not-evaluated
- Canonical Identifier: simblocktower.verification.cash-security-acceptance.v1

## Condition Statement

- Condition: Verify D1 chains 12–16 and 18–19, 24 and §22 scenarios 9–13 plus related recovery, key transfer and security cases.
- Plain-Language Meaning: Evaluate the inherited product boundary below; this is not a Task or a new test order.

## Evaluation Boundary

- Evaluation Scope:
  - 12–13 / §22.9: separate rent period and completed purchase, only earned/local lot until actual deposit; managers carry real coins via corridor/lift. At least two simultaneous arrivals, and a separate three-manager recovery scenario: FIFO one cashier each ~3–4 real seconds, separate visible handling, no invisible batch. Death en route, waiting or processing before ACK drops original unpaid value at actual death place; after deposit no new drop; closes manager business, visitors exit, physical lost key and safe replacement. Unload not death; same case continues. Cashier death, obstruction or open player trade waits with recovery. Cut process at every data/item boundary: only original carried, dropped, reconciliation or deposited. High queue load across periods and fast-forward, animation no authority.
  - 14–15: pickup free player-owned money; member withdrawal from registered treasury actually reduces balance, no alarm; outsider actual withdrawal yields exactly one Yellow with actor, amount, last known position; mere open or rejected transfer no alert. Lobby guard before Security Office, shared patrol/search and return, no teleport, firing at passive thief, fake cell or inventory confiscation. Simultaneous withdrawals/crash, full/destroyed/absent chest, hopper and stale container prove no duplicate value; no new automatic destruction alert assumed.
  - 16 / §22 direct move: example 80,000→100,000 yields only 20,000 difference; reverse difference refund, same household/employment, old key fenced until return. Office retains identity/jobs, future rent new premises only after arrival; separate Disable not difference transaction. Insufficient treasury cannot prevent move-out; exactly one debt to former tenant, later payment once, correct key and room status throughout. Reload, concurrent clicks and later key issue must not create another refund.
  - 18–19 / §22.10–12: witness causes Red, last known not omniscient position; real nonresisting arrest and escort, 24 game hours, one report, verified loss debt only when actually arrested, only new loss on later arrest. Cell HUD whole debt bail or temporary reception call; cooldown prevents continuous ringing. Member release, evacuation and elapsed custody release without erasing unpaid compensation. Evacuation releases all detainees immediately, keeps unpaid debt, no re-arrest just for leaving cell, no automatic gun permission. Expired calls no retrospective notice, unanswered bomb still executes its own occurrence. Yellow manual search distributes floors no duplicates; bomb discovered on entry once, disposal task; discovered fire may be put out, helicopter ordered by phone. Nonmember lingering in Security Office after warning arrested; unauthorized release button immediate arrest not shooting; reachable authorized member release button outside detainee reach. Pursuit uses lift normally, no attack in cabin or teleport, controlled handoff between towers and no 60-second correction: only the already active guards may follow to suspect’s home tower; stop shooting in its construction zone, all but one return. If home Security Office functions, its own guards accept validated wanted notice, arrest and hand over at reception; otherwise one contact guard waits a bounded time. Hostile action against home guards ends foreign contact and initiates the home tower’s own incident. Full cells, damaged lifts and disconnect must not cause duplicate arrest or permanent wait.
  - 24 / §22 tablet: one valid preview no menu, last compatible selection reused only where valid, right-click valid options only, choice not purchase. Finished lift has safe own controls not ordinary room's. Stable real merchant UI and verified server trade separately. §22.13 simultaneous same key/cell exactly one valid result.
- Inputs Needed: [Economy](../economy/001-economy.trace.md), [Security](../security/001-security.trace.md), [Reception](../reception/001-reception.trace.md), [Rooms](../rooms/001-rooms.trace.md), [Merchant recipe](../reception/001-7-merchant-adapter.decision.trace.md), [test discipline](001-1-test-discipline.decision.trace.md); physical inventory and saved world receipts, real identities, loss evidence, client ACK.
- Evaluation State: not-evaluated

## Branch Outcomes

- If Satisfied: Accept only actual observed transfer, unique receipt, lawful response and recovery. No safety-only quarantine is full liveness acceptance.
- If Not Satisfied: Keep affected lot, custody, incident or rights fenced while uncertain; do not credit, restore or invent successful delivery.
- If Unknown: Do not widen evidence or declare acceptance. Retain the exact source and unresolved question.

## Interpretation Limits

- Does Not Prove: M1.3, full legitimate economy, broad security or crash-safe third-party inventory from local or historic adapter method results.
- Must Not Be Inferred: Design coverage or validation of this artifact constitutes product acceptance. A previously accepted scoped result is not to be rerun without a material question.

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1150–1159.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1216–1224.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 2010–2023.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 2027–2029.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 2045–2045.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 2051–2053.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](001-verification.trace.md)
  - Value: SR48KNNBNx5BmwFKfAwJ2KvXRqJ5vU27PbAAwLAJvJc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: XiO2YQIw6N1u0o2G1H3eBTbh-YR7Eo4_dZ4QQqoO89k