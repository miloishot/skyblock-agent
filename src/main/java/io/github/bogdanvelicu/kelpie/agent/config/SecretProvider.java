package io.github.bogdanvelicu.kelpie.agent.config;

import java.util.function.Function;

/**
 * Source of cloud API keys. The default reads environment variables only. No provider writes a key to config, logs
 * or chat; {@link SecretStatus} exposes presence booleans for the HUD.
 */
public final class SecretProvider {
    public static final String DEEPSEEK_ENV = "DEEPSEEK_API_KEY";
    public static final String TYPESAFE_ENV = "TYPESAFE_API_KEY";

    private final Function<String, String> lookup;

    public SecretProvider() {
        this(System::getenv);
    }

    /** Test/embedded lookup; a production caller should only use the environment-backed constructor. */
    public SecretProvider(Function<String, String> lookup) {
        this.lookup = lookup;
    }

    public String deepSeekKey() {
        return nonBlank(lookup.apply(DEEPSEEK_ENV));
    }

    public String typesafeKey() {
        return nonBlank(lookup.apply(TYPESAFE_ENV));
    }

    public SecretStatus status() {
        return new SecretStatus(nonBlank(lookup.apply(DEEPSEEK_ENV)) != null,
                nonBlank(lookup.apply(TYPESAFE_ENV)) != null);
    }

    private static String nonBlank(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    /** Presence only; never carries the key values. */
    public record SecretStatus(boolean deepSeekPresent, boolean typesafePresent) {
        public boolean jevAvailable(AgentConfig config) {
            return config.jevEnabled && typesafePresent;
        }

        public boolean deepSeekChatAvailable(AgentConfig config) {
            return config.deepSeekChatEnabled && config.autoChatReplies && deepSeekPresent;
        }

        public boolean anyCloudAvailable(AgentConfig config) {
            return jevAvailable(config) || deepSeekChatAvailable(config);
        }

        /** Short HUD summary. Presence is not a promise that a live request will succeed. */
        public String summary(AgentConfig config) {
            boolean jev = jevAvailable(config);
            boolean chat = deepSeekChatAvailable(config);
            if (jev && chat) {
                return "Jev + DeepSeek ready";
            }
            if (jev) {
                return "Jev ready; chat local";
            }
            if (chat) {
                return "chat ready; Jev disabled";
            }
            return "local only (AI unavailable/disabled)";
        }
    }
}
