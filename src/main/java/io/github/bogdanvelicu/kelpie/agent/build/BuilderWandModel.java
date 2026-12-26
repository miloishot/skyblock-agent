package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure documented Builder's Wand model used by the flat-world test double and planner tests. It is NOT Hypixel server
 * code: same-type connected faces in the clicked plane are copied one cell along the clicked face normal, capped at
 * 241 blocks per use, consuming inventory first then virtual wand storage. {@link #undoTargets(Plan)} is the payload
 * for the single "undo last use" operation; callers perform the world/inventory mutation themselves.
 */
public final class BuilderWandModel {
    public static final int MAX_BLOCKS_PER_USE = 241;
    /** Community-measured 54-stack wand storage capacity; the exact live slot rules are not officially documented. */
    public static final int WAND_STORAGE_STACKS = 54;
    public static final int WAND_STORAGE_CAPACITY = WAND_STORAGE_STACKS * 64;
    public enum Face {
        NORTH(0,0,-1), SOUTH(0,0,1), WEST(-1,0,0), EAST(1,0,0), TOP(0,1,0), BOTTOM(0,-1,0);
        public final int dx, dy, dz;
        Face(int dx,int dy,int dz){this.dx=dx;this.dy=dy;this.dz=dz;}
    }
    public record Target(int x, int y, int z) { }
    public record Plan(List<Target> fills, int connectedSeedBlocks, int inventoryUsed, int storageUsed, String reason) {
        public Plan { fills = List.copyOf(fills); }
        public boolean filled() { return !fills.isEmpty(); }
    }
    public record FundedPlan(Plan plan, int coinsUsed, int purseAfter, boolean infiniDirtSupplied) { }
    public interface World {
        boolean sameType(int x, int y, int z, String blockId);
        boolean air(int x, int y, int z);
    }
    private BuilderWandModel() { }
    public static Plan plan(String blockId, int originX, int originY, int originZ, Face face,
                            int inventoryAvailable, int storageAvailable, World world) {
        if (blockId == null || blockId.isBlank() || face == null || world == null)
            return new Plan(List.of(), 0, 0, 0, "invalid_wand_request");
        if (!world.sameType(originX,originY,originZ,blockId))
            return new Plan(List.of(), 0, 0, 0, "clicked_block_not_target_type");
        int inv = Math.max(0, inventoryAvailable), storage = Math.min(WAND_STORAGE_CAPACITY, Math.max(0, storageAvailable));
        int limit = Math.min(MAX_BLOCKS_PER_USE, inv + storage);
        if (limit <= 0) return new Plan(List.of(), 0, 0, 0, "no_blocks_in_inventory_or_wand_storage");
        int[] translate = {face.dx, face.dy, face.dz};
        int[][] offsets;
        // For NORTH/SOUTH the plane is XY; for WEST/EAST it is YZ; for TOP/BOTTOM it is XZ.
        if (face.dx != 0) offsets = new int[][]{{0,-1,-1},{0,-1,0},{0,-1,1},{0,0,-1},{0,0,1},{0,1,-1},{0,1,0},{0,1,1}};
        else if (face.dy != 0) offsets = new int[][]{{-1,0,-1},{-1,0,0},{-1,0,1},{0,0,-1},{0,0,1},{1,0,-1},{1,0,0},{1,0,1}};
        else offsets = new int[][]{{-1,-1,0},{-1,0,0},{-1,1,0},{0,-1,0},{0,1,0},{1,-1,0},{1,0,0},{1,1,0}};
        Set<Target> seen = new HashSet<>();
        ArrayDeque<Target> queue = new ArrayDeque<>();
        List<Target> seed = new ArrayList<>();
        Target origin = new Target(originX, originY, originZ);
        queue.add(origin); seen.add(origin); seed.add(origin);
        while (!queue.isEmpty()) {
            Target cur = queue.poll();
            for (int[] o : offsets) {
                int nx = cur.x() + o[0], ny = cur.y() + o[1], nz = cur.z() + o[2];
                Target n = new Target(nx, ny, nz);
                if (!seen.contains(n) && world.sameType(nx,ny,nz,blockId) && world.air(nx + translate[0], ny + translate[1], nz + translate[2])) {
                    seen.add(n); queue.add(n); seed.add(n);
                }
            }
        }
        List<Target> fill = new ArrayList<>();
        Set<Target> fillSeen = new HashSet<>();
        for (Target s : seed) {
            Target t = new Target(s.x() + translate[0], s.y() + translate[1], s.z() + translate[2]);
            if (world.air(t.x(), t.y(), t.z()) && fillSeen.add(t)) fill.add(t);
        }
        if (fill.isEmpty()) return new Plan(List.of(), seed.size(), 0, 0, "no_air_faces_to_extend");
        // The server reports the full requested count and refuses the whole use when it exceeds 241 (#/241); it does
        // not silently place a 241-block prefix. Split the build into smaller connected passes instead.
        if (fill.size() > MAX_BLOCKS_PER_USE)
            return new Plan(List.of(), seed.size(), 0, 0, "exceeds_241_limit:" + fill.size() + "/241");
        int allowed = Math.min(fill.size(), inv + storage);
        List<Target> actual = List.copyOf(fill.subList(0, allowed));
        int fromInventory = Math.min(allowed, inv);
        return new Plan(actual, seed.size(), fromInventory, allowed - fromInventory,
                allowed < fill.size() ? "insufficient_blocks_partial" : "connected_faces_extended");
    }
    /** Single-use undo payload: restore these cells to air and refund the reported source counts. */
    public static List<Target> undoTargets(Plan plan) {
        if (plan == null) return List.of();
        List<Target> reversed = new ArrayList<>(plan.fills());
        java.util.Collections.reverse(reversed);
        return List.copyOf(reversed);
    }
    /**
     * Grand Architect with an InfiniDirt Wand stored inside this Builder's Wand. Ordinary Dirt inventory/storage is
     * used first; only the remainder is funded by the InfiniDirt item at one coin per placed Dirt block. The item is
     * never consumed as a Dirt block and only Dirt can be funded. Caller must still require a live face click through
     * the normal Ruler/Wand interaction path; this pure supply calculation performs no world raycast itself.
     */
    public static FundedPlan planWithInfiniDirt(String blockId,int originX,int originY,int originZ,Face face,int inventoryDirt,int storageDirt,boolean infiniDirtWandInStorage,int purse,World world) {
        boolean usable=infiniDirtWandInStorage&&"minecraft:dirt".equals(blockId)&&purse>0;
        int extra=usable?purse:0;
        // Reserve one storage slot for the InfiniDirt item itself; storage Dirt count is separate from that item slot.
        int storageBudget=Math.min(WAND_STORAGE_CAPACITY-(infiniDirtWandInStorage?1:0),Math.max(0,storageDirt)+extra);
        Plan raw=plan(blockId,originX,originY,originZ,face,inventoryDirt,storageBudget,world);
        if(!raw.filled()) return new FundedPlan(raw,0,Math.max(0,purse),false);
        int fromInventory=raw.inventoryUsed(); int ordinaryStorageUsed=Math.min(Math.max(0,storageDirt),raw.storageUsed());
        int coins=raw.fills().size()-fromInventory-ordinaryStorageUsed;
        if(coins>0&&!usable) return new FundedPlan(new Plan(List.of(),raw.connectedSeedBlocks(),0,0,"insufficient_blocks_partial"),0,Math.max(0,purse),false);
        if(coins>purse) return new FundedPlan(new Plan(List.of(),raw.connectedSeedBlocks(),0,0,"insufficient_coins"),0,Math.max(0,purse),false);
        String reason=coins>0?"infini_dirt_funded_connected_faces":raw.reason().replace("insufficient_blocks_partial","connected_faces_extended");
        return new FundedPlan(new Plan(raw.fills(),raw.connectedSeedBlocks(),fromInventory,ordinaryStorageUsed,reason),coins,Math.max(0,purse)-coins,coins>0);
    }
}
