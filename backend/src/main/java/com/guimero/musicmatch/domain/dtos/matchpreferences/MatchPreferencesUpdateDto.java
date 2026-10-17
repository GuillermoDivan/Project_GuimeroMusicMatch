package com.guimero.musicmatch.domain.dtos.matchpreferences;

import com.guimero.musicmatch.domain.entities.enums.CompatibilityPercentage;
import com.guimero.musicmatch.domain.entities.enums.Distance;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record MatchPreferencesUpdateDto(
        @NotNull Long userId,
        @NotNull Boolean female,
        @NotNull Boolean male,
        @NotNull Boolean other,
        @Min(18) @Max(100) int minAge,
        @Min(18) @Max(100) int maxAge,
        @NotNull Distance distance,
        @NotNull CompatibilityPercentage compatibilityPercentage,
        @NotNull Boolean longTermRelationship,
        @NotNull Boolean justFriends,
        @NotNull Boolean rightNow
        ) {
}
