package io.github.bogdanvelicu.kelpie.agent.routines;

/** One routine step decision. Every kind has explicit semantics in {@link RoutineSession}. */
public record ActionDecision(Kind kind, String reason) {
    public enum Kind { WAIT, ACT, VERIFY, FINISH, FAIL, STOP }

    public ActionDecision {
        if (kind == null) throw new IllegalArgumentException("kind required");
        reason = reason == null ? "" : reason;
    }

    public static ActionDecision waitFor(String reason) { return new ActionDecision(Kind.WAIT, reason); }
    public static ActionDecision act(String reason) { return new ActionDecision(Kind.ACT, reason); }
    public static ActionDecision verify(String reason) { return new ActionDecision(Kind.VERIFY, reason); }
    public static ActionDecision finish(String reason) { return new ActionDecision(Kind.FINISH, reason); }
    public static ActionDecision fail(String reason) { return new ActionDecision(Kind.FAIL, reason); }
    public static ActionDecision stop(String reason) { return new ActionDecision(Kind.STOP, reason); }
}
