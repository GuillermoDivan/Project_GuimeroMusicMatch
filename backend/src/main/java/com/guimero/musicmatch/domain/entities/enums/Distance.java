package com.guimero.musicmatch.domain.entities.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
@Getter
public enum Distance {
    MUY_CERCA(5),
    CERCA(25),
    LEJOS(100),
    MUY_LEJOS(500);

    private final int kilometers;
}
