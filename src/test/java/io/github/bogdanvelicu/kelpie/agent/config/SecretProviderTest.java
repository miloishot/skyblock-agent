package io.github.bogdanvelicu.kelpie.agent.config;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecretProviderTest {
    @Test
    void readsOnlyFromLookupAndExposesPresence() {
        Map<String, String> env = new HashMap<>();
        env.put(SecretProvider.DEEPSEEK_ENV, "fake-deepseek-secret");
        env.put(SecretProvider.TYPESAFE_ENV, "fake-typesafe-secret");
        SecretProvider provider = new SecretProvider(env::get);
        assertEquals("fake-deepseek-secret", provider.deepSeekKey());
        assertEquals("fake-typesafe-secret", provider.typesafeKey());
        SecretProvider.SecretStatus status = provider.status();
        assertTrue(status.deepSeekPresent());
        assertTrue(status.typesafePresent());
        assertTrue(status.anyCloudAvailable(AgentConfig.defaults()));
        assertEquals("Jev + DeepSeek ready", status.summary(AgentConfig.defaults()));
    }

    @Test
    void missingOrBlankKeysKeepLocalMode() {
        SecretProvider provider = new SecretProvider(name -> "   ");
        assertNull(provider.deepSeekKey());
        assertNull(provider.typesafeKey());
        SecretProvider.SecretStatus status = provider.status();
        assertFalse(status.deepSeekPresent());
        assertFalse(status.typesafePresent());
        AgentConfig cfg = AgentConfig.defaults();
        assertFalse(status.jevAvailable(cfg));
        assertFalse(status.deepSeekChatAvailable(cfg));
        assertFalse(status.anyCloudAvailable(cfg));
        assertEquals("local only (AI unavailable/disabled)", status.summary(cfg));
    }

    @Test
    void configTogglesCanDisableAnAvailableProvider() {
        SecretProvider.SecretStatus both = new SecretProvider.SecretStatus(true, true);
        AgentConfig cfg = AgentConfig.defaults();
        assertTrue(both.anyCloudAvailable(cfg));
        cfg.jevEnabled = false;
        assertFalse(both.jevAvailable(cfg));
        assertEquals("chat ready; Jev disabled", both.summary(cfg));
        cfg.deepSeekChatEnabled = false;
        assertFalse(both.anyCloudAvailable(cfg));
        assertEquals("local only (AI unavailable/disabled)", both.summary(cfg));
        AgentConfig chatOff = AgentConfig.defaults();
        chatOff.autoChatReplies = false;
        assertFalse(both.deepSeekChatAvailable(chatOff));
        assertEquals("Jev ready; chat local", both.summary(chatOff));
    }

    @Test
    void summaryNeverContainsKeys() {
        SecretProvider.SecretStatus status = new SecretProvider.SecretStatus(true, true);
        String s = status.summary(AgentConfig.defaults());
        assertFalse(s.contains("secret"));
        assertFalse(s.contains("key"));
    }
}
