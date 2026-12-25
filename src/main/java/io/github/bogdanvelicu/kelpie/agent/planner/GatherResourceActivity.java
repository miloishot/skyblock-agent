package io.github.bogdanvelicu.kelpie.agent.planner;

/**
 * Locally compiled, bounded gather activity. This is data/parameters for an existing verified routine template;
 * it is not generated code and never calls an LLM.
 */
public record GatherResourceActivity(String resource, String yieldMetric, double targetYield, int timeBudgetTicks,
                                     String areaScope, String toolPolicy) {
    public GatherResourceActivity {
        if (resource == null || resource.isBlank() || yieldMetric == null || yieldMetric.isBlank()
                || areaScope == null || areaScope.isBlank() || toolPolicy == null || toolPolicy.isBlank()) {
            throw new IllegalArgumentException("resource/metric/scope/toolPolicy required");
        }
        if (!(targetYield > 0) || !Double.isFinite(targetYield)) throw new IllegalArgumentException("targetYield invalid");
        if (timeBudgetTicks <= 0) throw new IllegalArgumentException("timeBudgetTicks must be positive");
    }
}
