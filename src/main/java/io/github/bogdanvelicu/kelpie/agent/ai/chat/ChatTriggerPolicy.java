package io.github.bogdanvelicu.kelpie.agent.ai.chat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.regex.Pattern;

/** Local-first reply trigger, cooldown/rate limits, quiet/high-risk/active-state suppression and direct-accusation alert. */
public final class ChatTriggerPolicy {
    public enum Action { IGNORE, REPLY, GREETING, STOP_ALERT }
    public record ChatMessage(String role, String text, boolean addressedToMe, Instant at) {
        public ChatMessage {
            role = "self".equals(role) ? "self" : "other";
            text = text == null ? "" : text.trim();
            if (text.isEmpty() || text.length() > 300) throw new IllegalArgumentException("message length invalid");
            if (at == null) throw new IllegalArgumentException("at required");
        }
    }
    public record Decision(Action action, String reason) { public boolean shouldGenerate() { return action == Action.REPLY || action == Action.GREETING; } }
    public record State(boolean paused, boolean stopped, boolean planningOrScanning, boolean nearSuspicion, boolean quietPeriod, boolean highRiskPeriod) { }
    private static final Pattern ACCUSATION = Pattern.compile("(?i)(are you (a )?(bot|ai|macro)|you('re| are) (a )?(bot|ai|macro)|macro(ing)?\\?|bot\\?)");
    private static final Pattern GREETING = Pattern.compile("(?i)^(hi|hey|hello|yo|good (morning|evening))\\b.*");
    private final ZoneId zone; private final int cooldownSeconds, maxMinute, maxSession, maxDay; private final boolean allowGreetings;
    private final Deque<Instant> minuteSent = new ArrayDeque<>();
    private int sessionSent; private LocalDate day; private int daySent; private Instant lastSent = Instant.EPOCH;

    public ChatTriggerPolicy(PersonaConfig persona, ZoneId zone) {
        this.zone = zone == null ? ZoneId.of("Asia/Singapore") : zone;
        this.cooldownSeconds = persona.cooldownSeconds(); this.maxMinute = persona.maxPerMinute();
        this.maxSession = persona.maxPerSession(); this.maxDay = persona.maxPerDay(); this.allowGreetings = persona.allowGreetings();
    }
    public static boolean directAccusation(String text) { return text != null && ACCUSATION.matcher(text).find(); }
    public Decision evaluate(ChatMessage msg, State state) {
        if (state == null || state.stopped() || state.paused() || state.planningOrScanning()) return new Decision(Action.IGNORE, "inactive_state_no_send");
        if (state.nearSuspicion()) return new Decision(Action.STOP_ALERT, "suspicion_preempts_chat");
        if (directAccusation(msg.text())) return new Decision(Action.STOP_ALERT, "direct_bot_ai_macro_accusation");
        if (state.quietPeriod()) return new Decision(Action.IGNORE, "quiet_period");
        if (state.highRiskPeriod()) return new Decision(Action.IGNORE, "high_risk_period");
        Instant now = msg.at();
        if (now.isBefore(lastSent.plusSeconds(cooldownSeconds))) return new Decision(Action.IGNORE, "cooldown");
        while (!minuteSent.isEmpty() && !minuteSent.peekFirst().isAfter(now.minusSeconds(60))) minuteSent.removeFirst();
        if (minuteSent.size() >= maxMinute) return new Decision(Action.IGNORE, "per_minute_limit");
        if (sessionSent >= maxSession) return new Decision(Action.IGNORE, "session_limit");
        LocalDate today = now.atZone(zone).toLocalDate();
        if (day == null || !day.equals(today)) { day = today; daySent = 0; }
        if (daySent >= maxDay) return new Decision(Action.IGNORE, "daily_limit");
        if (msg.addressedToMe()) return new Decision(Action.REPLY, "addressed_to_me");
        if (allowGreetings && GREETING.matcher(msg.text()).matches()) return new Decision(Action.GREETING, "occasional_greeting");
        return new Decision(Action.IGNORE, "not_addressed");
    }
    public synchronized void registerSent(Instant at) { lastSent = at; minuteSent.addLast(at); sessionSent++; daySent++; }
    public synchronized void resetSession() { sessionSent = 0; minuteSent.clear(); }
}
