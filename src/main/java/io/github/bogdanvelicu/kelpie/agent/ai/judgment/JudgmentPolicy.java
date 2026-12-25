package io.github.bogdanvelicu.kelpie.agent.ai.judgment;

import java.util.Map;

/** Wording, criteria and asymmetric thresholds in one place. All questions are atomic YES/NO judgments, never actions. */
public record JudgmentPolicy(String model, Thresholds thresholds, int maxStateChars, long timeoutMs,
                             Map<JudgmentKind, String> questions) {
    public enum JudgmentKind { CHECK_LIKE_MESSAGE, AMBIGUOUS_VISIBLE_CONTEXT, PLAYER_CLOSELY_WATCHING }
    public record Thresholds(double minConfidence, double stopAt, double safeAt) {
        public Thresholds {
            if (!Double.isFinite(minConfidence) || !Double.isFinite(stopAt) || !Double.isFinite(safeAt)
                    || minConfidence < 0 || minConfidence > 1 || stopAt < 0 || stopAt > 1 || safeAt < 0 || safeAt > 1
                    || safeAt >= stopAt) throw new IllegalArgumentException("thresholds must satisfy 0 <= safeAt < stopAt <= 1 and confidence in [0,1]");
        }
    }
    public JudgmentPolicy {
        if (!"jev-1.16.0".equals(model)) throw new IllegalArgumentException("only pinned jev-1.16.0 is allowed");
        if (thresholds == null || maxStateChars < 32 || maxStateChars > 4000 || timeoutMs < 1) throw new IllegalArgumentException("policy bounds invalid");
        questions = Map.copyOf(questions);
        for (JudgmentKind k : JudgmentKind.values()) if (!questions.containsKey(k) || questions.get(k).isBlank()) throw new IllegalArgumentException("missing question wording " + k);
    }
    public static JudgmentPolicy defaults() {
        return new JudgmentPolicy("jev-1.16.0", new Thresholds(0.70, 0.80, 0.20), 400, 2500,
                Map.of(JudgmentKind.CHECK_LIKE_MESSAGE,
                                "Is the visible chat message likely another player checking whether this is an automated bot? Answer YES or NO with confidence.",
                        JudgmentKind.AMBIGUOUS_VISIBLE_CONTEXT,
                                "Does the visible local context contain an ambiguity that makes acting unsafe? Answer YES or NO with confidence.",
                        JudgmentKind.PLAYER_CLOSELY_WATCHING,
                                "Given only the visible state summary, is a player likely closely watching or following this player right now? Answer YES or NO with confidence."));
    }
    public String questionFor(JudgmentKind kind) { return questions.get(kind); }
    public double minConfidence() { return thresholds.minConfidence(); }
    public double stopAt() { return thresholds.stopAt(); }
    public double safeAt() { return thresholds.safeAt(); }
}
