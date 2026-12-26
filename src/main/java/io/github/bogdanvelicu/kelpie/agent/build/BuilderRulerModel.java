package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure, clearly labelled test model for Builder's Ruler. Public wiki facts: Legendary; Area Planner right-click on a
 * TOP face places a line; Organised Builder sneak-right-click collects a line; left-click storage; max range 241;
 * inventory or ruler storage supplies blocks; no cooldown. Undocumented behavior is our explicit assumption, not a
 * Hypixel claim: line runs horizontally in the player's cardinal facing, begins in the clicked support block's layer
 * one cell in that direction (the clicked top face is the aiming surface, not the first fill), placement stops before
 * the first non-replaceable cell, supply shortage places only what is available, inventory is spent before storage,
 * and collection walks forward from the clicked non-air block through its contiguous same-type run.
 */
public final class BuilderRulerModel {
    public static final int MAX_RANGE = 241;
    public enum Facing { NORTH(0, 0, -1), SOUTH(0, 0, 1), EAST(1, 0, 0), WEST(-1, 0, 0);
        public final int dx, dy, dz; Facing(int dx, int dy, int dz) { this.dx=dx; this.dy=dy; this.dz=dz; } }
    public enum ClickFace { TOP, NORTH, SOUTH, EAST, WEST, BOTTOM }
    public record Target(int x, int y, int z, String blockId) { }
    public record Placement(boolean accepted, List<Target> fills, int inventoryUsed, int storageUsed, int requested, int cappedRequest, String reason) {
        public Placement { fills = List.copyOf(fills); }
        public boolean placed() { return !fills.isEmpty(); }
    }
    public record Collected(List<Target> blocks, boolean stoppedAtObstacle, String reason) {
        public Collected { blocks = List.copyOf(blocks); }
    }
    public interface World { boolean replaceable(int x, int y, int z); boolean blockAt(int x, int y, int z, String blockId); }
    private BuilderRulerModel() { }
    public static Placement planPlacement(String blockId, int supportX, int supportY, int supportZ, ClickFace face, Facing facing,
                                         int requestedLength, int inventoryAvailable, int storageAvailable, World world) {
        if (blockId == null || blockId.isBlank() || face == null || facing == null || world == null || requestedLength < 1 || inventoryAvailable < 0 || storageAvailable < 0)
            return new Placement(false, List.of(), 0, 0, requestedLength, 0, "invalid_ruler_request");
        if (face != ClickFace.TOP) return new Placement(false, List.of(), 0, 0, requestedLength, 0, "requires_clicked_top_face");
        int cap = Math.min(MAX_RANGE, requestedLength);
        int supply = inventoryAvailable + storageAvailable;
        List<Target> fills = new ArrayList<>();
        String reason = "area_planner_line";
        boolean hitObstacle = false, supplyLimited = false;
        for (int i = 1; i <= cap; i++) {
            int x = supportX + facing.dx * i, y = supportY, z = supportZ + facing.dz * i;
            if (!world.replaceable(x, y, z)) { hitObstacle = true; break; }
            if (fills.size() >= supply) { supplyLimited = true; break; }
            fills.add(new Target(x, y, z, blockId));
        }
        if (fills.isEmpty()) return new Placement(false, List.of(), 0, 0, requestedLength, cap, hitObstacle ? "line_blocked_at_first_cell" : "insufficient_supply");
        int invUsed = Math.min(inventoryAvailable, fills.size()), storageUsed = fills.size() - invUsed;
        return new Placement(true, fills, invUsed, storageUsed, requestedLength, cap,
                supplyLimited ? "supply_limited_line" : hitObstacle ? "line_stopped_at_obstacle" : requestedLength > MAX_RANGE ? "capped_at_241" : reason);
    }
    public static Collected planCollect(int originX, int originY, int originZ, Facing facing, int maxLength, World world) {
        if (facing == null || !(world instanceof NamedWorld named) || maxLength < 1) return new Collected(List.of(), false, "invalid_collect_request");
        int cap = Math.min(MAX_RANGE, maxLength);
        String id = named.idAt(originX, originY, originZ);
        if (id == null) return new Collected(List.of(), false, "clicked_block_air");
        List<Target> out = new ArrayList<>();
        for (int i = 0; i < cap; i++) {
            int x = originX + facing.dx * i, y = originY, z = originZ + facing.dz * i;
            String next = named.idAt(x, y, z);
            if (next == null) return new Collected(out, i > 0, i == 0 ? "clicked_block_air" : "line_ended_at_air");
            if (!next.equals(id)) return new Collected(out, true, "line_collect_stopped_at_different_block");
            out.add(new Target(x, y, z, id));
        }
        return new Collected(out, maxLength > MAX_RANGE, maxLength > MAX_RANGE ? "collect_capped_at_241" : "organised_builder_line");
    }
    /** Adapter: callers implement a small finite map of present block ids for the pure collector. */
    public interface NamedWorld extends World { String idAt(int x, int y, int z); }
}
