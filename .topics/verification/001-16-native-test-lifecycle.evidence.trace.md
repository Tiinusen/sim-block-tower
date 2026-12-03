# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:47:16
  - Trace: [001-verification.trace.md](001-verification.trace.md)
  - Origin:
    - [relative](001-verification.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 14:30:46
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Native clock, test startup and bounded chunk method
  - Status: ready/local

---

# Native clock, test startup and bounded chunk method

## Supported Claim Or Question

- Supported Claim Or Question: Which actual previous experiments establish clock and launch/recovery recipes and their limits?
- Evidence Role: Reusable verified method and previous incident avoidance; no repeated run for grounding.

## Provenance

- Known Source: BEVIS-OCH-BESLUT §6, original A0 B1.1.1/B2, A3 v53 and K2r1–r4 source and raw archives.
- Preservation Basis: Exact nested material in frozen I0.18zk; prior reports summarized, not a fresh raw audit.
- Provenance Limits: Distinguish reported actual evidence from unexecuted future scopes and current code.

## Evidence Material

- clock
  - Material: [Frozen baseline](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip).
  - Material Kind: Prior native event evidence and exact source reference.
  - Description: A0B2Probe obtains WorldClocks.OVERWORLD from world.registryAccess().getOrThrow and world.clockManager().getInstance(clock).totalTicks(); raw B2_CLOCK_OCCURRENCE 65→48065→24065→65 preserves original occurrence. getGameTime is not normal calendar authority. B1.1.1 46 rows/44 unique keys = 36 PASS, 8 NOT_RUN; B2 43 rows/34 keys = 27 PASS, 7 NOT_RUN. Duplicate rows do not raise test count. A0-B1.1.1-RAW-38PASS-0FAIL-8NOTRUN-original.zip and A0-B2-20261125-REAL-27PASS-0FAIL-7NOTRUN-original.zip retained.
- startup
  - Material: [Frozen baseline](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip).
  - Material Kind: Earlier source and method reports.
  - Description: A3ClientAutoShutdown.java Dist.CLIENT ClientTickEvent.Post, marker +20 ticks Minecraft.stop; Windows script success exit before failpause. Creative superflat isolated world, no name requirement, 200 Posts warmup, actual absent/ticking checks, STOP/drain/export even on timeout/failure. Check terminal and suite_complete rather than filename incomplete. K2r1 API compile fail, r2 world-name refusal, r3 unsafe committed read during in-flight ACK. Observe committed projection only after lane.metrics().inFlight() false, continue Posts and absence/no-write checks; never sleep on server.
- chunk-method
  - Material: [Frozen baseline](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip).
  - Material Kind: Earlier native scoped PASS and raw audit references.
  - Description: K2r4 JDK25/NeoForge 26.3.0.103, 119 source hashes, build/client exit0, PASS_K2_SCOPED. 80 plan+172 external cells; actual falling sand obstructed walk; 80 absent +101 driver Posts absent, zero writes; rejoin actual office registration cursor709, exactly one create/commission, foreign edit preserved. K2r4-PASS-original.zip, K2r4-SOURCE-original.zip, K2r4-SLUTGRANSKNING.txt, K2-JOURNALGRANSKARE and negative r3 raw. Use actual negative sand witness, not synthetic proof of general room function.

## Preservation And Fidelity

- Preservation State: Exact source and raw archives remain in baseline.
- Fidelity Notes: Actual observed method scope and explicit negative outcomes; no conflation with full product acceptance.
- Known Losses: Detailed per-scenario logs remain in original archived materials.

## Interpretation Limits

- Does Not Prove: Full lease/rent/worker/closure, all vanilla ingress, product startup or G-U0 functional profile parity.
- Must Not Be Treated As: A mandate to rerun already accepted method or use synthetic positive premises to activate offscreen business.
- Not Yet Used As: G-U0 acceptance.

## References

- [BEVIS-OCH-BESLUT.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/BEVIS-OCH-BESLUT.md`, lines 98–103.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](001-verification.trace.md)
  - Value: SR48KNNBNx5BmwFKfAwJ2KvXRqJ5vU27PbAAwLAJvJc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: z8uBY-LvaSlpu6aOabFYrSflffXQfWQM61kf8s5LseU