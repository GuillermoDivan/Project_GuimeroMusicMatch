package com.guimero.musicmatch.application.validations;

import com.guimero.musicmatch.infrastructure.errors.IdLessThanOneException;
import com.guimero.musicmatch.infrastructure.errors.IdNotNullException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResourceIdsTest {
    @Test
    void preservesResourceErrorsAndPositiveLongRange() {
        assertThrows(IdNotNullException.class, () -> ResourceIds.requirePositive(null, "chat"));
        assertThrows(IdLessThanOneException.class, () -> ResourceIds.requirePositive(0L, "chat"));
        assertThrows(IdLessThanOneException.class, () -> ResourceIds.requirePositive(-1L, "match"));
        assertDoesNotThrow(() -> ResourceIds.requirePositive(1L, "chat"));
        assertDoesNotThrow(() -> ResourceIds.requirePositive(Long.MAX_VALUE, "match"));
    }
}
