# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-06 17:18:08
  - Trace: [001-game-roles.trace.md](001-game-roles.trace.md)
  - Origin:
    - [relative](001-game-roles.trace.md)
- Current
  - Current Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-06 17:51:27
  - Authors: Forge (ChatGPT)
  - Why: Apply Sigma-approved project organization and process guidance
  - Summary: Ordinary employee
  - Status: ready/local

---

# Ordinary employee

Maintained game-role specification: NPC employment capacity. Not a Tiinex session-assignment role.

## Current Read

Stable person with legitimate job and individual shift; recruit suitable unemployed first then appropriate external workers. Actual presence and available equipment govern throughput. Office workers and commercial staff use the common employment/schedule/route model; room-specific service profiles specialize work.

## Design Direction

No invented job tiers or specific medical staffing rule; schedule does not prove presence/work, and a manager leaving or dying does not erase individual identities. Do not recruit another active business’s worker. Actual holder/assignment is determined by the server's existing identity, employment, membership, custody and service rules; the role is not the person, current body or transient task. This record is a bounded navigational description of responsibility, not a new independent rule owner. The following Decisions remain authoritative:

- [identity and employment](../people/001-1-identity-and-employment.decision.trace.md)
- [daily schedules](../people/001-2-daily-schedules.decision.trace.md)
- [tenure relocation](../rooms/001-3-tenure-relocation.decision.trace.md)
- [commercial visit profiles](../rooms/001-7-commercial-visit-profiles.decision.trace.md)
- [room definition](../rooms/001-4-room-definition.decision.trace.md)

## Next Artifacts

When implementing or verifying this role, recover its actual domain contracts and applicable work Task. Do not infer implemented features, accepted balance, real holder or product acceptance from this description. A typed Party Role with no Tiinex assignment modes is currently blocked; this maintained domain Topic is usable without granting any machine assignment authority. Reconsider schema only after Anchor's disposition.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-game-roles.trace.md](001-game-roles.trace.md)
  - Value: MzLphtUwDlZ0vXSiCifxjjmjfYPpDbzySVVFbvdgHYg

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 6XRaNrD-viUzr6dxFGjs-Ptuuhj7mf6sfs3sbSmirHU