package com.guimero.musicmatch.infrastructure.configurations;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecretConfigurationTest {
    private static final Pattern COMMENTED_CREDENTIAL = Pattern.compile(
            "(?im)^\\h*[#!]\\h*[^\\s:=]*(?:secret|password|client-id|datasource\\.(?:url|username))\\h*[:=]");

    private final Properties config = new Properties() {
        @Override
        public synchronized Object put(Object key, Object value) {
            assertFalse(containsKey(key), "Duplicate configuration key");
            return super.put(key, value);
        }
    };

    @BeforeEach
    void loadConfiguration() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/application.properties")) {
            assertNotNull(stream);
            String text = new String(stream.readAllBytes(), StandardCharsets.ISO_8859_1);
            assertFalse(COMMENTED_CREDENTIAL.matcher(text).find(), "Remove commented credentials");
            config.load(new StringReader(text));
        }
    }

    @Test
    void credentialsMustComeFromEnvironmentWithoutFallbackValues() {
        String spotify = "spring.security.oauth2.client.registration.spotify.";
        Map.of(
                "spring.datasource.url", "DB_URL",
                "spring.datasource.username", "DB_USERNAME",
                "spring.datasource.password", "DB_PASSWORD",
                "jwt.secret", "JWT_SECRET",
                spotify + "client-id", "SPOTIFY_CLIENT_ID",
                spotify + "client-secret", "SPOTIFY_CLIENT_SECRET",
                "spring.mail.username", "MAIL_USERNAME",
                "spring.mail.password", "MAIL_PASSWORD"
        ).forEach((key, variable) -> {
            // Keep the configured value out of failure reports.
            String expected = "${" + variable + "}";
            assertTrue(expected.equals(config.getProperty(key)), key);
        });
    }

    @Test
    void securityLogsUseNonVerboseDefaults() {
        Set<String> levels = Set.of("OFF", "ERROR", "WARN", "INFO");
        for (String logger : Set.of("org.springframework.security", "org.springframework.security.oauth2")) {
            String level = config.getProperty("logging.level." + logger, "");
            assertTrue(levels.contains(level), logger);
        }
    }
}
