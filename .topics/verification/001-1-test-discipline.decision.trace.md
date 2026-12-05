# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:47:16
  - Trace: [001-verification.trace.md](001-verification.trace.md)
  - Origin:
    - [relative](001-verification.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 20:08:13
  - Authors: Forge (ChatGPT)
  - Why: Preserve original operator test-budget and risk-based verification contract without multiplying experiments.
  - Summary: Test discipline and reuse of evidence
  - Status: ready/local

---

# Test discipline and reuse of evidence

Inherited development practice, refined by the current operator's instruction to preserve learning and avoid repeated grounding tests. This is not a new suite or work item.

## Decision

- State: inherited decision; migration candidate
- Subject: Evidence-led verification and bounded manual runs

- Before implementation or a test question, ground in the relevant current Tiinex contracts, scoped positive and negative evidence and reusable recipes. Inspect production code and preserved experiment/witness material when needed for implementation or to resolve a specific falsifying question. D1/A1.12 and original archives remain migration-review inputs, not routine development prerequisites after acceptance. Use the existing owner and relevant verified method. State the unanswered question, prior scope/limit, changed integration and exit condition. Do not rerun accepted tests solely because the conversation changes.
- Reproduce the actual candidate probe composition locally where possible (same setup, ports, policy, oracles and realistic constraints); test the old code against a falsification test and the correction against the same test. Do not fake the target behavior: generated client ACKs can hide missing client registration; callbacks only after commit hide pending-journal races; direct waypoint placement hides door collisions; immediate packet delivery hides scheduling latency; simplified walking hides final alignment. Use the ordinary product chain first, then a targeted negative/recovery case.
- For each domain distinguish pure rule/state-machine tests (including seeded random traversal/replay), port/adapter contract tests, and real client/dedicated-server scenarios. For a critical effect establish a successful control and inject interruptions at BeforeIntent, AfterIntent, BeforeWorld/InventoryEffect, AfterEffectBeforeAck, AfterAckBeforeDomainCommit and AfterCommitBeforeNotification; include unload, shutdown, forced process termination, duplicate requests and concurrent actors where relevant. Preserve operation ID, expected and actual state, actual item/block counts and duplicates. Uncertain is not PASS without reproducible safe reconciliation or a documented harmless stop; a safe but unrecoverable stop still fails liveness. Keep JVM/domain tests, local API models, actual native engine runs and human visual/play acceptance separate. No silent widening of native scope, no fabricated currentness from older `NOT_RUN`, no changing the oracle merely to pass. Reconcile actual trace, journal, source and raw saved state; preserve failed or incomplete evidence. Visual experience remains independently relevant.
- Forge prepares consolidated, self-contained Windows test packages only for material unanswered questions or relevant regressions. Multiple scenarios need not share one Minecraft session. Reuse earlier working multi-client recipes; test infrastructure must not become a separate development project. Sigma normally runs the package and returns one `K3-evidence.zip` or `evidence.zip`, including on failure or timeout.
- Steps have absolute monotonic deadlines, meaningful progress watches, STOP/drain and terminal export. The earlier 180 s limit was not reached before the user's stop (~177 s including pause); I0.18s used 60 s step / 120 s ride, 25 s no-progress and 40 s client heartbeat watchdog. These are historical test settings, not universal gameplay timings. Reuse `TransportDeadline` and client watchdog recipes. Timeout never grants a product receipt. A fully frozen JVM/OS may require manual close; S's timeout/STOP/export was native PASS, separate pause watchdog not physically proven.
- Export source/build/client status, terminal/STOP, relevant journal, saved blocks/entities, trace including entity/action/owner/revision/position/occupancy/recovery IDs, and missing-data status. Improve exporter if information is missing; do not order another run just for irrelevant historical status.
- Report closed or reopened gates with exact evidence, blockers and next falsifying question, not line counts or arbitrary turn promises. For a normal scoped work gate, prefer one human run and at most two planned batches (main and consolidated follow-up), not a guarantee or permission to accept a failed result. Continue safe independent cases after a local failure; stop affected dependent cases on global integrity failure and record NOT_RUN with the cause. Measure actual human intervention, not test-group totals. Select full JVM regression for shared core changes, integration/release or concrete regression risk; use justified targeted checks for isolated changes and do not rerun a whole runtime suite for documentation/packaging-only changes. Two batches without measurable blocker reduction or new decisive evidence trigger root-cause/method review; three fixes to the same mechanism trigger root-cause analysis. These are internal steering principles, not automatic product termination.
- Keep current findings where the affected subject owns them. Preserve useful producer-aware reduced evidence, exact selected historical source, non-reproducible witnesses and failed approaches. Raw transport bundles are temporary unless a concrete unresolved question requires their preservation. Consolidate finished work before qualified reduction; do not carry completed Tasks indefinitely or duplicate the original requirement in several active records.

- Give version-bound, reproducible instructions with one clear tool/command entry point and necessary test item provision; automate suites, request human actions only when essential. A first verified physical arrival remains an arrival even if a later endpoint/oracle fails; record subsequent failure separately. External environment interference or rejected setup is not automatically a navigation failure.

## Basis

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1944–1981.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1707–1730.

- `I0.18zk` historical baseline (provenance only), `DOKUMENTATION/BEVIS-OCH-BESLUT.md` §§2,8; `DOKUMENTATION/UTVECKLINGSPLAN.md` §§6,8; `00-LAS-MIG.md`.
- [Accepted technical takeover scope](../engineering/001-3-current-quality.evidence.trace.md) and the explicit operator instruction to avoid repeating known tests.

## Consequences

Test packages are bounded projections/candidates derived from the one main source, not a second production project. Evidence must retain source identity, scoped observation provenance, interpretation limits and reusable recipes. The shared [migration acceptance lineage](001-2-migration-acceptance.condition.trace.md) governs adoption; this method does not authorize implementation.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](001-verification.trace.md)
  - Value: pma3jixJ9HJaUhVTwuhn4CfqMuBFLzPsnpH61_YLPpA

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: cAJjuPVeJyZ4ZQLSetkM62GsaWOqj1j2aOGkyZheEvg