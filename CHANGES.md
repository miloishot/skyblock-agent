# SkyAgent changes over Kelpie

This file records modifications made in the private SkyAgent fork. Upstream release notes stay in [CHANGELOG.md](CHANGELOG.md).

## Unreleased

### Fork baseline — 2026-12-25

- Imported Kelpie at `ad4cf970dd7f0faa3bc3fafad3099d801b46eed8`; source initially byte-identical to the audited snapshot.
- Added `UPSTREAM.md`, `CHANGES.md` and this fork notice in `README.md`.
- Extended `.gitignore` for local SkyAgent configuration, logs and the isolated `.mcprofile` game directory.
- No Java source behaviour changed yet.

### Planned (not implemented)

- `agent` layer: owned routines, account scanner, journal/memory, mood and upgrade planner.
- `HandLook` camera extension over Kelpie's `RotationManager`/`PathExecutor` seams.
- Surveyor, local Task Compiler, coverage routes and durable playbooks for dynamic tasks such as tree foraging.
- Jev/DeepSeek leaves with ledger, conservative gates and fail-closed stops.
- Economy automation with Balanced caps and direct-trade approval.
- Host scheduler, unlocked only after supervised soak gates.
