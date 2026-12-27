# GroveManDan SuperFarm reconstruction — handoff

## Links

- Draft PR: https://github.com/miloishot/skyblock-agent/pull/1
- Repository: https://github.com/miloishot/skyblock-agent
- Feature branch: `feat/grove-live-foundation-route`
- Local continuation workspace: `C:\Users\USER\OneDrive\Documents\deepseek-harness\superfarm-grove-workspace`

## Current state

### Complete and verified

- Real supplied GroveManDan scan loaded: 480×31×480, 933,317 non-air blocks.
- Exact wheat plot extracted: `src`-adjacent verification snapshot `docs/grove-verification/grove-wheat-farm.schem` — 94×10×93, 80,236 non-air blocks, 20 non-air states.
- Authoritative Swofty Garden config: 480×480 world, 96×96 plots, 5×5 named plots, scan local +240 = world coordinates.
- Extracted wheat module is the `south` plot at world X −47…46, Y −60…−51, Z 49…141.
- Cleared all-Bedrock empty Garden template and metadata in `docs/grove-verification/`.
- Full staged reconstruction on recreated empty Garden completed with **exact=true**, 87,420 footprint cells, 80,236 non-air, **0 mismatches / 0 missing / 0 extra**.
- Uses our original labelled Ruler/InfiniDirt/Hoe/Basket models where applicable and exact state resolver/runtime for fixtures/water/crops/final air holes.
- Full `26.2` unit suite/jar, `26.4` compile and gametest compile passed in 1m11s at the completed-build milestone.
- Replenish research and transcript-derived route models; live single-crop test-tool actual break/replant passed; live normal-walking lane fixture passed 21/22 events with documented timing limitations.

### Current WIP on this branch

- `GroveLiveFoundationRouteGameTest` (`grovelivefoundation`) is the first actual player-action construction route.
- Normal walking via `PathExecutor`; `FlyToStand` fallback when walking fails; no teleport.
- Actual client `useItemOn` + live crosshair/reach validation using named original InfiniDirt/Ruler test items.
- Y0 fully built live: 93 scaffold clicks + 93 Ruler rows = 8,742 footprint Dirt; virtual purse 26,505 → 17,670.
- Y1 hybrid return/flight + first scaffold placement work, but subsequent Ruler aim hits the scaffold's **west face** instead of its **top**. The test is not passing and the PR is draft.

## Next concrete work

1. Fix live route stand/fly positioning so scaffold TOP faces are visible for Y1–Y2 rows.
2. Continue actual player/tool actions for the creator's route phases (channels/gates/water, tillage, ladder/head staircase, crops, Glass roof).
3. Keep exact staged build as acceptance oracle only; do not substitute bulk setBlock phases for the requested live construction route.
4. Full-farm movement/harvest route and real-tick stability remain open.

## Evidence

`docs/grove-verification/` contains compact schematics, plot metadata/grid, creator-route translation, all six transcripts, layer sheet and key logs. Large videos and the interactive visualizer remain in the original workspace `docs\verification\` and are not in git.

## Distinctions

- Original test implementations are **not** real Hypixel/Swofty validation.
- The complete exact build is a staged bulk-model/state-runtime reconstruction, not live item-click/walk-first construction.
- The local automated gametest window closing after tests is normal teardown; it is not the playable farm in normal Lunar Client.
- Do not add automation “humanization” to evade Hypixel anti-cheat/macro detection.
