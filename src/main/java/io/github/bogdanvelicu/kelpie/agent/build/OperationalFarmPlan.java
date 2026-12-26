package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Stages derived only from a loaded farm schematic's palette/entries; no farm coordinates are embedded here. */
public final class OperationalFarmPlan {
    public static final String FARMLAND_PREFIX = "minecraft:farmland", WATER_PREFIX = "minecraft:water", WHEAT_PREFIX = "minecraft:wheat";
    public record Cell(int x, int y, int z, String id) { }
    public record Extrusion(int x, int z, int dy, BuilderWandModel.Face face, int fills) { }
    public enum ToolStage { HOE_OF_GREATEST_TILLING, PRISMAPUMP, BASKET_OF_SEEDS }
    private final List<Cell> farmland, water, wheat, stone, seeds, extrusions;
    private OperationalFarmPlan(List<Cell> f, List<Cell> w, List<Cell> h, List<Cell> st, List<Cell> s, List<Cell> e) { farmland=f; water=w; wheat=h; stone=st; seeds=s; extrusions=e; }
    public static OperationalFarmPlan fromSchematic(SchematicLoader.Schematic schematic, int originX, int originY, int originZ) {
        List<Cell> f = new ArrayList<>(), w = new ArrayList<>(), h = new ArrayList<>(), st = new ArrayList<>();
        for (var b : schematic.blocks()) {
            Cell c = new Cell(originX + b.x(), originY + b.y(), originZ + b.z(), b.blockId());
            if (b.blockId().startsWith(FARMLAND_PREFIX)) f.add(c);
            else if (b.blockId().startsWith(WATER_PREFIX)) w.add(c);
            else if (b.blockId().startsWith(WHEAT_PREFIX)) h.add(c);
            else if (b.blockId().equals("minecraft:stone")) st.add(c);
        }
        f.sort(Comparator.comparingInt(Cell::x).thenComparingInt(Cell::z));
        Map<Integer, List<Cell>> lanes = new LinkedHashMap<>();
        for (Cell c : f) lanes.computeIfAbsent(c.x(), k -> new ArrayList<>()).add(c);
        List<Cell> seeds = new ArrayList<>(), ext = new ArrayList<>();
        for (var lane : lanes.values()) {
            int maxZ = lane.stream().mapToInt(Cell::z).max().orElseThrow();
            Cell southEnd = lane.stream().filter(c -> c.z() == maxZ).findFirst().orElseThrow();
            // Seed is a single Dirt block at the far end of this bed; every other bed cell is one NORTH-face wand fill.
            // Coarse dirt is deliberate: plain Dirt placed above the FLAT world's grass floor can be converted to
            // grass by random ticks, corrupting the bed midway through the build. Coarse dirt never converts and our
            // labelled Hoe test double tills it to the schematic farmland cells.
            seeds.add(new Cell(southEnd.x(), southEnd.y(), southEnd.z(), "minecraft:coarse_dirt"));
            for (int z = maxZ - 1; z >= lane.stream().mapToInt(Cell::z).min().orElseThrow(); z--) {
                int targetZ = z;
                Cell c = lane.stream().filter(q -> q.z() == targetZ).findFirst().orElse(null);
                if (c != null) ext.add(new Cell(c.x(), c.y(), targetZ, "wand:" + c.x() + "," + c.y() + "," + targetZ));
            }
        }
        // Every extrusion record is one click; z is the NEWLY filled Dirt cell's z. Face NORTH extends -z.
        return new OperationalFarmPlan(List.copyOf(f), List.copyOf(w), List.copyOf(h), List.copyOf(st), List.copyOf(seeds), List.copyOf(ext));
    }
    public List<Cell> farmland() { return farmland; } public List<Cell> water() { return water; } public List<Cell> wheat() { return wheat; }
    public List<Cell> structuralStone() { return stone; }
    public List<Cell> seedDirt() { return seeds; }
    /** Each item is one NORTH-face click; its x/z is the newly filled cell, so origin is the same x at z+1. */
    public List<Cell> northFaceExtrusions() { return extrusions; }
    public static List<ToolStage> toolStages() { return List.of(ToolStage.values()); }
}
