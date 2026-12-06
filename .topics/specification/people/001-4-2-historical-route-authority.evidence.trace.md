# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:29:37
  - Trace: [001-4-body-and-movement.decision.trace.md](001-4-body-and-movement.decision.trace.md)
  - Origin:
    - [relative](001-4-body-and-movement.decision.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-04 02:18:09
  - Authors: Forge (ChatGPT)
  - Why: Preserve material source-delta observations at their existing evidence owner without adding tasks or duplicating operative rules.
  - Summary: Historical physical route authority and queue handoff
  - Status: ready/local

---

# Historical physical route authority and queue handoff

## Supported Claim Or Question

- Supported Claim Or Question: Which early NPC navigation, doorway and queue experiments falsified apparent success, and what controlled movement evidence survives before the current Foundation integration?
- Evidence Role: Historical A3 bounded evidence and prior design-report observations, not a second movement policy or new native acceptance.

## Provenance

- Known Source: Archived older D1 HUVUDKRAV.md members SHA-256 `0141bf919c598277ed684cf129ea0468f0bdace8e66a7fa301351ccbdc769041` (v23.1 source, lines 2008–2161) and `0a88a3de18a8f0433d34635054ca3717d485bdc9641bb6ae68874ee015251a92` (v47 source, lines 2166–2211); historical v14 M2b through v23 native exports.
- Preservation Basis: During migration, compare retained result/stage/diagnostic rows to original JSONL member SHA-256 and exact source rows. Early v7–v13 original exports named in the older D1 are not present under those archive identities in the available inventory; retain their reported scope separately.
- Provenance Limits: Reported early source observations are not independently replayed. A result can be negative, inconclusive or NOT_RUN; neither historical green label nor this audit changes current product acceptance.

## Evidence Material

- early-reported-world-and-door-scope
  - Material: Older D1 report (source identities and ranges above), not a newly executed scenario.
  - Material Kind: Source-reported historical observations; exact original early JSONL not established.
  - Description: v7 C4–C6 reported three HEIGHT_PASS. v8 D0/D1 closed oak door with/without explicit flag opened and crossed; G1 open gate passed; F0 fence held; W0 occupied cell write denied, then allowed after departure; G0 closed gate stayed closed/unreachable. G2/G3 later reported controlled opening permits passage, with longer stall without explicit replan; no global gate scanner or general permission. H0/H1 reached goal around a two-block wall but player and tick trace observed repeated jumps against it. v11 S0–S4/S6 reported stairs, F0→F1 and F0→F1→F2 fixture changes, real roof and safe gap detour; S5 reached goal but no post-departure write, S6 did not close the door in human observation. v12 M0/M1 then reported adapter closure after all bodies left; M2 physical after-write closed the scoped S5 gap. M3 test-only setPos sampled 0.05-block X/Z/diagonal offsets with eight consistent decisions each: first free offset 0.85, 408 denied and 24 allowed, zero inconsistencies. Do not treat 432 checks as writes, or the fixture offset/position injection as general gameplay movement.
  - Material Limits: No general stairs/door/world authority, NPC traffic, lift integration, actual unload or final visual acceptance. Those old reports do not establish native source identities for missing early exports.

- navigation-readiness-and-ownership
  - Material: [v14 differential](../../../experiments/world-npc-contracts/evidence/a3-history/v14-m2b.json), [v15](../../../experiments/world-npc-contracts/evidence/a3-history/v15.json), [v16](../../../experiments/world-npc-contracts/evidence/a3-history/v16.json), [v17](../../../experiments/world-npc-contracts/evidence/a3-history/v17.json).
  - Material Kind: Reduced original native results, corroborated by the earlier D1 report.
  - Description: Earlier reported v13 M4: 1/2 arrivals, worst stall217 ticks,25 AABB-overlap observations; M5 0/2,422 stall,0 overlap; M6 0/4,464 stall,448 overlap observations and unopened door. All eight initial createPath probes returned unreachable/zero nodes although one later arrived. Do not identify collision as the sole cause or accept an immediate negative path probe after AI wake as final. Actual v14 M7/M8 failed even solo, M9 crossed but missed closure, M10 failed without overlap, M11 sent only the first of four. Actual v15 M12/M14 arrived without accepted routes, M13 long stall, M15/16 negative. Actual v16 M17 accepted owned path after readiness; M18 later arrival with owner stolen; M19 PASS but never interrupted, so no recovery proof. v17 M20 deliberately interrupted an accepted route and bounded recovery passed; M21 closed-door timeout and Brain takeover: its old door_passed X-threshold-only flag was a false positive; M22 two lanes and M23 four serial door trips passed. Arrival alone is not order acceptance or preservation; a test that never triggers the fault is not a recovery test.
  - Material Limits: No generic collision bypass, native arbitrary multi-agent navigation, all door configurations, or actual game acceptance.

- exact-cell-and-handoff
  - Material: [v18](../../../experiments/world-npc-contracts/evidence/a3-history/v18.json), [v19](../../../experiments/world-npc-contracts/evidence/a3-history/v19.json), [v20](../../../experiments/world-npc-contracts/evidence/a3-history/v20.json), [v21](../../../experiments/world-npc-contracts/evidence/a3-history/v21.json), [v22](../../../experiments/world-npc-contracts/evidence/a3-history/v22.json), [v23](../../../experiments/world-npc-contracts/evidence/a3-history/v23.json).
  - Material Kind: Original native terminal outcomes and stage metrics, with historical diagnostic report limits.
  - Description: v18 M24–26 actually crossed the door; the reported reachRange=1 path stopped at preceding node (~0.958 from target center versus 0.90 oracle), letting Brain take over after path end. Keep original long-stall/timeout outcomes. v19 reachRange=0 M27–29 3/3, exact destination cell and door closure; M28 opened in motion without replan, 27-tick arrival, five max-stall ticks, zero foreign ticks. v20 M30 1/4; M31 4/4 and four door cycles but one waiting-drift tick (old report ~0.062 block preparation); terminal failure remains failure; distinguish reserved waiting from authorized preparation, not arbitrary drift forgiveness. M32 no complete exact path. v21 M33 2/4, M34 one open-door +5 stair PASS, M35 reached upper floor then lost route and descended per report; M36 NOT_RUN prerequisite. v22 M37 one stair PASS with five Brain-memory erases; M38 injected one route steal and exactly one bounded replan, PASS; M39 2/4 and route lost; M40 NOT_RUN. v23 M41 accepted route then lost authority (reported 128 foreign ticks, premature finish 13.43 blocks short), 0/1. M42 1/1 but zero pre-grant rival ticks/clears: not a strictly causal comparison proving the guard. M43 4/4 retained bodies, six pre-grant clears and 14 walking memory erases; M44 4/4 retained bodies and four door cycles with +5 fixture stair, one pre-grant clear and five walking memory erases; both zero overlap, waiting/parking drift. Use explicit WAITING → ACCESS_GRANTED → TRIP_ACTIVE → ARRIVED/PARKED handoff with one authoritative exact goal and a bounded real arrival proof; diagnostic blanket Brain clearing is not a production behavior layer.
  - Material Limits: These are pre-Foundation fixtures, not a proof of current movement, automatic arrival without physical body, general liveness, real mixed lift/stair flows, or final user-visible quality.

- early-reported-gate-and-dynamic-obstacle-differential
  - Material: Original A3 v9/v10 change reports ([permanent source identities](../../../experiments/preserved/source-provenance/source-members.json), group `A3-early-change-reports`), and the retained v15 diagnostic producer.
  - Material Kind: Source-reported v9 observations and proposed v10–v15 oracles, not independently recovered early raw exports.
  - Description: G2 (opening the owned gate without new navigation request) reported PASS but 78 stationary ticks; G3 (same opening with one new WALK_TARGET) reported PASS without that long pause. Do not equate eventual arrival with acceptable progress. H0/H1 introduce the same two-block-high obstacle only after movement begins, differing by one fresh vanilla route request; record actual successful insertion and alternative X/Z route. A body overlap must refuse insertion and mark the differential inconclusive rather than attribute the missing stimulus to pathfinding. v10's 100 active-server-tick observation pause starts after fixture/entity materialization, only the test NPC AI is paused; start motion timing after release. M7–M11 distinguish immediate route probe from the later active path; M12–M16 compare one owned PathNavigation order and one Brain request, with at most two additional reacquire attempts and separate door-half receipts. These are historical fixture controls, not generic gameplay path ownership or retry thresholds. The original v11 visual-only scaffold proposal was superseded by the actual physical-support requirement; its roof/stair navigation tests did not establish safe paid builder integration.

- frozen-route-replacement-source-boundary
  - Material: [Original compact source-delta review identities](../../../experiments/preserved/source-provenance/source-members.json), group `compact-source-delta-review`, TripCoordinator; exact frozen counterpart in the [source transfer](../../../experiments/preserved/frozen-baseline/source-manifest.json).
  - Material Kind: Exact historical source comparison.
  - Description: The frozen coordinator has distinct start and replacement guards. A new managed visitor and initial trip are composed in one planned frame only for a new identity; topology validation is not physical clearance. Automatic route replacement can return `ROUTE_OWNER_REAPPROVAL_REQUIRED`; explicit recovery also rechecks the replacement guard. An invalid route cannot silently acquire a new service purpose, worksite, lease or source reservation. The active-trip frame query is read-only and does not complete movement. See [route handoff](001-4-1-route-and-service-handoff.decision.trace.md) for actual recovery and custody rules.
  - Material Limits: No new movement, liveness or admission experiment.

## Preservation And Fidelity

- Preservation State: Relevant terminal result and stage metrics for v14–23 are in the linked reduced reports with source-row identity. The historical prose supplies diagnostic and human observations where it remains the only available source; it is not normative status or fabricated raw evidence.
- Fidelity Notes: Keep reach-range, injected recovery, actually observed arrival and physical door closure distinct; use the [body and movement contract](001-4-body-and-movement.decision.trace.md) and [route handoff](001-4-1-route-and-service-handoff.decision.trace.md) for present authority. The later [loaded Foundation body evidence](../../work/verification-of-historical-evidence/001-15-body-and-walk.evidence.trace.md) is a separate implementation context.
- Known Losses: Complete per-tick early traces and some exact producer versions are not reconstructed; early v7–v13 claims remain source-reported. No new native execution.

## Interpretation Limits

- Does Not Prove: Full M1.2, movement quality for every NPC/door, same-route causal equivalence, or actual offscreen behavior.
- Must Not Be Treated As: An approved production implementation, new acceptance, unrestricted noClip or permission to create development Tasks.
- Not Yet Used As: A replacement for the independent migration acceptance gate.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-4-body-and-movement.decision.trace.md](001-4-body-and-movement.decision.trace.md)
  - Value: pqZ4TdCR8fWBntVDzdUqrV611BD60QXQ2LO_Vbr_rRg

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: jGka4Id-up-eeT0l36AAEU6kv_lNhxabFWUO-fBwVtk