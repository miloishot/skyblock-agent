package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.ArrayList;
import java.util.List;

/** Pure snapshot for a future world-space build overlay and debug HUD; ghosts are never real blocks. */
public final class BuildDebugModel {
    public enum GhostState { NEXT, PENDING, VALID_TARGET, SUPPORT_FACE, COMPLETED, REJECTED }
    public record Ghost(int x, int y, int z, GhostState state, int argb) { }
    public record Snapshot(List<Ghost> ghosts, List<String> hudLines, boolean debugOnly) {
        public Snapshot { ghosts = List.copyOf(ghosts); hudLines = List.copyOf(hudLines); }
    }
    private BuildDebugModel() { }
    public static Snapshot snapshot(BuildPlanner.Plan plan, int completedCount, int rejectedCount, boolean overlayEnabled, String phase, String reason) {
        List<Ghost> ghosts = new ArrayList<>();
        List<String> hud = new ArrayList<>();
        if (plan == null || !plan.accepted()) {
            hud.add("Build debug: no accepted plan (" + (plan == null ? "missing" : plan.reason()) + ")");
            return new Snapshot(ghosts, hud, true);
        }
        List<BuildPlanner.Target> targets = plan.orderedTargets();
        for (int i = 0; i < targets.size(); i++) {
            BuildPlanner.Target t = targets.get(i);
            GhostState state = i < completedCount ? GhostState.COMPLETED : i == completedCount ? GhostState.NEXT : GhostState.PENDING;
            ghosts.add(new Ghost(t.x(), t.y(), t.z(), state, color(state)));
        }
        if (completedCount < targets.size()) {
            BuildPlanner.Target next = targets.get(completedCount);
            ghosts.add(new Ghost(next.x(), next.y(), next.z(), GhostState.VALID_TARGET, color(GhostState.VALID_TARGET)));
        }
        hud.add("Build ghosts: total=" + targets.size() + " completed=" + completedCount + " rejected=" + Math.max(0, rejectedCount) + " overlay=" + (overlayEnabled ? "on" : "off"));
        hud.add("Build phase=" + (phase == null ? "unknown" : phase) + " next=" + (completedCount < targets.size() ? targets.get(completedCount) : "none"));
        if (reason != null && !reason.isBlank()) hud.add("Build reason=" + reason);
        hud.add("Debug ghosts only — not real blocks");
        return new Snapshot(ghosts, hud, true);
    }
    public static int color(GhostState state) {
        return switch (state) {
            case NEXT, VALID_TARGET -> 0xFF00FF66; // green: next valid target
            case PENDING -> 0xFFFFFF55;            // yellow: waiting/support needed
            case SUPPORT_FACE -> 0xFF33DDFF;       // cyan: support/face ray
            case COMPLETED -> 0xFF6666FF;          // blue: done
            case REJECTED -> 0xFFFF3333;           // red: blocked/unsafe
        };
    }
}
