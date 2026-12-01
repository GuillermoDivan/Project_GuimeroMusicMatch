package com.guimero.musicmatch.application.helpers.chat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class MessageRateLimiterTest {
    @Test
    void limitsMessagesPerUserAndChatCaseInsensitively() {
        MessageRateLimiter limiter = new MessageRateLimiter(1);

        limiter.check("USER@example.com", 4L);

        assertThrows(IllegalArgumentException.class, () -> limiter.check("user@example.com", 4L));
    }

    @Test
    void keepsSeparateBucketsForDifferentChatsAndClampsLimit() {
        MessageRateLimiter limiter = new MessageRateLimiter(0);

        limiter.check("user@example.com", 4L);
        limiter.check("user@example.com", 5L);
        assertThrows(IllegalArgumentException.class, () -> limiter.check("user@example.com", 4L));
    }
}
