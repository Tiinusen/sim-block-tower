# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:42:57
  - Trace: [001-gameplay.trace.md](001-gameplay.trace.md)
  - Origin:
    - [relative](001-gameplay.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 19:38:19
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Physical tower simulation
  - Status: ready/local

---

# Physical tower simulation

## Decision

- State: inherited rule
- Subject: Physical tower simulation

- Present a real three-dimensional Minecraft tower with a glass facade opposite the fixed corridor, so players can see elevators, stairs and active businesses in a SimTower-like cross-section. Players can enter it, build by hand, change premises, meet residents and influence the same simulation.
- Floors may be extended and remodeled indefinitely. No floor needs a global finished state; individual rooms and construction orders do have lifecycles.
- Every tower has its own economy, staff, properties and membership; several towers can coexist in one Minecraft world.
- Real Minecraft actions have consequences in the same simulated world: NPC death, changed doors, lost keys and other legitimate world changes must matter.
- The server simulation owns logical identity and rules; loaded entities and blocks are physical expressions of it, not parallel logical authorities. Unloaded chunks must not stop legitimate everyday life, economy, travel or logical construction orders.

## Basis

D1 §1 adopts SimTower's experience in a real 3D Minecraft building. Its historical comparison in the preceding source compass is not a new rule set. Later explicit product decisions outrank PoC behavior and earlier drafts; manual intent, version-specific historical observations and API capabilities remain different authority dimensions. The archived A3 status appendix is historical, not a current acceptance ledger.

## Consequences

The management loop is physical construction and access → people’s actual journeys, work and service visits → satisfaction/evaluation and realized economic outcomes → the player’s next development decisions. Transport design is a strategic choice, not just navigation: queueing, capacity and travel time can change whether people complete their plans, receive services or remain satisfied. Complementary businesses and scheduled visitor peaks change demand. Show the causes of room failure, waiting, lower income and idle crews; use believable consequences, not hidden special penalties. Preserve the qualitative SimTower feedback loop without treating the original manual’s illustrative calculations as adopted mod constants. Loaded/offscreen physical guarantees and exceptions are owned by the architecture branch, not by a duplicate game engine.


## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 65–82 and 2088–2100.
- [SimTower user manual](https://manuals.plus/m/a433f22aaf4c1fedd7d2cd5fdcf38572160626e08c2d600f073e684e3869ca5f.pdf) — primary historical experience reference (printed pp. 38, 46, 54, 60–65 explain traffic design, visitor waves, facility evaluation and illustrative stress models; numbers are not adopted mod constants).
- [Patrick Coston FAQ](https://patcoston.com/st/faq.aspx) and [PC 1.0 reference](https://relentlessoptimizer.com/gaming/2021/03/13/simtower-reference/) — version-qualified comparison sources, not universal constants.
- [NeoForge documentation](https://docs.neoforged.net/), [26.3 migration primer](https://docs.neoforged.net/primer/docs/26.3/), [Saved Data](https://docs.neoforged.net/docs/datastorage/saveddata/) — technical references; actual locked version and behavior must be checked before implementation.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-gameplay.trace.md](001-gameplay.trace.md)
  - Value: A_WON6HEDGBq1toYYqzAupjr2qxwVz204FcT2bPKBjY

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: SzObP-m8nCL17s_I1g93rhAsZAjDOqfuVIuCRLjneNw