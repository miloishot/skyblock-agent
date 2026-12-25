package io.github.bogdanvelicu.kelpie.agent.world;

import java.util.List;

/** Synthesized work-site order with transparent travel/service/wait totals and explanation. */
public record RoutePlan(List<Stop> stops, int totalTravelTicks, int totalServiceTicks, int totalWaitTicks, int totalTicks,
                        int expectedYield, boolean targetReached, String explanation, int nextRetryTicks) {
    public record Stop(String treeId, String species, int x, int y, int z, int logs, int travelTicks, int serviceTicks,
                       int waitTicks, int cumulativeTicks, int cumulativeYield) {
    }

    public RoutePlan {
        stops = List.copyOf(stops);
    }
}
