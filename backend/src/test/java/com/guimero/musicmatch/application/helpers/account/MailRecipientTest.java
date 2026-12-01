package com.guimero.musicmatch.application.helpers.account;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class MailRecipientTest {
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "a@example.com\r\nBcc: b@example.com", "a@example.com\nb@example.com",
            "a@example.com,b@example.com", "a@example.com;b@example.com", "Name <a@example.com>",
            "group:a@example.com;", "not-an-email"})
    void rejectsHeadersListsAndNonMailboxValues(String value) {
        assertThrows(IllegalArgumentException.class, () -> MailRecipient.requireSingle(value));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ana@example.com", "ana+tag@example.test", "o'connor@example.test"})
    void preservesLegitimateMailbox(String value) {
        assertEquals(value, MailRecipient.requireSingle(value));
    }
}
