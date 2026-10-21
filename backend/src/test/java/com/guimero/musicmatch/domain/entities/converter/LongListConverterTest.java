package com.guimero.musicmatch.domain.entities.converter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LongListConverterTest {
    private final LongListConverter converter = new LongListConverter();

    @Test
    void nullRemainsNullInBothDirections() {
        assertNull(converter.convertToDatabaseColumn(null));
        assertNull(converter.convertToEntityAttribute(null));
    }

    @Test
    void emptyListRoundTripsToAMutableEmptyList() {
        byte[] stored = converter.convertToDatabaseColumn(new ArrayList<>());
        assertNotNull(stored);
        assertEquals(0, stored.length);
        List<Long> restored = converter.convertToEntityAttribute(stored);
        assertEquals(List.of(), restored);
        restored.add(9L);
        assertEquals(List.of(9L), restored);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "[]", "[ ]", " [ ] "})
    void readsEmptyCurrentAndLegacyRepresentations(String stored) {
        assertEquals(List.of(), converter.convertToEntityAttribute(stored.getBytes(StandardCharsets.UTF_8)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1,2", "1,2,", "[1, 2]", " [1, 2] ", " 1, 2 "})
    void readsCurrentAndLegacyLists(String stored) {
        assertEquals(List.of(1L, 2L), converter.convertToEntityAttribute(stored.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void preservesNonEmptyWriterAndRoundTrip() {
        var values = List.of(1L, 2L, Long.MAX_VALUE);
        byte[] stored = converter.convertToDatabaseColumn(values);
        assertEquals("1,2,9223372036854775807,", new String(stored, StandardCharsets.UTF_8));
        assertEquals(values, converter.convertToEntityAttribute(stored));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "1,,2", "1,invalid", "[1, 2", "1,2]", "1,,", ",", "[1,]", "9223372036854775808"})
    void rejectsCorruptValuesRatherThanDroppingIds(String stored) {
        assertThrows(NumberFormatException.class,
                () -> converter.convertToEntityAttribute(stored.getBytes(StandardCharsets.UTF_8)));
    }
}
