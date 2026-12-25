package io.github.bogdanvelicu.kelpie.agent.routines;

/**
 * Contract for a bounded, owned routine: precondition → plan → step → verify → finish/fail/stop. Implementations are
 * registered only after verification; a routine must never start work automatically. Cleanup is always called on
 * terminal stop/fail/disable/world change.
 */
public interface Routine {
    String id();
    String goalId();

    /** Registry refuses routines that are not implemented/verified. */
    boolean implemented();

    Precondition precheck(TaskContext context);

    ActionDecision step(TaskContext context);

    /** Verify the intended outcome before FINISH/VERIFY can complete. */
    boolean verify(TaskContext context);

    /** Release owned inputs/state. Must be idempotent. */
    default void cleanup(TaskContext context, String reason) {
    }

    record Precondition(boolean ok, String reason) {
        public Precondition {
            reason = reason == null ? "" : reason;
        }
        public static Precondition ready() { return new Precondition(true, "ready"); }
        public static Precondition blocked(String reason) { return new Precondition(false, reason == null ? "blocked" : reason); }
    }
}
