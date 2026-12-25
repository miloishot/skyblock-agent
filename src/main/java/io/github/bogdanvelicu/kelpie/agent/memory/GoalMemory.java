package io.github.bogdanvelicu.kelpie.agent.memory;

/** Recent goal outcome memory used to avoid endless re-proposing rejected goals. */
public record GoalMemory(String goal, String decision, String reason, String at, int selected, int rejected) {
}
