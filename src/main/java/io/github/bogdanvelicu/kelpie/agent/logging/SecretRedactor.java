package io.github.bogdanvelicu.kelpie.agent.logging;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Redacts known secret values and common credential shapes from log text. Never returns or logs the matched secret.
 * This is defence in depth, not a guarantee that arbitrary sensitive prose can be detected; callers should also avoid
 * logging raw request/response bodies and chat.
 */
public final class SecretRedactor {
    public static final String REDACTED = "[REDACTED]";

    private record Rule(Pattern pattern, String replacement) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule(Pattern.compile("(?i)\\bBearer\\s+[A-Za-z0-9._~+/=-]{6,}"), "Bearer " + REDACTED),
            new Rule(Pattern.compile("(?i)(Authorization\\s*[:=]\\s*)(?!Bearer\\b)\\S+"), "$1" + REDACTED),
            new Rule(Pattern.compile("(?i)\\b(sk-[A-Za-z0-9_-]{8,})"), REDACTED),
            new Rule(Pattern.compile("(?i)\\b(apikey_[A-Za-z0-9_-]{8,})"), REDACTED),
            new Rule(Pattern.compile("(?i)([?&](?:api[_-]?key|key|token|secret|auth)=)[^&\\s]+"), "$1" + REDACTED),
            new Rule(Pattern.compile("(?i)(https?://(?:canary\\.|ptb\\.)?discord(?:app)?\\.com/api/webhooks/)\\S+"),
                    "$1" + REDACTED),
            new Rule(Pattern.compile("(?i)((?:api[_-]?key|secret|token|password)\\s*[:=]\\s*[\"']?)[^\\s\"'&,;]+"),
                    "$1" + REDACTED)
    );

    private final List<String> known;

    public SecretRedactor(Collection<String> knownSecrets) {
        List<String> values = new ArrayList<>();
        if (knownSecrets != null) {
            for (String s : knownSecrets) {
                if (s != null && !s.isBlank()) {
                    values.add(s);
                }
            }
        }
        values.sort(Comparator.comparingInt(String::length).reversed());
        this.known = List.copyOf(values);
    }

    public String redact(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String out = text;
        for (String secret : known) {
            out = out.replace(secret, REDACTED);
        }
        for (Rule rule : RULES) {
            out = rule.pattern().matcher(out).replaceAll(rule.replacement());
        }
        return out;
    }
}
