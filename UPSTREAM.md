# Upstream provenance

## Kelpie

- **Upstream project:** [bogdan-velicu/kelpie](https://github.com/bogdan-velicu/kelpie)
- **Upstream version metadata:** `mod.version=0.2.0`
- **Pinned commit:** `ad4cf970dd7f0faa3bc3fafad3099d801b46eed8` (2026-12-24T10:06:00Z)
- **Snapshot imported:** 2026-12-25
- **Upstream licence:** GPL-3.0-only (see [LICENSE](LICENSE) and [THIRD_PARTY.md](THIRD_PARTY.md))
- **Source snapshot used:** audited GitHub source archive for the pinned commit; 475 copied files initially matched the audited extraction byte-for-byte (SHA-256 per file).

## What this repository is

This is the private SkyAgent fork of Kelpie for personal, non-distributed use. Kelpie remains the work of its authors and contributors; our modifications are recorded in [CHANGES.md](CHANGES.md). The fork keeps the upstream `kelpie` mod id/package for compatibility and adds SkyAgent code under the `agent` subpackage.

Kelpie is licensed under GPL-3.0-only. We may use and modify it privately. If a build is ever shared or distributed, the derivative must remain GPL-3.0-only and the corresponding source and notices must be made available as the licence requires. Nothing here is sold.

## Excluded upstream developer files

The private fork does not import upstream `AGENTS.md`, `CLAUDE.md`, or `.github/` developer workflow files. Upstream licence, third-party notices and source are retained. Upstream `docs/` remains for reference; SkyAgent-specific plan and verification records live in the parent workspace's `docs/superpowers/` until moved here.

## Build baseline

- Target in this task: `:26.2:test` and `:26.2:jar`
- Gradle wrapper: Gradle 9.9.4 from `https://services.gradle.org/distributions/gradle-9.9.4-bin.zip`
- Java: 25
- No upstream release jar, `:26.2:play`, devbridge, or live server connection was used for the baseline.

Build/test results are recorded in the parent workspace's `docs/verification/2026-12-25-kelpie-fork-baseline.md`.
