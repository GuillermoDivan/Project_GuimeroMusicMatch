package com.guimero.musicmatch.infrastructure.errors;

public class ChatNotFoundException extends RuntimeException{
    public static final String CHAT_NOT_EXISTS_BY_ID_TEXT = "No existe chat con el ID: ";

    public ChatNotFoundException(Long id) {
        super(CHAT_NOT_EXISTS_BY_ID_TEXT + id);
    }
}
