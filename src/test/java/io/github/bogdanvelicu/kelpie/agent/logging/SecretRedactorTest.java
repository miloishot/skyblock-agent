package io.github.bogdanvelicu.kelpie.agent.logging;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecretRedactorTest {
    private static final String KNOWN = "my-known-secret-value-42";
    private static final String DEEPSEEK_SHAPE = "sk-abcdef0123456789abcdef";
    private static final String JEV_SHAPE = "apikey_abcdef0123456789_deadbeef01234567";
    private static final String BEARER = "abcDEF0123456789.xyz";

    @Test
    void redactsKnownValuesAndCredentialPatterns() {
        SecretRedactor r = new SecretRedactor(List.of(KNOWN, "short"));
        String message = "known=" + KNOWN + " ds=" + DEEPSEEK_SHAPE + " jev=" + JEV_SHAPE
                + " Authorization: Bearer " + BEARER
                + " url=https://example.test/x?token=topsecret123&x=1"
                + " hook=https://discord.com/api/webhooks/123456/topsecretwebhook"
                + " api_key=supersecretvalue";
        String out = r.redact(message);
        for (String leaked : List.of(KNOWN, DEEPSEEK_SHAPE, JEV_SHAPE, BEARER, "topsecret123", "topsecretwebhook",
                "supersecretvalue")) {
            assertFalse(out.contains(leaked), "leaked " + leaked + " in: " + out);
        }
        assertTrue(out.contains(SecretRedactor.REDACTED));
        assertTrue(out.contains("url=https://example.test/x?token=[REDACTED]&x=1"));
        assertTrue(out.contains("Bearer [REDACTED]"));
    }

    @Test
    void leavesHarmlessTextAloneAndHandlesNull() {
        SecretRedactor r = new SecretRedactor(List.of());
        assertEquals("", r.redact(null));
        assertEquals("collected 12 logs in 4m", r.redact("collected 12 logs in 4m"));
        assertEquals("token budget is $5", r.redact("token budget is $5"));
    }

    @Test
    void redactingLoggerNeverPassesSecretsToTheSink() {
        List<String> lines = new ArrayList<>();
        RedactingLogger log = RedactingLogger.toConsumer(lines::add,
                new SecretRedactor(List.of(KNOWN, DEEPSEEK_SHAPE, JEV_SHAPE)));
        log.info("request with " + KNOWN + " and Authorization: Bearer " + BEARER);
        log.warn("deepseek=" + DEEPSEEK_SHAPE + " jev=" + JEV_SHAPE);
        log.error("failed while using " + KNOWN,
                new IllegalStateException("token " + JEV_SHAPE + " rejected"));
        String all = String.join("\n", lines);
        for (String leaked : List.of(KNOWN, DEEPSEEK_SHAPE, JEV_SHAPE, BEARER)) {
            assertFalse(all.contains(leaked), "leaked " + leaked + " in: " + all);
        }
        assertTrue(all.contains("INFO"));
        assertTrue(all.contains("WARN"));
        assertTrue(all.contains("ERROR"));
        assertTrue(all.contains("IllegalStateException"));
        assertTrue(all.contains(SecretRedactor.REDACTED));
    }

    @Test
    void replacementIsStableIfCalledTwice() {
        SecretRedactor r = new SecretRedactor(List.of(KNOWN));
        String once = r.redact("value=" + KNOWN + " header: Bearer " + BEARER);
        assertEquals(once, r.redact(once));
    }
}
