package io.github.bogdanvelicu.kelpie.agent.ai;

/** Typed AI transport/guard failure. Messages never include API keys or raw chat payloads. */
public final class AiException extends RuntimeException {
    public enum Kind { DISABLED, BUDGET_EXCEEDED, HTTP_ERROR, TIMEOUT, NETWORK, OVERSIZE, MALFORMED_RESPONSE, CANCELLED }
    private final Kind kind;
    private final int status;

    public AiException(Kind kind, String message) { this(kind, 0, message, null); }
    public AiException(Kind kind, int status, String message) { this(kind, status, message, null); }
    public AiException(Kind kind, String message, Throwable cause) { this(kind, 0, message, cause); }
    private AiException(Kind kind, int status, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind; this.status = status;
    }
    public Kind kind() { return kind; }
    public int status() { return status; }
}
