package com.c1632mjava.c1632mjava.Infrastructure.Errors;

public class MessageNotFoundException extends RuntimeException {
    public MessageNotFoundException(Long id) {
        super("No existe mensaje con el ID: " + id);
    }
}
