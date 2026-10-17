package com.guimero.musicmatch.infrastructure.errors;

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
