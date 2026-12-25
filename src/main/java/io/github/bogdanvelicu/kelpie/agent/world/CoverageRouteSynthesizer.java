package io.github.bogdanvelicu.kelpie.agent.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Deterministic local beam search over safe observed TreeResources. Cost = travel ticks (distance × configured rate)
 * + chop/service ticks (logs × per-log + pickup) + competition/wait reserve is represented by excluding unsafe nodes
 * and returning regrowth wait when nothing is currently harvestable. Zero cloud/AI/network calls.
 */
public final class CoverageRouteSynthesizer {
    public record RouteRequest(double originX, double originY, double originZ, int targetYield, int timeBudgetTicks,
                               int pickupTicks, int serviceTicksPerLog, int travelTicksPerBlock, int regrowthWaitTicks,
                               int maxStops) {
        public RouteRequest {
            if (!Double.isFinite(originX) || !Double.isFinite(originY) || !Double.isFinite(originZ)) throw new IllegalArgumentException("origin invalid");
            if (targetYield <= 0 || timeBudgetTicks <= 0 || maxStops <= 0) throw new IllegalArgumentException("target/time/maxStops must be positive");
            if (pickupTicks < 0 || serviceTicksPerLog < 0 || travelTicksPerBlock <= 0 || regrowthWaitTicks < 0) throw new IllegalArgumentException("cost parameters invalid");
        }
    }

    private record State(List<Integer> order, int last, double x, double z, int travel, int service, int yield, int elapsed) {
    }

    private record Candidate(TreeGrouper.TreeResource tree, double x, double z, int logs) {
    }

    private static final int BEAM_WIDTH = 32;

    private CoverageRouteSynthesizer() {
    }

    public static RoutePlan synthesize(List<TreeGrouper.TreeResource> trees, RouteRequest req) {
        return synthesize(trees, req, false);
    }

    private static RoutePlan synthesize(List<TreeGrouper.TreeResource> trees, RouteRequest req, boolean replan) {
        List<TreeGrouper.TreeResource> all = trees == null ? List.of() : trees;
        List<Candidate> candidates = new ArrayList<>();
        int excluded = 0;
        for (TreeGrouper.TreeResource t : all) {
            if (t == null || !t.safeHarvestable() || t.workPositions().isEmpty()) {
                excluded++;
                continue;
            }
            ResourceNode work = t.workPositions().get(0);
            candidates.add(new Candidate(t, work.x() + 0.5, work.z() + 0.5, t.logCount()));
        }
        candidates.sort(Comparator.comparing(c -> c.tree().id()));
        if (candidates.isEmpty()) {
            return new RoutePlan(List.of(), 0, 0, 0, 0, 0, false,
                    (replan ? "replan: " : "") + "no safe observed tree fits; unsafe/unobserved excluded=" + excluded
                            + "; wait for regrowth/resurvey", req.regrowthWaitTicks());
        }
        List<State> beam = new ArrayList<>();
        beam.add(new State(List.of(), -1, req.originX(), req.originZ(), 0, 0, 0, 0));
        List<State> allStates = new ArrayList<>(beam);
        for (int depth = 0; depth < req.maxStops(); depth++) {
            List<State> next = new ArrayList<>();
            for (State s : beam) {
                Set<Integer> used = new HashSet<>(s.order());
                for (int i = 0; i < candidates.size(); i++) {
                    if (used.contains(i)) continue;
                    Candidate c = candidates.get(i);
                    int travel = (int) Math.ceil(Math.hypot(c.x() - s.x(), c.z() - s.z()) * req.travelTicksPerBlock());
                    int service = c.logs() * req.serviceTicksPerLog() + req.pickupTicks();
                    int elapsed = s.elapsed() + travel + service;
                    if (elapsed > req.timeBudgetTicks()) continue;
                    List<Integer> order = new ArrayList<>(s.order());
                    order.add(i);
                    next.add(new State(List.copyOf(order), i, c.x(), c.z(), s.travel() + travel, s.service() + service,
                            s.yield() + c.logs(), elapsed));
                }
            }
            if (next.isEmpty()) break;
            next.sort(Comparator.comparingInt((State s) -> -Math.min(s.yield(), req.targetYield()))
                    .thenComparingInt(s -> -s.yield()).thenComparingInt(State::elapsed).thenComparing(State::order, CoverageRouteSynthesizer::compareOrder));
            if (next.size() > BEAM_WIDTH) next = new ArrayList<>(next.subList(0, BEAM_WIDTH));
            beam = next;
            allStates.addAll(beam);
        }
        State bestTarget = allStates.stream().filter(s -> !s.order().isEmpty() && s.yield() >= req.targetYield())
                .min(Comparator.comparingInt(State::elapsed).thenComparing(State::order, CoverageRouteSynthesizer::compareOrder)).orElse(null);
        State best;
        if (bestTarget != null) best = bestTarget;
        else best = allStates.stream().filter(s -> !s.order().isEmpty())
                .max(Comparator.comparingInt(State::yield).thenComparing(Comparator.comparingInt(State::elapsed).reversed())
                        .thenComparing(State::order, CoverageRouteSynthesizer::compareOrder)).orElse(null);
        if (best == null) {
            return new RoutePlan(List.of(), 0, 0, 0, 0, 0, false,
                    (replan ? "replan: " : "") + "no safe tree fits the " + req.timeBudgetTicks() + "-tick budget; excluded=" + excluded,
                    req.regrowthWaitTicks());
        }
        // Reconstruct cumulative totals for stops.
        List<RoutePlan.Stop> stops = new ArrayList<>();
        double x = req.originX(), z = req.originZ();
        int travelSum = 0, serviceSum = 0, cum = 0, yieldSum = 0;
        for (int idx : best.order()) {
            Candidate c = candidates.get(idx);
            int travel = (int) Math.ceil(Math.hypot(c.x() - x, c.z() - z) * req.travelTicksPerBlock());
            int service = c.logs() * req.serviceTicksPerLog() + req.pickupTicks();
            travelSum += travel; serviceSum += service; cum += travel + service; yieldSum += c.logs();
            ResourceNode work = c.tree().workPositions().get(0);
            stops.add(new RoutePlan.Stop(c.tree().id(), c.tree().species(), work.x(), work.y(), work.z(), c.logs(),
                    travel, service, 0, cum, yieldSum));
            x = c.x(); z = c.z();
        }
        boolean reached = yieldSum >= req.targetYield();
        String explanation = (replan ? "replan: " : "local beam(width=" + BEAM_WIDTH + "): selected " + stops.size()
                + " safe trees for " + yieldSum + " logs in " + cum + " ticks (travel " + travelSum + ", service " + serviceSum
                + "); target " + req.targetYield() + " reached=" + reached + "; excluded unsafe/contested/hazard/unavailable="
                + excluded + "; zero cloud calls.");
        return new RoutePlan(stops, travelSum, serviceSum, 0, cum, yieldSum, reached, explanation,
                reached ? 0 : req.regrowthWaitTicks());
    }

    /** Replan from current position after completing some trees/gaining yield; vanished/unsafe trees are simply absent. */
    public static RoutePlan replan(List<TreeGrouper.TreeResource> currentTrees, RouteRequest original, double currentX,
                                   double currentZ, int yieldAlready) {
        int remainingTarget = Math.max(1, original.targetYield() - Math.max(0, yieldAlready));
        RouteRequest next = new RouteRequest(currentX, original.originY(), currentZ, remainingTarget, original.timeBudgetTicks(),
                original.pickupTicks(), original.serviceTicksPerLog(), original.travelTicksPerBlock(), original.regrowthWaitTicks(),
                original.maxStops());
        return synthesize(currentTrees, next, true);
    }

    /** Greedy nearest-safe-tree reference route used only for local comparison/tests. */
    public static RoutePlan naiveNearest(List<TreeGrouper.TreeResource> trees, RouteRequest req) {
        List<Candidate> candidates = new ArrayList<>();
        for (TreeGrouper.TreeResource t : trees == null ? List.<TreeGrouper.TreeResource>of() : trees) {
            if (t != null && t.safeHarvestable() && !t.workPositions().isEmpty()) {
                ResourceNode w = t.workPositions().get(0);
                candidates.add(new Candidate(t, w.x() + 0.5, w.z() + 0.5, t.logCount()));
            }
        }
        candidates.sort(Comparator.comparing(c -> c.tree().id()));
        List<RoutePlan.Stop> stops = new ArrayList<>();
        boolean[] used = new boolean[candidates.size()];
        double x = req.originX(), z = req.originZ();
        int travelSum = 0, serviceSum = 0, cum = 0, yield = 0;
        while (stops.size() < req.maxStops() && yield < req.targetYield()) {
            int pick = -1; double bestDist = Double.MAX_VALUE;
            for (int i = 0; i < candidates.size(); i++) {
                if (used[i]) continue;
                double d = Math.hypot(candidates.get(i).x() - x, candidates.get(i).z() - z);
                if (d < bestDist) { bestDist = d; pick = i; }
            }
            if (pick < 0) break;
            Candidate c = candidates.get(pick);
            int travel = (int) Math.ceil(bestDist * req.travelTicksPerBlock());
            int service = c.logs() * req.serviceTicksPerLog() + req.pickupTicks();
            if (cum + travel + service > req.timeBudgetTicks()) break;
            used[pick] = true; travelSum += travel; serviceSum += service; cum += travel + service; yield += c.logs();
            ResourceNode w = c.tree().workPositions().get(0);
            stops.add(new RoutePlan.Stop(c.tree().id(), c.tree().species(), w.x(), w.y(), w.z(), c.logs(), travel, service, 0, cum, yield));
            x = c.x(); z = c.z();
        }
        return new RoutePlan(stops, travelSum, serviceSum, 0, cum, yield, yield >= req.targetYield(),
                "naive nearest-safe-tree reference", yield >= req.targetYield() ? 0 : req.regrowthWaitTicks());
    }

    private static int compareOrder(List<Integer> a, List<Integer> b) {
        for (int i = 0; i < Math.min(a.size(), b.size()); i++) {
            int c = Integer.compare(a.get(i), b.get(i));
            if (c != 0) return c;
        }
        return Integer.compare(a.size(), b.size());
    }
}
