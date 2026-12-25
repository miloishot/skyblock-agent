package io.github.bogdanvelicu.kelpie.agent.memory;

/** Durable summary of one bounded agent session; no chat transcript, credentials or player name. */
public record SessionRecord(String sessionId, String startedAt, String endedAt, String summary, int events) {
}
