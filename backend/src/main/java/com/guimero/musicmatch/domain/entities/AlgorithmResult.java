package com.guimero.musicmatch.domain.entities;

import java.math.BigDecimal;

public record AlgorithmResult(
        Long user1,
        Long user2,
        BigDecimal compatibilityPercentage
) {
}
