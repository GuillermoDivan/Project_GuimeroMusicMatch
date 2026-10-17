package com.guimero.musicmatch.domain.dtos.match;

import jakarta.validation.constraints.NotNull;

public record MatchCreateDto(

    Float compatibilityPercentage,
    @NotNull
    Long user1,
    @NotNull
    Long user2
) {
}
