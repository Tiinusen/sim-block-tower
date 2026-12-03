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
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Exact historical source recovery and evidence retention
  - Status: ready/local

---

# Exact historical source recovery and evidence retention

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Exact historical source recovery and evidence retention

- Use frozen baseline [source member manifest](../../sources/adoption/baseline-member-manifest.csv), original `DOKUMENTATION/SPARBARHET/historik-medlemsindex.csv` and `historik-originalindex.csv`, `raw-archive-index.csv`, `raw-register.csv`, and `REFERENSER/EXTERNT-BEVARADE-ARKIV.csv` as source navigation and provenance, not current work/requirements or new evidence. Old status headings are historical. Earlier K identifiers are provenance; current planning authority belongs to the project and accepted milestones.
- Recover exact earlier source using `python REFERENSER/HAMTA-REFERENS.py <filename> --archive <version>` from extracted baseline; if different candidates choose `--sha`, then `--out <new file>` for verified bytes. Example A3ThreeLaneShaftSuite.java v52. Original member hashes must match; local provenance paths `legacy_*` / `original_path` are not necessarily existing filesystem paths. External reference means request/recover exact missing original from retained parts, not assert it is locally carried. No general historical re-audit or rerun unless concrete question.
- Frozen inventory: 8256 member rows,7442 local,814 external; 1740 unique deduplicated source members,1885 verified local positions; 54 indexed historical raw ZIPs retained alongside direct later result/source packages. Earlier HISTORIK.zip and 41 replaced-file carriers were intentionally not retained inside current baseline; exact external indexes preserve identification. Package integrity via `KONTROLLERA-PAKET.py` from clean extraction, not runtime tests. Raw receipts, exact tested source and known negative outcomes are useful independent of completed work status. Keep evidence raw and hash-addressable; no archive nesting or repeated build binaries merely for convenience.
- The current `sources/adoption` ZIP is a temporary migration input and original evidence retrieval source, not a second production project or an instruction to commit it permanently. Before retirement preserve required exact reference files and evidence in a maintainable structure and qualify provenance/coverage and reduction. Do not lose historical learning by deleting the only source of a counterexample. No premature reduction, publishing or product implementation.

## Basis

Frozen `REFERENSER/LAS-MIG.md`, `00-LAS-MIG.md`, source/member/raw indexes. [Test discipline](../verification/001-1-test-discipline.decision.trace.md) owns when to reuse evidence; this contract owns how to recover exact source.

## Consequences

Preserve precise external availability limitations. The package can support source recovery but is not evidence that every external file has been independently inspected.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [LAS-MIG.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/LAS-MIG.md`, lines 1–7.
- [00-LAS-MIG.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `00-LAS-MIG.md`, lines 16–31.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-engineering.trace.md](001-engineering.trace.md)
  - Value: oOHcW0JYvijZcNwgR2dRCg1BW9n9wjtej62tpxvrjOI

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: T2j4_A4lFcKFhxTnDKpfde0nQFvNiEu0VuywMgDqhZM