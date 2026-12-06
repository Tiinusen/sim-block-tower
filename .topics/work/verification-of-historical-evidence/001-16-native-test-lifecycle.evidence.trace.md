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
  - Created At: 2026-12-03 14:30:46
  - Authors: Forge (ChatGPT)
  - Why: Preserve K2 build/start/oracle distinction and link later actual test-environment outcome.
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
  - Material: `I0.18zk` historical baseline (provenance only).
  - Material Kind: Prior native event evidence and exact source reference.
  - Description: A0B2Probe obtains WorldClocks.OVERWORLD from world.registryAccess().getOrThrow and world.clockManager().getInstance(clock).totalTicks(); raw B2_CLOCK_OCCURRENCE 65→48065→24065→65 preserves original occurrence. getGameTime is not normal calendar authority. B1.1.1 46 rows/44 unique keys = 36 PASS, 8 NOT_RUN; B2 43 rows/34 keys = 27 PASS, 7 NOT_RUN. Duplicate rows do not raise test count. A0-B1.1.1-RAW-38PASS-0FAIL-8NOTRUN-original.zip and A0-B2-20261125-REAL-27PASS-0FAIL-7NOTRUN-original.zip retained.
- startup
  - Material: [Exact baseline test launcher and verification recipes](../../../experiments/preserved/native-launcher-recipes/source-manifest.json).
  - Material Kind: Earlier source and method reports; 19 selected source/configuration files from the exact I0.18zk baseline, not an active launcher.
  - Description: A3ClientAutoShutdown.java Dist.CLIENT ClientTickEvent.Post, marker +20 ticks Minecraft.stop; an older scaffold contract described +200 client ticks (~10 seconds), five-second fixture staging then activity at about ten seconds after entry, and 20 server ticks between scenarios. These are historical launcher versions, not a single timeless timing contract. Preserve the session-specific marker, exact test-only environment, terminal verification, normal client shutdown and diagnostic export on failure, not the obsolete fixed delays; never kill the JVM to manufacture cleanup. The earlier guard restricted automatic start to a local singleplayer integrated Creative flat world with exactly one player, excluded ordinary survival/dedicated server, and kept the manual `/a3 test` command as diagnostic fallback. Later genuine multiplayer testing requires its own explicitly isolated profile, not relaxation of the old guard. Windows script success exit before failpause. Creative superflat isolated world, no name requirement, 200 Posts warmup, actual absent/ticking checks, STOP/drain/export even on timeout/failure. Check terminal and suite_complete rather than filename incomplete. B1 missing TEST-CLIENT-OPTIONS.defaults.txt and K3r1 module-loading failure remain distinct startup failures (historical visual witnesses, not test oracles). K2r1 API compile fail, r2 world-name refusal, r3 unsafe committed read during in-flight ACK. Observe committed projection only after lane.metrics().inFlight() false, continue Posts and absence/no-write checks; never sleep on server. The preserved launcher scripts demonstrate preflight manifest and Mixin namespace checks; refuse existing saves/session markers; configure defaults before token creation; check process exit, claimed token, ready token and ordered result; export saved regions only after shutdown, refuse reparse points, compare source/copy hashes and keep negative logs. The restart recipe requires an explicitly validated stage-one export and the same disposable save before authorizing a second session. Capacity export includes watchdog/heartbeat and identity/terminal checks; do not treat a ready marker alone as proof. In the historical Z fixture the ordinary step deadline was 60 s, ride step 120 s, no-progress 25 s and client heartbeat watchdog 40 s after actual server start. These are fixture diagnostics, not gameplay timing targets. A fully frozen JVM/OS may still require operator shutdown and cannot be reported as a successful drain/export. Preserve failed or timed-out evidence rather than extending a deadline to obtain a PASS. Historic MDK download targets mutable main; actual future launcher must pin compatible inputs and use disposable dist/test routing. These recipes were byte-verified, not run on Windows in this migration.
- historical-export-oracle
  - Material: Older D1 source revisions; selected v23 and v29 reduced native evidence.
  - Material Kind: Reported historical exporter failures and subsequently recovered suite outcomes.
  - Description: v23 initially compiled and closed normally but PowerShell GetFullPath rejected illegal path characters before export; this did not establish a movement failure or success. v23.1 recovery supplied the actual M41–M44 evidence. v29 initially refused automatic export when the selected latest event was fixture_cleanup; the original twelve JT results and separate suite_complete later established scoped 12/12 technical PASS. Preserve incomplete diagnostic exports, verify suite identity and terminal separately, and never convert cleanup or process exit into PASS. Historical D1 specified onboardAccessibility:false, narrator:0, narratorHotkey:false, soundCategory_music:0.0 and later fullscreen:true for the isolated test client only; no change to the user's normal Minecraft settings. Lock one shared fixture marker for an automatic suite; if its environment becomes unavailable report a conflict, not a silently relocated fixture.
- chunk-method
  - Material: `I0.18zk` historical baseline (provenance only).
  - Material Kind: Earlier native scoped PASS and raw audit references.
  - Description: Historical K2r1 failed actual build on the clock API; r2 reused the previously validated WorldClocks API, with 169/171 source hashes unchanged including all 137 src members. Actual r2 build/client exit0 did not run the fixture because the world name New World was rejected. r3 corrected the start/terminal harness and reached step104/110, but its projection observer read during commit pending and failed; normal shutdown and FAIL export worked. r4 corrected the observer only, with actual r3 journal replay and a delayed-ACK local negative check. Do not equate any of these harness/build events with a new product-method failure or successful runtime. K2r4 JDK25/NeoForge 26.3.0.103, 119 source hashes, build/client exit0, PASS_K2_SCOPED. 80 plan+172 external cells; actual falling sand obstructed walk; 80 absent +101 driver Posts absent, zero writes; rejoin actual office registration cursor709, exactly one create/commission, foreign edit preserved. K2r4-PASS-original.zip, K2r4-SOURCE-original.zip, K2r4-SLUTGRANSKNING.txt, K2-JOURNALGRANSKARE and negative r3 raw. Use actual negative sand witness, not synthetic proof of general room function.

- historical-delivery-context
  - Material: [Selected historical checks](../../../experiments/preserved/native-launcher-recipes/historical-profiles/selected-check-manifest.json), [build/config profiles](../../../experiments/preserved/native-launcher-recipes/historical-profiles/config-pool.json), [other test configurations](../../../experiments/preserved/native-launcher-recipes/historical-profiles/other-config-pool.json), [run-control metadata](../../../experiments/preserved/native-launcher-recipes/historical-profiles/run-control-pool.json), [short historical reports](../../../experiments/preserved/historical-test-logs/evidence/short-report-pool.json), [saved level metadata](../../../experiments/preserved/chunk-boundary-audit/evidence/historical-level-metadata.json).
  - Material Kind: Exact selected historical validators, configurations and condensed reports; not a new native run, not the current default launcher.
  - Description: The selected records retain 67 historical check/source identities (including two exact producer deltas), 86 configuration identities, 74 session/terminal marker identities, 178 already-condensed reports and 20 small saved-level metadata identities. The associated checks reconstruct bytes and verify original hashes and lengths, not runtime semantics. Historical source-only or test-specific declarations do not establish native compatibility; terminal tokens, exit files, preflight manifests and logs must refer to the correct run and original source. Old validators with archive/source-layout dependencies remain recipes, not active tests. Do not recover entire historical worlds for routine grounding; the retained scoped physical and journal witnesses own the tested observations. A short report may add context but cannot extend its evidence scope beyond the recorded test and oracle.

- early-arena-and-oracle-limits
  - Material: Historical TESTINSTRUKTIONER.md v6, v7 height-series and v32.1 revisions (member SHA-256 `d0cbde5f67aa3c04bdeb2aa5a8ec7f679f5553e21450af7531985e894d91c0b5`, line 22; `dec9b7fa2659361fba4037c1da52d5e7f8e6a706cfd5033a859c7c466d7fcd13`, lines 25–37; `7248e9360e590e2625d787ae6c53dcd5f06e484d4852e844eb2d0f37d9668c68`, lines 1–27).
  - Material Kind: Exact historical test-instruction observations; not a new native execution.
  - Description: v6 searched nearby loaded flat 13×12 fixtures with two blocks of clear air. No eligible arena means INCONCLUSIVE_ENVIRONMENT, not a movement failure; never kill ambient mobs, disable spawning or overwrite existing builds to force a result. The early height-series diagnostics retained at most 800 tick positions, 160 nodes per path and 12 active path versions; `route_trace_truncated` explicitly indicates exceeded capacity. These are historical fixture limits, not current product thresholds. v32 FP0 reported BOARDING_DOOR_NOT_OPEN and FP1–FP9 were inconclusive because incorrect residual door halves contaminated the arena. v32.1 proposed correcting the harness and retaining the ten distinct scenarios; the instruction itself is not a successful rerun. Technical PASS cannot substitute for observed visual motion. Identify every result by version, suite and source, not a bare Q/FP identifier: planned cases may be reused for different scenarios in later suites. Preserve environment, actual failure, incomplete trace and planned-but-not-run as different states.

- early-suite-isolation-and-buffered-observation
  - Material: Historical A3 v9, v10, v13 and v15 change reports; exact source identities in [permanent source identities](../../../experiments/preserved/source-provenance/source-members.json), group `A3-early-change-reports`.
  - Material Kind: Source-reported fixture and diagnostic lifecycle, not new runtime evidence.
  - Description: `NavSuite.fixedSite` is captured at suite start and reused across cases even if the player subsequently moves; `suite_origin_locked/reused` records identity and step. If a body prevents the intended controlled stimulus, do not relocate it or count the test as successful. v13 corrected the omitted last-fixture cleanup after v12's suite_complete; a terminal label alone does not establish cleanup. Protect against simultaneous active suites/legacy commands. v15 buffers at most 128 observation rows or flushes at terminal outcome, not a disk write per NPC per tick. Sudden JVM loss may lose the last buffer: require the actual terminal report and distinguish partial trace, NOT_RUN and FAIL. No mandate to retain every routine raw event; preserve decisive negative and positive witnesses with sufficient source identity and scope. No historical timing constant is imposed on the future launcher.

- scoped-test-environment-versus-product-freedom
  - Material: [Historical I0.17k and I0.17s planning source identities](../../../experiments/preserved/source-provenance/source-members.json), group `historical-development-plans`.
  - Material Kind: Reported historical fixture-specific instruction and local API-model observation, not new runtime evidence.
  - Description: The operator requested suppression of unintended natural mob spawning for a particular disposable K3 diagnostic batch; I0.17k proposed and locally verified `SPAWN_MOBS=false` set/readback, with the historical native outcome not established by that report; the later [K3r4a observation](001-7-k3-method.evidence.trace.md) records false spawning and no removals. A narrowly justified, logged cleanup of only unintended unowned mobs in the fixture was allowed if needed; preserve test actors, registered NPCs and players. This differs from early open-world arena search which refused to alter ambient mobs to manufacture a result. Never generalize the diagnostic exception to ordinary production, Chaos Monkey or scenarios whose intended stimulus is natural spawning/collision. Preserve actual environmental blockers and explicit test scope.

## Preservation And Fidelity

- Preservation State: [Selected K2/K3/storage probe sources](../../../experiments/preserved/chunk-boundary-audit/retained-test-source-manifest.json) and [visual incident witnesses](../../../experiments/preserved/visual-observations/source-manifest.json) are preserved; probe sources are not a second production tree. The selected launchers are reference material and must not be used as the current default test route; preservation and retirement follow the shared policy.
- Fidelity Notes: Actual observed method scope and explicit negative outcomes; no conflation with full product acceptance.
- Known Losses: Detailed intermediate logs are reduced by scope; historic native launchers depend on production and MDK inputs that have not yet been ported.

## Interpretation Limits

- Does Not Prove: Full lease/rent/worker/closure, all vanilla ingress, product startup or G-U0 functional profile parity.
- Must Not Be Treated As: A mandate to rerun already accepted method or use synthetic positive premises to activate offscreen business.
- Not Yet Used As: G-U0 acceptance.

## References

- `BEVIS-OCH-BESLUT.md` (historical source locator) — archive member `DOKUMENTATION/BEVIS-OCH-BESLUT.md`, lines 98–103.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](../../specification/verification/001-verification.trace.md)
  - Value: cBsr__rKKm43Tt0X1MHIFjiqBvqlKK6avS0zEofdcmw

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: RtUsHF6HSl9bJqprD5VGQqxg8QSktSDEyM2CVIIwk6M