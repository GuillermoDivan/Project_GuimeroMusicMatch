package com.c1632mjava.c1632mjava.Infrastructure.Errors;

public class SpotifyAuthenticationException extends RuntimeException {
    private final String errorCode;

    public SpotifyAuthenticationException(String errorCode) {
        super(errorCode);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
