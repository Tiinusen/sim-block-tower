# Combined mobility response — isolated post-006 candidate

Run from the workspace with JDK 21 and Python, with assertions enabled:

```
python -B experiments/capacity-and-shared-support/diagnostics/mobility-response/run.py --output dist/test/mobility-response-review
```

The runner stages the exact active Major 006 ledger and unchanged historical
API-double witnesses, freshly compiles the four changed Java sources from
`candidate.json`, and compares full mixed capacity with and without ACK delay,
BOARD recovery, prior adapter oracles, and bounded client retry. The optional
existing stage argument is only for a separately verified disposable local
stage with exact source inputs; the final retained run built a fresh baseline.

The differential late-block fixture imposes two client ticks of collision for
each of eight armed horizontal arrival frames. The original source of the
capacity oracle, real production codec callbacks, server geometry and journal
oracle remain in use. Both fault arms have the same additional registered
player-side egress tile; only the prior and new production overlays differ.
Client ticks report actual partial/blocked poses, not invented ACKs. Eight
bounded local retries per exact armed frame do not change server authority.
Newer frame, release or client change cancels pending local retry. More
frequent diagnostics are opt-in (`-Dsbt.diagnostic.cadence=true`).

`candidate-v2.json` preserves the earlier positive recipe before the stale-frame
hardening and diagnostic gating. `result-summary.json` identifies every actual
attempt and the separately retained raw archive. No compiled output, generated
logs, or raw journal belongs in Git. Neither recipe is native-accepted or
landed. The modeled late collision demonstrates one mechanism; it is not proof
of the actual historical 26-Post native delay. Near egress is for a physically
registered distinct player terminal slot, not a bypass of NPC landing or onward
trip ownership. Ordinary Ctrl+B and Ctrl+V remain unaffected.
