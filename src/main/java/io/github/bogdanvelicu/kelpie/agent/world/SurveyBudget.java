package io.github.bogdanvelicu.kelpie.agent.world;

/** Per-poll block budget; caller supplies a new instance each tick/poll. */
public final class SurveyBudget {
    private final int maxBlocks;
    private int used;

    public SurveyBudget(int maxBlocks) {
        if (maxBlocks < 1) throw new IllegalArgumentException("maxBlocks must be >= 1");
        this.maxBlocks = maxBlocks;
    }

    /** Consume one block/tick-time unit; false when exhausted (the caller must stop). */
    public boolean tryConsume() {
        if (used >= maxBlocks) return false;
        used++;
        return true;
    }

    public int used() { return used; }
    public int maxBlocks() { return maxBlocks; }
    public boolean exhausted() { return used >= maxBlocks; }
}
