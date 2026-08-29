package com.c1632mjava.c1632mjava.Application.Validations;

import com.c1632mjava.c1632mjava.Infrastructure.Errors.AuthRateLimitException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthRateLimiter {
    private final int loginLimit;
    private final int registerLimit;
    private final int refreshLimit;
    private final int passwordResetLimit;
    private final int adminInvitationLimit;
    private final Map<String, ArrayDeque<Instant>> attempts = new ConcurrentHashMap<>();

    public AuthRateLimiter(
            @Value("${app.auth.rate-limit.login-per-minute:10}") int loginLimit,
            @Value("${app.auth.rate-limit.register-per-hour:5}") int registerLimit,
            @Value("${app.auth.rate-limit.refresh-per-minute:20}") int refreshLimit,
            @Value("${app.auth.rate-limit.password-reset-per-hour:5}") int passwordResetLimit,
            @Value("${app.auth.rate-limit.admin-invitation-per-hour:5}") int adminInvitationLimit) {
        this.loginLimit = Math.max(1, loginLimit);
        this.registerLimit = Math.max(1, registerLimit);
        this.refreshLimit = Math.max(1, refreshLimit);
        this.passwordResetLimit = Math.max(1, passwordResetLimit);
        this.adminInvitationLimit = Math.max(1, adminInvitationLimit);
    }

    public void check(String action, String key) {
        int limit = switch (action) {
            case "login" -> loginLimit;
            case "register" -> registerLimit;
            case "refresh" -> refreshLimit;
            case "password-reset" -> passwordResetLimit;
            case "admin-invite" -> adminInvitationLimit;
            default -> throw new IllegalArgumentException("Acción de autenticación desconocida.");
        };
        Duration window = action.equals("register") || action.equals("password-reset") || action.equals("admin-invite")
                ? Duration.ofHours(1) : Duration.ofMinutes(1);
        String bucket = action + ":" + (key == null || key.isBlank() ? "unknown" : key);
        Instant now = Instant.now();
        Instant start = now.minus(window);
        ArrayDeque<Instant> timestamps = attempts.computeIfAbsent(bucket, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(start)) {
                timestamps.removeFirst();
            }
            if (timestamps.size() >= limit) {
                throw new AuthRateLimitException();
            }
            timestamps.addLast(now);
        }
    }
}
