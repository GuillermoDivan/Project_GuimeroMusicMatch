package com.guimero.musicmatch.application.helpers.chat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class MessageRateLimiter {
    private final int maxMessages;
    private final Clock clock = Clock.systemUTC();
    private final Map<String, ArrayDeque<Instant>> attempts = new ConcurrentHashMap<>();

    public MessageRateLimiter(@Value("${app.chat.max-messages-per-minute:20}") int maxMessages) {
        this.maxMessages = Math.max(1, maxMessages);
    }

    public void check(String userEmail, Long chatId) {
        String key = userEmail.toLowerCase() + ":" + chatId;
        Instant now = clock.instant();
        Instant windowStart = now.minusSeconds(60);
        ArrayDeque<Instant> userAttempts = attempts.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (userAttempts) {
            while (!userAttempts.isEmpty() && userAttempts.peekFirst().isBefore(windowStart)) {
                userAttempts.removeFirst();
            }
            if (userAttempts.size() >= maxMessages) {
                throw new IllegalArgumentException("Has alcanzado el límite de mensajes por minuto.");
            }
            userAttempts.addLast(now);
        }
    }
}
