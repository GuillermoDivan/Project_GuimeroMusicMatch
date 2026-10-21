package com.guimero.musicmatch.infrastructure.errors;

public class GeographyRequiredException extends RuntimeException {
    private final String code;
    public GeographyRequiredException(String code) { super(code); this.code = code; }
    public String code() { return code; }
}
