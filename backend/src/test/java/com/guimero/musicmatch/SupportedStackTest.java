package com.guimero.musicmatch;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SupportedStackTest {

    @Test
    void testsRunOnJava26() {
        assertEquals(26, Runtime.version().feature());
        assertEquals("70.0", System.getProperty("java.class.version"));
    }
}
