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
  - Why: Restore exact inherited source details during semantic review; independent acceptance pending.
  - Summary: Test discipline and reuse of evidence
  - Status: ready/local

---

# Test discipline and reuse of evidence

Inherited development practice, refined by the current operator's instruction to preserve learning and avoid repeated grounding tests. This is not a new suite or work item.

## Decision

- State: inherited decision; migration candidate
- Subject: Evidence-led verification and bounded manual runs

- Before implementation or a test question, inspect governing D1/A1.12 material, current production code, relevant recipes and exact historical positive and negative raw outcomes. Use the existing owner and relevant verified method. State the unanswered question, prior scope/limit, changed integration and exit condition. Do not rerun accepted tests solely because the conversation changes.
- Reproduce the actual candidate probe composition locally where possible (same setup, ports, policy, oracles and realistic constraints); test the old code against a falsification test and the correction against the same test. Do not fake the target behavior: generated client ACKs can hide missing client registration; callbacks only after commit hide pending-journal races; direct waypoint placement hides door collisions; immediate packet delivery hides scheduling latency; simplified walking hides final alignment. Use the ordinary product chain first, then a targeted negative/recovery case.
- For each domain distinguish pure rule/state-machine tests (including seeded random traversal/replay), port/adapter contract tests, and real client/dedicated-server scenarios. For a critical effect establish a successful control and inject interruptions at BeforeIntent, AfterIntent, BeforeWorld/InventoryEffect, AfterEffectBeforeAck, AfterAckBeforeDomainCommit and AfterCommitBeforeNotification; include unload, shutdown, forced process termination, duplicate requests and concurrent actors where relevant. Preserve operation ID, expected and actual state, actual item/block counts and duplicates. Uncertain is not PASS without reproducible safe reconciliation or a documented harmless stop; a safe but unrecoverable stop still fails liveness. Keep JVM/domain tests, local API models, actual native engine runs and human visual/play acceptance separate. No silent widening of native scope, no fabricated currentness from older `NOT_RUN`, no changing the oracle merely to pass. Reconcile actual trace, journal, source and raw saved state; preserve failed or incomplete evidence. Visual experience remains independently relevant.
- Forge prepares consolidated, self-contained Windows test packages only for material unanswered questions or relevant regressions. Multiple scenarios need not share one Minecraft session. Reuse earlier working multi-client recipes; test infrastructure must not become a separate development project. Sigma normally runs the package and returns one `K3-evidence.zip` or `evidence.zip`, including on failure or timeout.
- Steps have absolute monotonic deadlines, meaningful progress watches, STOP/drain and terminal export. The earlier 180 s limit was not reached before the user's stop (~177 s including pause); I0.18s used 60 s step / 120 s ride, 25 s no-progress and 40 s client heartbeat watchdog. These are historical test settings, not universal gameplay timings. Reuse `TransportDeadline` and client watchdog recipes. Timeout never grants a product receipt. A fully frozen JVM/OS may require manual close; S's timeout/STOP/export was native PASS, separate pause watchdog not physically proven.
- Export source/build/client status, terminal/STOP, relevant journal, saved blocks/entities, trace including entity/action/owner/revision/position/occupancy/recovery IDs, and missing-data status. Improve exporter if information is missing; do not order another run just for irrelevant historical status.
- Report closed or reopened gates with exact evidence, blockers and next falsifying question, not line counts or arbitrary turn promises. Aim for 1–2 manual batches per main milestone where possible, not a binding count. Two batches without measurable blocker reduction or new decisive evidence trigger root-cause/method review; three fixes to the same mechanism trigger root-cause analysis. These are internal steering principles, not automatic product termination.
- Keep current findings where the affected subject owns them. Preserve raw evidence, exact historical source and failed approaches. Consolidate finished work before qualified reduction; do not carry completed Tasks indefinitely or duplicate the original requirement in several active records.

- Give version-bound, reproducible instructions with one clear tool/command entry point and necessary test item provision; automate suites, request human actions only when essential. A first verified physical arrival remains an arrival even if a later endpoint/oracle fails; record subsequent failure separately. External environment interference or rejected setup is not automatically a navigation failure.

## Basis

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1944–1981.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1707–1730.

- [Frozen I0.18zk baseline](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip), `DOKUMENTATION/BEVIS-OCH-BESLUT.md` §§2,8; `DOKUMENTATION/UTVECKLINGSPLAN.md` §§6,8; `00-LAS-MIG.md`.
- [Accepted grounding review](../../sources/adoption/grounding-review.md) and the explicit operator instruction to avoid repeating known tests.

## Consequences

Test packages are bounded projections/candidates derived from the one main source, not a second production project. Evidence must retain exact source and raw provenance, interpretation limits and reusable recipes. Current manual queue remains empty. No new suite or product implementation is authorized by this decision.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](001-verification.trace.md)
  - Value: SR48KNNBNx5BmwFKfAwJ2KvXRqJ5vU27PbAAwLAJvJc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: jzeM_vh0UDmWerrLpR-GdGdAcvAFzDI-lz_yiBdei-c