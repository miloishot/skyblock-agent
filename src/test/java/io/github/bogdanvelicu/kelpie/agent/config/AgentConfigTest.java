package io.github.bogdanvelicu.kelpie.agent.config;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentConfigTest {
    @TempDir
    Path temp;

    @Test
    void defaultsMatchTheConfirmedBudgetAndBalancedCaps() {
        AgentConfig c = AgentConfig.defaults();
        assertTrue(c.validate().isEmpty(), () -> "defaults invalid: " + c.validate());
        assertEquals(5.0, c.monthlyCloudBudgetUsd);
        assertEquals("Asia/Singapore", c.timezone);
        assertEquals("jev-1.16.0", c.jevModel);
        assertEquals("deepseek-flash", c.deepSeekModel);
        assertFalse(c.handLookEnabled, "HandLook must default off until verified");
        assertEquals(0.25, c.maxPurchaseFractionOfPurse);
        assertEquals(0.50, c.maxDailyDeploymentFraction);
        assertEquals(0.20, c.reserveFraction);
        assertEquals(2, c.maxConsecutiveBadFills);
        assertEquals(0.10, c.dailyRealizedLossStopFraction);
    }

    @Test
    void missingFileCreatesDefaultsAndReloadsCleanly() throws Exception {
        Path file = temp.resolve("skyagent").resolve("config.json");
        AgentConfigStore store = new AgentConfigStore(file);
        assertFalse(Files.exists(file));

        AgentConfigStore.LoadResult first = store.loadOrCreate();
        assertTrue(first.created());
        assertTrue(first.ok(), () -> "warning: " + first.warning());
        assertTrue(Files.isRegularFile(file));
        String json = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(json.contains("\"monthlyCloudBudgetUsd\": 5.0"));
        assertFalse(json.toLowerCase().contains("apikey"));
        assertFalse(json.contains("sk-"));

        AgentConfigStore.LoadResult second = store.loadOrCreate();
        assertFalse(second.created());
        assertTrue(second.ok());
        assertEquals(5.0, second.config().monthlyCloudBudgetUsd);
        assertEquals("Asia/Singapore", second.config().timezone);
    }

    @Test
    void customValuesRoundTrip() throws Exception {
        Path file = temp.resolve("config.json");
        AgentConfigStore store = new AgentConfigStore(file);
        AgentConfig c = AgentConfig.defaults();
        c.timezone = "UTC";
        c.monthlyCloudBudgetUsd = 3.5;
        c.autoChatReplies = false;
        c.handLookEnabled = true;
        c.maxPurchaseFractionOfPurse = 0.10;
        c.maxDailyDeploymentFraction = 0.25;
        c.reserveFraction = 0.50;
        c.maxConsecutiveBadFills = 3;
        c.dailyRealizedLossStopFraction = 0.075;
        store.save(c);

        AgentConfig loaded = store.loadOrCreate().config();
        assertEquals("UTC", loaded.timezone);
        assertEquals(3.5, loaded.monthlyCloudBudgetUsd);
        assertFalse(loaded.autoChatReplies);
        assertTrue(loaded.handLookEnabled);
        assertEquals(0.10, loaded.maxPurchaseFractionOfPurse);
        assertEquals(0.25, loaded.maxDailyDeploymentFraction);
        assertEquals(0.50, loaded.reserveFraction);
        assertEquals(3, loaded.maxConsecutiveBadFills);
        assertEquals(0.075, loaded.dailyRealizedLossStopFraction);
    }

    @Test
    void corruptJsonFallsBackToDefaultsWithoutOverwritingTheFile() throws Exception {
        Path file = temp.resolve("config.json");
        Files.writeString(file, "{ not valid json", StandardCharsets.UTF_8);
        String original = Files.readString(file, StandardCharsets.UTF_8);
        AgentConfigStore.LoadResult result = new AgentConfigStore(file).loadOrCreate();

        assertFalse(result.created());
        assertFalse(result.ok());
        assertNotNull(result.warning());
        assertTrue(result.warning().contains("Could not read config"));
        assertEquals(5.0, result.config().monthlyCloudBudgetUsd);
        assertEquals(original, Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void invalidValuesFallBackToDefaultsAndAreRejectedOnSave() throws Exception {
        AgentConfig bad = AgentConfig.defaults();
        bad.monthlyCloudBudgetUsd = -1;
        bad.timezone = "Not/A_Real_Zone";
        bad.maxPurchaseFractionOfPurse = 0.9;
        bad.maxDailyDeploymentFraction = 0.5;
        assertFalse(bad.validate().isEmpty());

        Path file = temp.resolve("config.json");
        Files.writeString(file, new Gson().toJson(bad), StandardCharsets.UTF_8);
        AgentConfigStore.LoadResult result = new AgentConfigStore(file).loadOrCreate();
        assertFalse(result.ok());
        assertTrue(result.warning().contains("Invalid config"));
        assertEquals(5.0, result.config().monthlyCloudBudgetUsd);
        assertEquals("Asia/Singapore", result.config().timezone);
        assertThrows(IllegalArgumentException.class, () -> new AgentConfigStore(file).save(bad));
    }

    @Test
    void emptyConfigFileFallsBackSafely() throws Exception {
        Path file = temp.resolve("config.json");
        Files.writeString(file, "   ", StandardCharsets.UTF_8);
        AgentConfigStore.LoadResult result = new AgentConfigStore(file).loadOrCreate();
        assertFalse(result.ok());
        assertTrue(result.warning().contains("empty/null"));
        assertEquals(5.0, result.config().monthlyCloudBudgetUsd);
    }
}
