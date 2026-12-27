# Creator's SuperFarm 8.0 wheat build route — working translation of Part 1

Source: `docs/verification/transcripts/y5oeogHvz5E.txt` (Whisper auto-transcription of the supplied creator video, partly garbled Dutch/English). This is a route outline, not yet a coordinate-exact executable script. Exact directions/counts must be reconciled against frames and the verified `grove-wheat-farm.schem` before live execution.

## Goal the user wants

Not merely an exact final bulk fixture: the full **build order and setup route from a cleared plot** using the creator's actual staging, so the farm can be built and understood in-game. Final state and material counts are already verified; the missing deliverable is this live route.

## Route phases described by the creator

1. **Choose the plot and viewing/building direction.**
   - Creator builds wheat/carrot/potato/nether wart together in the same farm.
   - Chooses a direction toward the side of the plot; goes to the opposite side and works back in the chosen direction.
2. **Foundation.**
   - Make the first Dirt layer over the plot, then build three Dirt layers high.
3. **Starter striped pattern.**
   - From one end: one layer/row of Dirt, skip one, then five Dirt rows; repeat to establish the striped module. The creator says copy until 15 rows of 5 are in place, leaving a start point/open end.
   - Copy that laid pattern again two blocks higher.
4. **Soul Sand infill.**
   - Go to each empty gap in the pattern and fill it with a Soul Sand row.
   - For the last row use a single Soul Sand row and fill the row with four Dirt blocks.
5. **Channels, water gates and boundaries.**
   - Approx. five blocks to the side lay Dirt rows (creator says 1,1,2,3 rows).
   - Buy/place Oak Fence Gates with the Builder's Ruler and open them at the channel ends.
   - Close the end with the InfiniDirt Wand, then fill Soul Sand/channel area with water; opened fence gates let water through without spilling out.
6. **Carrot/potato tillage template.**
   - Till four rows of Dirt, then the three-Dirt row.
   - Return to the start row; place fence gates and count ten blocks; block the tenth, remove the water on that side, then remove those gates again.
   - Cut inward: break the Dirt directly after the gate and cut a small triangular inset. Place a gate at the last needed point, suck out water, remove the remaining blocks.
   - Use the InfiniDirt Wand to turn Soul Sand into Dirt where needed; till it. This area is for carrots/potatoes rather than wheat, and also standardises the copy.
7. **Hydration/flow carving.**
   - At the Soul Sand side count 1,2,3 and break at the third; remove four Dirt blocks so two remain; fill with water. The creator says it should flow exactly as shown, hydrating the farmland.
   - Repeat the same inward triangular cut around the row; on later passes skip the last row where it is not needed.
   - Ensure Dirt under water is actually Soul Sand.
   - Till the end rows from the gate position; final farmland should alternate in the same pattern as the reference.
8. **Shortening start rows and first sowing.**
   - In the confusing start section, till the first Dirt row (no crops there; it sets carrot/potato height).
   - Count five blocks; place a gate at the sixth, remove water; cut triangular inset starting one before gate, then remove Dirt there.
   - Replace Soul Sand with Dirt and till; shorten the third row to two blocks and place one Water source.
   - Before building the stair/traversal aid, fill the prepared farmland with crop seeds. On inward cuts put seeds on both sides; most of the row is farmland except its end. The creator shows wheat growing on those positions.
9. **Spawn/traversal stair and Soul Sand buttons.**
   - Return to first corner; go up two blocks and build the other row pattern: skip two rows, make four Dirt rows (not five), repeat. Remove one Dirt row at a time and place Soul Sand as shown.
   - Very important: place **Oak Buttons beneath the Soul Sand rows** so `/setspawn` works there. Use the Builder's Ruler to place buttons under the rows.
   - Build the small stair/traversal feature from Player Heads, Dirt and tilled Farmland. Place a head, Dirt below/head above, till Farmland, step heads one block higher each time; plant small Wheat steps. Till where standing for carrot/potato route.
10. **Ladder wall / hidden-water scaffolding.**
   - Fill the empty rows with Ladders using the Builder's Ruler: break the Dirt/Soul Sand line as before, then place Ladder rows across.
   - Depending on plot, Ladders may face the opposite direction; creator says that is fine.
   - Place a head with water above to verify no spill. Put Dirt over two ladder rows temporarily to hold water while building.
   - At stair return, add two temporary Dirt blocks and two heads where direct head placement is blocked; then remove the temporary Dirt.
   - Add one Dirt, one Dirt row above it, till that Dirt, then place Water; creator warns placing water above Soul Sand/Ladder differs from placing it on tilled Dirt—use the correct support so water fills the channel to the end.
11. **Alternate-row switching ends (upper rows).**
   - Place/open fence gates every ten blocks, still leaving this water in place.
   - Cut the triangular flow path; do not expose the lower crop yet.
   - Remove a ladder, place Soul Sand, fence off so water can be removed safely, then remove Dirt and ladders.
   - Use Builder's Ruler to place Dirt over the wheat rows and till five rows so rows can be walked/changed safely; remove temporary blocks afterward.
   - For the water heads where direct digging/flow cannot be used, dig four cells, place four heads, then place Water above them.
   - Mirror this on the opposite end; there the ten front fence gates are not needed. Count from the placed five Dirt rows: one opening, one gate; break the gate position and place Soul Sand underneath, quickly before affecting crops. Remove water, cut the same three-block triangular inset, remove Dirt, add starter Dirt, and remove ladders.
   - Till the first row and break the three blocks there; place three heads and Water. Repeat at both ends so every row can switch to the next.
12. **Final crops and hidden water.**
   - Till final Dirt and sow seeds from the prepared sides; include end Dirt pieces on both sides.
   - Creator notes one area will not grow because it is covered; place Water in the centre beneath the covered section so it hydrates/grows.
   - Return to side, place a Dirt row, then cover the whole farm with Glass.
13. **Copy the finished plot to other plots.**
   - Sell all sacks so crops are not accidentally collected wrongly.
   - Save the finished wheat build at the Garden desk, go to destination plot (creator names plot 12, and confirms plot 8 also faces correctly), and paste with **no seeds inside** so only farmland/layout copies.
   - Plant the next crop (carrot, potato, nether wart) in the pasted layout. Some plots may face the other direction; choose plots that face the required direction or rotate the module before pasting.

## What is already available to turn this into an executable live route

- Verified final `.schem` and exact full-state snapshot.
- Actual scan positions of every Dirt/Soul Sand/Farmland/Water/Gate/Ladder/Button/Head/Glass block.
- Live-tested original Ruler, Hoe, Basket, InfiniDirt, Prismapump models; state-aware runtime.
- All video frames/transcripts for route verification.

## Next implementation rule

Do not substitute bulk setBlock phases for the route again. The route must be an ordered player-action/tool-action script with real interactions and walk-first/no-teleport movement; the verified final schematic is the acceptance oracle.
