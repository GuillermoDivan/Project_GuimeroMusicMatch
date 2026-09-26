package com.guimero.musicmatch.infrastructure.errors;

public class AuthRateLimitException extends RuntimeException {
    public AuthRateLimitException() {
        super("Demasiados intentos. Inténtalo nuevamente más tarde.");
    }
}
