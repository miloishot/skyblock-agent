package io.github.bogdanvelicu.kelpie.agent.logging;

import org.slf4j.Logger;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Tiny agent logger that always redacts before passing text to SLF4J or a test sink. */
public final class RedactingLogger {
    private final Consumer<String> sink;
    private final SecretRedactor redactor;

    private RedactingLogger(Consumer<String> sink, SecretRedactor redactor) {
        this.sink = Objects.requireNonNull(sink, "sink");
        this.redactor = Objects.requireNonNull(redactor, "redactor");
    }

    public static RedactingLogger toConsumer(Consumer<String> sink, SecretRedactor redactor) {
        return new RedactingLogger(sink, redactor);
    }

    public static RedactingLogger toSlf4j(Logger logger, SecretRedactor redactor) {
        Objects.requireNonNull(logger, "logger");
        return new RedactingLogger(line -> logger.info("[SkyAgent] {}", line), redactor);
    }

    public void info(String message) {
        emit("INFO", message, null);
    }

    public void warn(String message) {
        emit("WARN", message, null);
    }

    public void error(String message, Throwable error) {
        emit("ERROR", message, error);
    }

    private void emit(String level, String message, Throwable error) {
        String safe = redactor.redact(message);
        if (error != null) {
            safe += " | " + error.getClass().getSimpleName() + ": " + redactor.redact(error.getMessage());
        }
        sink.accept(level + " " + safe);
    }
}
