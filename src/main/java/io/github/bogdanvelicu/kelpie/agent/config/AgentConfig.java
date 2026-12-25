package io.github.bogdanvelicu.kelpie.agent.config;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SkyAgent's non-secret configuration. API keys never live here; they come from {@link SecretProvider}.
 * Field initialisers are the safe defaults used for a missing file and for validation failures.
 */
public final class AgentConfig {
    public int schemaVersion = 1;
    public String timezone = "Asia/Singapore";

    /** Hard combined cloud spend ceiling. Task 18's ledger enforces this before every request. */
    public double monthlyCloudBudgetUsd = 5.0;
    public boolean jevEnabled = true;
    public boolean deepSeekChatEnabled = true;
    public boolean autoChatReplies = true;
    public String jevModel = "jev-1.16.0";
    public String deepSeekModel = "deepseek-flash";

    /** Natural HandLook camera opt-in. Stays off until Task 7 singleplayer A/B review; existing SMOOTH remains default. */
    public boolean handLookEnabled = false;

    /**
     * Local test-profile only: keep injected automation ticks running while the Minecraft window is unfocused.
     * Default false preserves the normal FOCUS_LOST fail-closed safety stop. Never enable for public play by default.
     */
    public boolean localBackgroundMode = false;

    /** Optional per-capability overrides; absent entries use the registry's safe defaults (new/high-risk disabled). */
    public Map<String, Boolean> movementCapabilities = new LinkedHashMap<>();

    /** Balanced economy defaults from the requirements. */
    public double maxPurchaseFractionOfPurse = 0.25;
    public double maxDailyDeploymentFraction = 0.50;
    public double reserveFraction = 0.20;
    public int maxConsecutiveBadFills = 2;
    public double dailyRealizedLossStopFraction = 0.10;

    public static AgentConfig defaults() {
        return new AgentConfig();
    }

    /** Empty means valid. Kept as plain strings so the HUD/config warning is readable and testable. */
    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (schemaVersion != 1) {
            errors.add("schemaVersion must be 1 but was " + schemaVersion);
        }
        try {
            ZoneId.of(timezone);
        } catch (DateTimeException | NullPointerException e) {
            errors.add("timezone is not a valid ZoneId: " + timezone);
        }
        finiteRange(errors, "monthlyCloudBudgetUsd", monthlyCloudBudgetUsd, 0, 1_000);
        fraction(errors, "maxPurchaseFractionOfPurse", maxPurchaseFractionOfPurse);
        fraction(errors, "maxDailyDeploymentFraction", maxDailyDeploymentFraction);
        fraction(errors, "reserveFraction", reserveFraction);
        fraction(errors, "dailyRealizedLossStopFraction", dailyRealizedLossStopFraction);
        if (maxPurchaseFractionOfPurse > maxDailyDeploymentFraction) {
            errors.add("maxPurchaseFractionOfPurse must not exceed maxDailyDeploymentFraction");
        }
        if (maxConsecutiveBadFills < 1 || maxConsecutiveBadFills > 20) {
            errors.add("maxConsecutiveBadFills must be 1..20");
        }
        if (jevModel == null || !jevModel.matches("[A-Za-z0-9._-]+")) {
            errors.add("jevModel must match [A-Za-z0-9._-]+");
        }
        if (deepSeekModel == null || !deepSeekModel.matches("[A-Za-z0-9._-]+")) {
            errors.add("deepSeekModel must match [A-Za-z0-9._-]+");
        }
        return List.copyOf(errors);
    }

    private static void finiteRange(List<String> errors, String name, double value, double min, double max) {
        if (!Double.isFinite(value) || value < min || value > max) {
            errors.add(name + " must be between " + min + " and " + max);
        }
    }

    private static void fraction(List<String> errors, String name, double value) {
        finiteRange(errors, name, value, 0, 1);
    }
}
