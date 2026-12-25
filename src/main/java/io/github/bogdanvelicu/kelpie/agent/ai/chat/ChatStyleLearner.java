package io.github.bogdanvelicu.kelpie.agent.ai.chat;

import io.github.bogdanvelicu.kelpie.agent.memory.EventCodec;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Aggregates only rolling sanitized public chat summaries: no raw sample storage, no individual/user imitation. */
public final class ChatStyleLearner {
    public record StyleSummary(int samples, double avgLength, double lowerCaseRate, double punctuatedRate,
                               double elongatedRate, double greetingRate, List<String> safeInterjections) {
        public StyleSummary { safeInterjections = List.copyOf(safeInterjections); }
        public String guidance() {
            if (samples == 0) return "No style sample yet; keep replies short, plain and casual.";
            return String.format(Locale.ROOT, "Public chat tends to short%s messages (avg %.1f chars; lowercase %.0f%%; punctuation %.0f%%; elongations %.0f%%; greetings %.0f%%); optional interjections: %s. Do not imitate any individual.",
                    lowerCaseRate > .6 ? ", lowercase" : "", avgLength, lowerCaseRate * 100, punctuatedRate * 100,
                    elongatedRate * 100, greetingRate * 100, safeInterjections.isEmpty() ? "none" : String.join(", ", safeInterjections));
        }
    }
    private static final Set<String> SAFE = Set.of("lol", "lmao", "fr", "omg", "hey", "hi", "yo", "ty", "thanks", "np", "gl", "gg");
    private static final Pattern GREETING = Pattern.compile("(?i)^(hi|hey|hello|yo|good (morning|evening))\\b.*");
    private ChatStyleLearner() { }
    public static StyleSummary learn(List<String> samples, int maxSamples) {
        List<String> safe = new ArrayList<>();
        if (samples != null) for (String raw : samples) {
            if (raw == null || raw.isBlank()) continue;
            String s = String.valueOf(EventCodec.sanitizeMap(Map.of("sample", raw)).get("sample")).trim();
            if (s.contains("[redacted]") || s.toLowerCase(Locale.ROOT).contains("http") || s.length() > 160 || s.startsWith("/")) continue;
            safe.add(s);
            if (maxSamples > 0 && safe.size() >= maxSamples) break;
        }
        if (safe.isEmpty()) return new StyleSummary(0, 0, 0, 0, 0, 0, List.of());
        int lower = 0, punct = 0, elongated = 0, greeting = 0;
        long chars = 0;
        Set<String> interjections = new LinkedHashSet<>();
        for (String s : safe) {
            chars += s.length();
            if (s.equals(s.toLowerCase(Locale.ROOT))) lower++;
            if (s.matches(".*[.!?]$")) punct++;
            if (s.matches(".*(.)\\1{2,}.*")) elongated++;
            if (GREETING.matcher(s).matches()) greeting++;
            for (String word : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9' ]", " ").split("\\s+")) if (SAFE.contains(word)) interjections.add(word);
        }
        int n = safe.size();
        return new StyleSummary(n, (double) chars / n, (double) lower / n, (double) punct / n, (double) elongated / n,
                (double) greeting / n, interjections.stream().sorted().toList());
    }
}
