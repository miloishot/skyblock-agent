package io.github.bogdanvelicu.kelpie.agent.ai;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneId;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Combined-provider monthly spend ledger with preflight/refuse-before-request and record-actual-before-acting.
 * Local atomic JSON file; month resets by configured timezone. Corrupt ledger fails closed (no silent reset).
 */
public final class SpendLedger {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static final class State {
        public int schemaVersion = 1;
        public String month = "";
        public double spentUsd;
        public int requests;
        public Map<String, Double> byProvider = new LinkedHashMap<>();
    }
    private final Path file;
    private final double monthlyBudgetUsd;
    private final ZoneId zone;
    private State state;

    private SpendLedger(Path file, double budget, ZoneId zone, State state) {
        this.file = file; this.monthlyBudgetUsd = budget; this.zone = zone; this.state = state;
    }

    public static SpendLedger open(Path file, double monthlyBudgetUsd, ZoneId zone) throws IOException {
        if (!(monthlyBudgetUsd >= 0) || !Double.isFinite(monthlyBudgetUsd)) throw new IllegalArgumentException("budget invalid");
        SpendLedger ledger = new SpendLedger(file, monthlyBudgetUsd, zone == null ? ZoneId.of("Asia/Singapore") : zone, new State());
        if (Files.exists(file)) {
            try {
                State loaded = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), State.class);
                if (loaded == null || loaded.schemaVersion != 1 || loaded.spentUsd < 0 || !Double.isFinite(loaded.spentUsd)
                        || loaded.byProvider == null) throw new IllegalStateException("corrupt spend ledger");
                ledger.state = loaded;
            } catch (RuntimeException e) {
                throw new IllegalStateException("Spend ledger unreadable; refusing AI calls", e);
            }
        } else {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            ledger.rollMonth(Instant.now());
            ledger.save();
        }
        return ledger;
    }

    public synchronized void preflight(String provider, double maxCostUsd, Instant now) throws IOException {
        rollMonth(now);
        if (!Double.isFinite(maxCostUsd) || maxCostUsd < 0) throw new AiException(AiException.Kind.BUDGET_EXCEEDED, "invalid_preflight_cost");
        if (state.spentUsd + maxCostUsd > monthlyBudgetUsd + 1e-9) {
            throw new AiException(AiException.Kind.BUDGET_EXCEEDED, "monthly_cap_would_be_exceeded");
        }
    }

    public synchronized double record(String provider, double actualCostUsd, Instant now) throws IOException {
        if (!Double.isFinite(actualCostUsd) || actualCostUsd < 0) throw new IllegalArgumentException("actual cost invalid");
        rollMonth(now);
        if (state.spentUsd + actualCostUsd > monthlyBudgetUsd + 1e-9) {
            throw new AiException(AiException.Kind.BUDGET_EXCEEDED, "monthly_cap_exceeded_record_refused");
        }
        state.spentUsd += actualCostUsd;
        state.requests++;
        state.byProvider.merge(provider == null ? "unknown" : provider, actualCostUsd, Double::sum);
        save();
        return state.spentUsd;
    }

    private void rollMonth(Instant now) {
        String month = YearMonth.from((now == null ? Instant.now() : now).atZone(zone)).toString();
        if (!month.equals(state.month)) {
            state.month = month;
            state.spentUsd = 0;
            state.requests = 0;
            state.byProvider.clear();
        }
    }

    public synchronized double spentUsd(Instant now) { rollMonth(now); return state.spentUsd; }
    public synchronized double remainingUsd(Instant now) { rollMonth(now); return Math.max(0, monthlyBudgetUsd - state.spentUsd); }
    public synchronized State state(Instant now) { rollMonth(now); return state; }
    public double monthlyBudgetUsd() { return monthlyBudgetUsd; }

    private void save() throws IOException {
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temp, GSON.toJson(state) + System.lineSeparator(), StandardCharsets.UTF_8);
        try {
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
