package com.guimero.musicmatch.infrastructure.errors;

public class ChatNotNullException extends RuntimeException{
    public static final String CHAT_NOT_NULL_TEXT = "El chat no puede ser nulo.";

    public ChatNotNullException() {
        super(CHAT_NOT_NULL_TEXT);
    }
}
