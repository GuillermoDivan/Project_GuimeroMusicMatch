package com.guimero.musicmatch.application.helpers.account;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;

/** Una dirección de buzón, nunca una lista ni cabeceras SMTP. */
final class MailRecipient {
    private MailRecipient() {}

    static String requireSingle(String value) {
        if (value == null || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) {
            throw new IllegalArgumentException("El correo no es válido.");
        }
        try {
            InternetAddress address = new InternetAddress(value, true);
            address.validate();
            if (!value.equals(address.getAddress()) || address.isGroup()) {
                throw new AddressException("Se requiere un único buzón.");
            }
            return value;
        } catch (AddressException exception) {
            throw new IllegalArgumentException("El correo no es válido.");
        }
    }
}
