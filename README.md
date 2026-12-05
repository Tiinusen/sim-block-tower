# SimBlockTower

A Minecraft tower-management simulation inspired by SimTower.

Start with the [Project](.topics/001-sim-block-tower.project.trace.md), [Roles](.topics/roles/001-roles.trace.md) and [migration gate](.topics/verification/001-2-migration-acceptance.condition.trace.md). The [engineering boundary](.topics/engineering/001-1-build-output-boundary.decision.trace.md) defines the build and preservation layout.

Open the root in VS Code. The default test task currently runs the preserved guided-lift headless checks (JDK 21, Python 3 and Make); the main build remains blocked pending source consolidation. `make test EXPERIMENT=frozen-source` reconstructs the exact inactive source transfer for inspection. The semantic model is adopted; begin with the qualified [source-activation work area](.topics/work/source-activation/001-source-activation.task.trace.md) and its actual execution scope. `make clean` removes only disposable `dist/` output.
