# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:29
  - Trace: [001-construction.trace.md](001-construction.trace.md)
  - Origin:
    - [relative](001-construction.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:00:32
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Context-sensitive design tools and previews
  - Status: ready/local

---

# Context-sensitive design tools and previews

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Context-sensitive design tools and previews

- Room/construction tool places a valid marker/tripod. Show only actually applicable options; auto-select single valid design, right-click menu for multiple, explain none. Moving marker tries last design only after server revalidation. Preview alternates glasslike/blinking indication and target material. Manual block-by-block or purchased crew order using intended payment at marker. Marker, selected design, preview/quote, purchase and completion are distinct; no hidden purchase on invalid selection.
- Room tool rejects overlaps with rooms, shafts and registered volumes precisely, no off-by-one tiles. Ground floor may buy zone first and room second. Choose room type before optional design variant; submenu only if custom designs exist; standard valid where type allows. PoC Room Design Tablet selects existing rooms but did NOT offer room Disable/Enable; new authorized room Disable is a separate lease-ending action, not lift Disable.
- Construction tool handles wall, facade, floor, roof, lift, stairs, escalator and delete/demolition. Some transit may occupy corridor-adjacent part of broad room volume without physical collision; shaft competes with reserved room space. Snap to registered upper/lower connections, not raw block recognition. Existing lift selection offers context-valid upward/downward extension, cars, configuration, Disable and safe maintenance-door opening. Safety lifecycle remains Fleet-owned.
- Exact left/right click hierarchy, contextual error messages and final UX are open; preserve PoC conditional experience, not assumed correctness.

## Basis

D1 §§6.1–6.3; [transport work access](../transport/001-6-safe-work-access.decision.trace.md).

## Consequences

Server must revalidate every acquisition/command. Room edit, transfer and disable contracts are in room lifecycle rules, not tool UI authority.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 237–263.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-construction.trace.md](001-construction.trace.md)
  - Value: diI2uFZHOwlWx8ta8OiL_SjkhsrEt4xLpaHdOuxifFM

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: gk__-Lxpxli15W5Q46wMxRenaCc2pSpXLztobMtWiA4