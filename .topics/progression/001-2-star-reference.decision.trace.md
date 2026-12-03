# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:11:25
  - Trace: [001-progression.trace.md](001-progression.trace.md)
  - Origin:
    - [relative](001-progression.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:11:28
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Historical star thresholds and unlock reference
  - Status: ready/local

---

# Historical star thresholds and unlock reference

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Historical star thresholds and unlock reference

- Historical Patrick Coston FAQ: 1 star 0, Lobby/Stairs/Floor/Office/Condo/Fast Food/Standard; 2 stars 300, no special requirement, Single Hotel/Housekeeping/Security/Service; 3 stars 1,000 plus Security, Double/Suite/Retail/Restaurant/Express/Medical/Parking/Ramp/Recycling/Ballroom/Theatre; 4 stars 5,000 plus positive VIP, two suites, functional Medical and Recycling, Metro; 5 stars 10,000 plus Metro placed and functional Recycling, Cathedral; Tower 10,000 plus Cathedral at top.
- Played PC1.0 comparison: 10,000 five stars, >15,000 Tower tied to weekend/wedding. FAQ itself warns of manual/shipped discrepancies. These are comparison values, not newly accepted thresholds. Version-check remaining unlock and star conditions, VIP/suite/parking and historical prestige event before choosing final profile. Confirm actual monument height.

## Basis

D1 §19; [historical FAQ](https://patcoston.com/st/faq.aspx), [PC1.0 reference](https://relentlessoptimizer.com/gaming/2021/03/13/simtower-reference/), not newly checked in this migration.

## Consequences

The explicitly adopted [prestige default](001-1-prestige.decision.trace.md) stays 10,000. Do not infer rules from comparison alone.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1007–1019.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1024–1025.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1039–1041.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-progression.trace.md](001-progression.trace.md)
  - Value: Sd3NvIASjKf4BJYZC8-K6gElzTcY5yHbNrs08rFN1BI

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: hAoBi9Ksal0_zmOAR9IUvRYxbi-C1V3mAPUgHKz5EuM