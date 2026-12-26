package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Compact dry structural crop-bed module for the Builder's Wand TEST DOUBLE. This is not an operational Hypixel farm
 * and not the full 5-plot Farming Council tutorial: no water, trapdoors, tilling, crops, signs or stairs yet.
 * Layout: 3 disconnected Dirt beds (x offsets 0,2,4; length 3 along z), separated by 2 Stone channels (x offsets 1,3),
 * all resting on the test floor. Each bed is grown from its 3-block seed row upward to 3 Dirt layers by separate wand
 * uses; the Stone channels are ordinary seed-only structure. Bed separation is deliberate: the real wand extends a
 * connected same-type surface, so air/water gaps must stay gaps and each lane needs its own click.
 */
public final class StructuralFarmBlueprint {
    public static final String DIRT = "minecraft:dirt", STONE = "minecraft:stone";
    public record Block(int x, int y, int z, String id) { }
    public record Pass(int layer, int lane, String blockId, int originX, int originY, int originZ, int expectedFills) { }
    private final int originX, originY, originZ;
    private final List<Block> blocks;
    private final List<Pass> passes;
    private StructuralFarmBlueprint(int x, int y, int z) {
        originX = x; originY = y; originZ = z;
        List<Block> b = new ArrayList<>();
        for (int lx : new int[]{0, 2, 4}) for (int lz = 0; lz < 3; lz++) for (int ly = 0; ly < 3; ly++) b.add(new Block(x + lx, y + ly, z + lz, DIRT));
        for (int cx : new int[]{1, 3}) for (int cz = 0; cz < 3; cz++) b.add(new Block(x + cx, y, z + cz, STONE));
        blocks = List.copyOf(b);
        List<Pass> p = new ArrayList<>();
        for (int layer = 1; layer <= 2; layer++) for (int lane : new int[]{0, 2, 4}) {
            p.add(new Pass(layer, lane, DIRT, x + lane, y + layer - 1, z, 3));
        }
        passes = List.copyOf(p);
    }
    public static StructuralFarmBlueprint compactDryPrototype(int originX, int originY, int originZ) { return new StructuralFarmBlueprint(originX, originY, originZ); }
    public int originX() { return originX; } public int originY() { return originY; } public int originZ() { return originZ; }
    public List<Block> blocks() { return blocks; }
    /** Six uses: layer y+1 and y+2, once per disconnected Dirt lane, each clicking the UP face of the current top row. */
    public List<Pass> extrusionPasses() { return passes; }
    public Map<String, Integer> materialCounts() {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (Block b : blocks) m.merge(b.id(), 1, Integer::sum);
        return m;
    }
    public List<Block> seedBlocks() { return blocks.stream().filter(b -> b.y() == originY).toList(); }
    public int width() { return 5; } public int height() { return 3; } public int length() { return 3; }
}
