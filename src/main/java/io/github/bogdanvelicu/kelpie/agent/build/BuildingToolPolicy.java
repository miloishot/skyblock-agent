package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.List;
import java.util.Locale;

/**
 * Capability gate for SkyBlock building tools. Identify only exact observed names + required ability lore; unknown/
 * near-match tools are NONE. Collection (destructive) and storage modes stay disabled by default until explicitly
 * implemented and approved; this class never performs an input or item use.
 */
public final class BuildingToolPolicy {
    public enum Kind { NONE, BUILDER_WAND, BUILDER_RULER }
    public enum Mode { NONE, WAND_EXTEND_FACE, RULER_PLACE_LINE, RULER_COLLECT_LINE, OPEN_STORAGE }
    public record ObservedTool(String name, List<String> lore) { public ObservedTool { lore = lore == null ? List.of() : List.copyOf(lore); } }
    private BuildingToolPolicy() { }
    public static Kind identify(ObservedTool tool) {
        if (tool == null || tool.name() == null) return Kind.NONE;
        String name = clean(tool.name()), lore = clean(String.join(" ", tool.lore()));
        if (name.equalsIgnoreCase("Builder's Wand") && lore.contains("grand architect") && lore.contains("extend all connected block faces"))
            return Kind.BUILDER_WAND;
        if (name.equalsIgnoreCase("Builder's Ruler") && lore.contains("area planner") && lore.contains("place a line of blocks"))
            return Kind.BUILDER_RULER;
        return Kind.NONE;
    }
    public static Mode modeFor(ObservedTool tool, boolean rightClickBlock, boolean sneakRightClickBlock, boolean leftClick, boolean collectionAndStorageApproved) {
        Kind k = identify(tool);
        if (k == Kind.NONE) return Mode.NONE;
        if (leftClick) return collectionAndStorageApproved ? Mode.OPEN_STORAGE : Mode.NONE;
        if (sneakRightClickBlock) {
            if (k == Kind.BUILDER_RULER && collectionAndStorageApproved) return Mode.RULER_COLLECT_LINE;
            return Mode.NONE;
        }
        if (rightClickBlock) {
            if (k == Kind.BUILDER_WAND) return Mode.WAND_EXTEND_FACE;
            if (k == Kind.BUILDER_RULER) return Mode.RULER_PLACE_LINE;
        }
        return Mode.NONE;
    }
    private static String clean(String s) {
        if (s == null) return "";
        return s.replaceAll("(?i)[§&][0-9a-fk-or]", "").replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);
    }
}
