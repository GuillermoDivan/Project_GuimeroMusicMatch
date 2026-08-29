package com.c1632mjava.c1632mjava.Application.Validations;

import com.c1632mjava.c1632mjava.Infrastructure.Errors.AuthRateLimitException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthRateLimiterTest {
    @Test
    void limitsEachSupportedAuthenticationAction() {
        AuthRateLimiter limiter = new AuthRateLimiter(1, 1, 1, 1, 1);

        for (String action : new String[]{"login", "register", "refresh", "password-reset", "admin-invite"}) {
            limiter.check(action, action);
            assertThrows(AuthRateLimitException.class, () -> limiter.check(action, action));
        }
    }

    @Test
    void blankKeysShareTheUnknownBucketAndUnknownActionsAreRejected() {
        AuthRateLimiter limiter = new AuthRateLimiter(1, 1, 1, 1, 1);

        limiter.check("login", null);
        assertThrows(AuthRateLimitException.class, () -> limiter.check("login", ""));
        assertThrows(IllegalArgumentException.class, () -> limiter.check("unsupported", "key"));
    }

    @Test
    void nonPositiveLimitsAreClampedToOne() {
        AuthRateLimiter limiter = new AuthRateLimiter(0, 0, 0, 0, 0);

        limiter.check("login", "key");
        assertThrows(AuthRateLimitException.class, () -> limiter.check("login", "key"));
    }
}
