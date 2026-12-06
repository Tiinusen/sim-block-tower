# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:47:16
  - Trace: [001-verification.trace.md](../../specification/verification/001-verification.trace.md)
  - Origin:
    - [relative](../../specification/verification/001-verification.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 15:03:09
  - Authors: Forge (ChatGPT)
  - Why: Bind early source-only reports and fixture counterexample to permanent full identities.
  - Summary: Early treasury and world adapter feasibility
  - Status: ready/local

---

# Early treasury and world adapter feasibility

## Supported Claim Or Question

- Supported Claim Or Question: Which early experiments qualified a narrow adapter mechanism, and which disproved a tempting approach?
- Evidence Role: Historical runtime evidence with an explicit negative and normal-restart boundary.

## Provenance

- Known Source: D1 §§21.27–21.29 reports, original A0–A3 evidence exports retained or indexed in baseline.
- Preservation Basis: Scoped extraction from the identified historical source ranges; original inputs are retained temporarily during review.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: `I0.18zk` historical baseline (provenance only).
  - Material Kind: Source-bound technical evidence and limitations.
  - Description: Scope and observations follow.
    - A0 six unique runs: four completed, two incomplete (prepare/fixture_missing), not 15 independent trials. Observed outsider PICKUP and member QUICK_MOVE 3→2 and +1, one simulated alert for outsider only. Vanilla chest menu-only authority falsified: actual hopper drained 3 after 11360 ms without player movement. A0 PARTIAL, not PASS; do not make menu event the sole boundary.
    - A1 three unique runs: actual private BE not implementing Container and no downward item capability; outsider and member same 3→2/+1 with correct simulated alert; 3 remained in chest and 0 hopper after 12934 ms. A1 scoped, deliberately nonpersistent, not true Security integration. A2 eight unique runs/seven scenarios, both actual hopper directions blocked (~15/18 s), six ports false, SWAP denied twice; clean reload treasury2, control3, player1. Not abrupt crash or full vanilla UX. Later [exclusive backend](../../specification/economy/001-4-treasury-rebind.decision.trace.md) owns the selected current method; do not port private SimpleContainer as duplicate saved backend.
    - Initial A3 eight finished: B1–B5 physical writes, D1 cleanup (6 drop units +4 inventory→0/0), C3 same Villager UUID after normal restart scoped PASS. C2 initial moveTo rejected, 743 ticks/13.724 blocks remaining, C1 command rejected with no log. Subsequent v3 WALK_TARGET/path diagnostic after spawn is distinct candidate, not rewritten PASS. Later export nine unique runs: C1/C2 both actually reached 0.08/0.10 from target around tick60, old late endpoint oracle missed arrival; path nodes11, 20-tick max step not teleport evidence. v5 first verified arrival two ticks within1.25, deadline800 active server ticks, no teleport or competing AI loop. v6 mark anchored by loaded heightmap, supporting floor +two air; environment disturbance by foreign mob is MAZE_ENVIRONMENT with bounded retry (max2), not path regression. No deleting natural mobs or global spawn disable for this probe.
    - Toolchain history: Player.displayClientMessage not target API at TreasuryProbe:223; use verified ServerPlayer/sendSystemMessage candidate, actual JDK25/NeoForge 26.3 compile required. Do not equate Java21 stubs with native build. Preserve source, per-run evidence, versioned fixture, explicit test-only cleanup and first-arrival oracle. See [test discipline](../../specification/verification/001-1-test-discipline.decision.trace.md).

- historical-source-only-api-boundary
  - Material: A3 v4 manifest header SHA-256 `9e3904e0a00dc5712d6bbffdb1b1165976b1899a59c4ec71efcf9830a590ab2c` ([permanent source identities](../../../experiments/preserved/source-provenance/source-members.json), group `A3-early-change-reports`), A3 v5 `424ec2d7e5fb78eff305a8b7293647642ddfdfe72ab2e5b8f29a062c9cfe8be2`, v6 `ca7a622cbace56c0e117c5fdb6acf92c0da9314c53c4c3d396c0a85c78bee971`.
  - Material Kind: Original delivery header context, not a new successful compilation.
  - Description: v4 disambiguated `net.minecraft.world.level.pathfinder.Path` and `java.nio.file.Path`; do not treat an import repair as proof of movement. v5 explicitly source-only targeting Minecraft 26.3 / NeoForge 26.3.0.103. v6 source-unverified, only C0–C2 navigation fixture modifications. These headers are source and test-scope boundaries, not new runtime outcomes.

- early-fixture-environment-counterexample
  - Material: Original A3 v6 change report SHA-256 `b42d1025c61ca75e39576cfb440e5b7be0a0a37b0346561077a28ae2fdf35be6` (`ÄNDRINGAR-A3-v6.md`; [permanent source identities](../../../experiments/preserved/source-provenance/source-members.json)), with the preserved v6 producer.
  - Material Kind: Source-reported cause of an inconclusive environment and bounded corrective recipe, not a new successful native run.
  - Description: v5 anchored the arena at `player.blockPosition()`, which when the Creative player flew could place the test in mid-air (`start_goal_not_walkable`). v6 instead used `getHeightmapPos(MOTION_BLOCKING_NO_LEAVES)` and at most 12 deterministic loaded candidate anchors, with 13×12 supporting cells and two clear air blocks. An unrelated living entity entering the fixture during traversal emits `environment_interference` (tick/type/position); MAZE_ENVIRONMENT is not a navigation failure. Up to two further attempts were allowed only for that environment-invalidated scenario, not to reroll genuine FAIL. Only current-process owned fixtures may be removed. This is a historical experiment setup, not product geometry or permission to excavate terrain.

## Preservation And Fidelity

- Preservation State: Selected exact historical sources are preserved: [A0 menu-only negative](../../../experiments/treasury-menu-negative/source-manifest.json), [A1 private container](../../../experiments/treasury-private-container/source-manifest.json), [A2 persistent container](../../../experiments/treasury-persistent-container/source-manifest.json) and [A3 world/NPC contracts](../../../experiments/world-npc-contracts/source-manifest.json). Early A3 v5/v6 source, v15 producer selection and v22 delta are also retained with [exact source locators](../../../experiments/world-npc-contracts/retained-test-source-manifest.json). These are selected recipes, not full source trees or demonstrated native builds. JSONL/text evidence reduction is separate; originals remain temporary review inputs.
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Detailed trace, exact fixture setup and full code remain in the original material; no new native experiment here.

## Interpretation Limits

- Does Not Prove: Actual production economy, hard-kill recovery, complete movement, full client UX or current overall acceptance.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1912–1923.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1936–1942.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1958–1984.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](../../specification/verification/001-verification.trace.md)
  - Value: cBsr__rKKm43Tt0X1MHIFjiqBvqlKK6avS0zEofdcmw

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 8dwCBoB_6tAAAnM1d9h52VKM1aNTCahtuRihejIi_Bo