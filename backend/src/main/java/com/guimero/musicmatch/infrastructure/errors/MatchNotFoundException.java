package com.guimero.musicmatch.infrastructure.errors;

public class MatchNotFoundException extends RuntimeException{
    public static final String MATCH_NOT_EXISTS_BY_ID_TEXT = "No existe match con ese ID: ";

    public MatchNotFoundException(Long id) {
        super(MATCH_NOT_EXISTS_BY_ID_TEXT + id);
    }
}
