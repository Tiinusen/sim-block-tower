# SimBlockTower

A Minecraft tower-management simulation inspired by SimTower.

The [Project](.topics/001-sim-block-tower.project.trace.md) is the maintained project entry. The [Roles](.topics/roles/001-roles.trace.md) define Sigma and Forge. The English Tiinex semantic migration is submitted as an [independent audit candidate](sources/adoption/audit-candidate.md); the frozen I0.18zk source remains authoritative until the [migration acceptance gate](.topics/verification/001-2-migration-acceptance.condition.trace.md) is satisfied. No active development Tasks or new game implementation are authorized before that gate.

Open the repository root in VS Code. The shared clean task removes only `dist/`. No production build is configured in this migration checkpoint; the [engineering boundary](.topics/engineering/001-1-build-output-boundary.decision.trace.md) governs the later source port and all output routing. Do not treat `.gitignore` as proof that a build writes to the correct directory.

The complete original I0.18zk archive is carried as a temporary migration audit input (not generated output; do not stage it blindly when preparing a Git commit); preserve or recover it by its exact recorded SHA-256. The [source inventory](sources/adoption/source-section-inventory.csv) and [candidate source map](sources/adoption/first-pass-source-map.csv) support independent review; linked candidates are not verified full semantic coverage.
