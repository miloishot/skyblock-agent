package io.github.bogdanvelicu.kelpie.agent.core;

import java.time.Instant;
import java.util.Objects;

/** Immutable record of why the agent stopped. */
public record StopReason(StopCode code, Severity severity, String detail, Instant at) {
    public StopReason {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(severity, "severity");
        detail = detail == null || detail.isBlank() ? code.name() : detail;
        Objects.requireNonNull(at, "at");
    }
}
