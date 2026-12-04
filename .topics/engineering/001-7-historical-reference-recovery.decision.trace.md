# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:48:11
  - Trace: [001-engineering.trace.md](001-engineering.trace.md)
  - Origin:
    - [relative](001-engineering.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 15:23:34
  - Authors: Forge (ChatGPT)
  - Why: Separate exact inactive source transfer from source consolidation and implementation.
  - Summary: Exact historical source recovery and evidence retention
  - Status: ready/local

---

# Exact historical source recovery and evidence retention

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: accepted operator direction; archival migration incomplete
- Subject: Preserve technical meaning without permanent delivery archives

- The historical archive family is migration input, not a future knowledge store. Inventory nested members by content SHA-256, compare source versions, distinguish unique code/assets/non-reproducible witnesses from boilerplate, generated outputs and repeated delivery copies. Preserve applicable source as minimal experiments or exact source patches; do not make a second production tree. Preserve exact identity and member locators in machine-readable source manifests. [Source provenance](../../experiments/preserved/source-provenance/source-members.json) identifies the original baseline and referenced document member hashes. Clause locators are historical review citations, never instructions to routinely recover ZIPs. The source manifest is not a second semantic authority.
- Reduce telemetry with knowledge of the producer and final acceptance oracle. Count distinct scenario identities rather than repeated result rows; distinguish provisional PASS before cleanup from final results, model from native execution, and one participant's repeated trips from simultaneous distinct participants. Preserve meaningful negative observations even where the experiment can be rerun. Rerunning source is not proof of an identical stochastic native result.
- Active knowledge belongs in `.topics` with sufficient context, parameters, outcomes, rationale and limits to be understood without inspecting source. Code and reduced evidence are for reproduction and investigation. Use `experiments/<experiment>/evidence/`, or `experiments/preserved/<subject>/` only where there is no natural experiment owner. No extra permanent Markdown report or history bank.
- While migration is unfinished, keep exact original archives and old source indices as temporary review material. The baseline source manifest covers 669 members; the older source index recorded 8256 positions (7442 local, 814 external), 1740 unique deduplicated source members and 1885 verified local positions. These are provenance counts, not acceptance. The temporary [archive-member triage](../../sources/adoption/archive-member-triage.json) records 400 byte-unique nested/input ZIPs, 30,944 non-ZIP member occurrences and 5,909 byte-unique non-ZIP members by actual hash and representative member; its classification is mechanical identity, scoped retention or explicit review queue, not a semantic acceptance receipt. The triage index holds the changing per-category coverage counts and unresolved groups, rather than duplicating those mutable counts in this standing Decision. Original I0.18zk main and supporting source/resource identities are now exactly recoverable through the inactive [frozen source transfer](../../experiments/preserved/frozen-baseline/source-manifest.json): all 329 KALLKOD members and 328 original checksum entries. `make test EXPERIMENT=frozen-source` restores them in disposable dist/test. No active src/main or product build is introduced. Actual main source consolidation, target build, semantic acceptance and destructive archive retirement remain separate gates; exact retained, reconstructable and scoped evidence categories remain distinct. Pure checksum lists and superseded source versions become retirement candidates only after identity and meaningful context are accounted for. The classification is not independent semantic acceptance or deletion authority. Remove the triage index after its audit function closes; it is not a permanent source of truth. Missing original material cannot be classified as examined. The final gate requires no remaining useful knowledge dependent on an archive, not merely a hash pointer to an ignored ZIP.

## Basis

Sigma's archive retirement, low-bloat and single-semantic-authority requirements; inherited historical recovery contract. The original source reports and indexes remain available during this migration only.

## Consequences

Do not commit historical packages or require routine external archive recovery. Keep exact byte provenance and meaningful reproducible witnesses where useful. Do not delete the only copy of unexamined evidence or useful source before qualified review. Do not begin main mod implementation during migration.

## Review Conditions

[Migration acceptance](../verification/001-2-migration-acceptance.condition.trace.md) owns the shared gate.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-engineering.trace.md](001-engineering.trace.md)
  - Value: v-TACm-4ZTebv30SOgk-fyOz64HDJiuSNJ9LOOMOBP8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: pXxycSdgAqUNQhsq8GMukTzaAv6_aejXibO5KpdWwew