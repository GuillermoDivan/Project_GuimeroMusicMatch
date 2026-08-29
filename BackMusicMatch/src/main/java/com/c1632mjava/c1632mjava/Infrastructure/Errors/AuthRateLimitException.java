package com.c1632mjava.c1632mjava.Infrastructure.Errors;

public class AuthRateLimitException extends RuntimeException {
    public AuthRateLimitException() {
        super("Demasiados intentos. Inténtalo nuevamente más tarde.");
    }
}
