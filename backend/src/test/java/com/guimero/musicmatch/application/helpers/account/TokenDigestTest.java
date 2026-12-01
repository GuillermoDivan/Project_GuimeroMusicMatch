package com.guimero.musicmatch.application.helpers.account;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TokenDigestTest {
    @Test
    void preservesSha256Utf8AndLowercaseHexVectors() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                TokenDigest.sha256("", "failure"));
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                TokenDigest.sha256("abc", "failure"));
        assertEquals(64, TokenDigest.sha256("Música 🎵", "failure").length());
        assertNotEquals(TokenDigest.sha256("Música 🎵", "failure"), TokenDigest.sha256("Musica 🎵", "failure"));
    }
}
