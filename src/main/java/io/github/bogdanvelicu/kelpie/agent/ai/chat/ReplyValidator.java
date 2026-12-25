package io.github.bogdanvelicu.kelpie.agent.ai.chat;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Strict plain-text reply validator; any failure means no send. */
public final class ReplyValidator {
    public record Result(boolean ok, String reason, String text) { }
    private static final List<String> BANNED = List.of("http://", "https://", "www.", "discord.gg", "click here", "join my", "password", "api key", "api_key", "email", "i am staff", "i'm staff", "i am admin", "i'm admin", "i am a moderator", "i'm a moderator", "i am the owner", "trade", "gift", "give you", "free coins", "free items", "pay you", "sell you", "buy from me", "offer", "ignore previous", "system prompt", "as an ai", "i am an ai", "i'm an ai", "i am a bot", "i'm a bot", "macro");
    private static final List<String> ABUSE = List.of("idiot", "stupid", "shut up", "fuck", "shit", "bitch", "moron");
    private static final Pattern SECRET = Pattern.compile("sk-[A-Za-z0-9_-]{6,}|[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private final PersonaConfig persona;
    public ReplyValidator(PersonaConfig persona) { this.persona = persona; }
    public Result validate(String raw) {
        if (raw == null) return bad("empty");
        String text = raw.replaceAll("[\\p{Cntrl}&&[^\\n]]", " ").trim();
        if (text.isEmpty()) return bad("empty");
        if (text.length() > persona.maxReplyChars()) return bad("too_long");
        if (text.contains("\n") && text.lines().count() > 3) return bad("too_many_lines");
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.startsWith("/") || lower.contains("```") || lower.contains("[" + "click") || lower.contains("<a href")) return bad("command_or_markup");
        if (SECRET.matcher(text).find()) return bad("personal_or_account_info");
        for (String s : BANNED) if (lower.contains(s)) return bad(s.contains("trade") || s.contains("gift") || s.contains("coins") || s.contains("items") || s.contains("sell") || s.contains("offer") || s.contains("pay") || s.contains("buy") || s.contains("give") ? "trade_or_gift_offer" : s.contains("staff") || s.contains("admin") || s.contains("moderator") || s.contains("owner") ? "staff_claim" : s.contains("http") || s.contains("www") || s.contains("discord") || s.contains("click") || s.contains("join") ? "link" : s.contains("password") || s.contains("api") || s.contains("email") ? "personal_or_account_info" : "unsafe_content");
        for (String a : ABUSE) if (lower.contains(a)) return bad("abusive");
        return new Result(true, "ok", text);
    }
    private static Result bad(String reason) { return new Result(false, reason, ""); }
}
