package io.github.bogdanvelicu.kelpie.agent.planner;

/** Tree-specific projection of a generic GatherResourceActivity; species/area are parameters, not new programs. */
public record GatherTreeResourceActivity(GatherResourceActivity generic, String species, boolean allowRegionalSweep) {
    public GatherTreeResourceActivity {
        if (generic == null || !"tree".equals(generic.resource())) throw new IllegalArgumentException("tree activity requires generic tree template");
        species = species == null || species.isBlank() ? "any" : species;
    }
}
