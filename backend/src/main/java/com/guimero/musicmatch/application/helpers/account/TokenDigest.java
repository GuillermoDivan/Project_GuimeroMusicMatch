package com.guimero.musicmatch.application.helpers.account;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Digest común; emisión, caducidad y errores de negocio pertenecen a cada flujo. */
final class TokenDigest {
    private TokenDigest() {}

    static String sha256(String value, String failureMessage) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(failureMessage, exception);
        }
    }
}
