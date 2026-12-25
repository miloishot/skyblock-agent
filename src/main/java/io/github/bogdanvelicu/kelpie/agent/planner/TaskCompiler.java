package io.github.bogdanvelicu.kelpie.agent.planner;

import java.util.Locale;

/**
 * Deterministic local goal→verified-template compiler. It never calls cloud AI or writes a program: unknown
 * goal/resource/template returns an explicit rejection/recommendation. "Forage trees for wood" maps to the existing
 * generic GatherResourceActivity(tree) plus tree-specific parameters (species/area/tool policy).
 */
public final class TaskCompiler {
    public record CompileResult(boolean compiled, GatherResourceActivity activity, GatherTreeResourceActivity treeActivity,
                                String reason) {
        public static CompileResult rejected(String reason) {
            return new CompileResult(false, null, null, reason);
        }
    }

    private TaskCompiler() {
    }

    public static CompileResult compile(String goal, String species, String areaScope, int timeBudgetTicks,
                                        double targetYield, String toolPolicy, boolean allowRegionalSweep) {
        String g = goal == null ? "" : goal.toLowerCase(Locale.ROOT);
        if (timeBudgetTicks <= 0 || !(targetYield > 0) || !Double.isFinite(targetYield)) {
            return CompileResult.rejected("invalid_budget_or_target");
        }
        if ((g.contains("forage") || g.contains("chop") || g.contains("gather") || g.contains("for wood"))
                && (g.contains("tree") || g.contains("wood") || g.contains("log"))) {
            GatherResourceActivity generic = new GatherResourceActivity("tree", "logs", targetYield, timeBudgetTicks,
                    areaScope == null || areaScope.isBlank() ? "current_area" : areaScope,
                    toolPolicy == null || toolPolicy.isBlank() ? "held_axe_only" : toolPolicy);
            return new CompileResult(true, generic, new GatherTreeResourceActivity(generic, species, allowRegionalSweep),
                    "verified_template:gather_tree_resource");
        }
        if (g.contains("ore") || g.contains("mine") || g.contains("crop") || g.contains("farm")) {
            return CompileResult.rejected("template_not_verified:" + (g.contains("crop") || g.contains("farm") ? "crop" : "ore"));
        }
        return CompileResult.rejected("unknown_goal_or_template");
    }
}
