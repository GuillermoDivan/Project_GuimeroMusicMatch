package com.guimero.musicmatch.application.validations;

import com.guimero.musicmatch.infrastructure.errors.IdLessThanOneException;
import com.guimero.musicmatch.infrastructure.errors.IdNotNullException;

/** Validación compartida de IDs de recursos; no interpreta destinos de protocolo. */
public final class ResourceIds {
    private ResourceIds() {}

    public static void requirePositive(Long id, String subject) {
        if (id == null) {
            throw new IdNotNullException(subject);
        }
        if (id < 1) {
            throw new IdLessThanOneException(subject);
        }
    }
}
