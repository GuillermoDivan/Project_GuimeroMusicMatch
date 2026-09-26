package com.guimero.musicmatch.infrastructure.errors;

public class MessageNotFoundException extends RuntimeException {
    public MessageNotFoundException(Long id) {
        super("No existe mensaje con el ID: " + id);
    }
}
