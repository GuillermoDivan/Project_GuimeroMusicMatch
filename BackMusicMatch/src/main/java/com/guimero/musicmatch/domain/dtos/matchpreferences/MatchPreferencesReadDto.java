package com.guimero.musicmatch.domain.dtos.matchpreferences;

import com.guimero.musicmatch.domain.entities.enums.CompatibilityPercentage;
import com.guimero.musicmatch.domain.entities.enums.Distance;
import jakarta.validation.constraints.NotNull;

public record MatchPreferencesReadDto(
        Long userId,
        boolean female, boolean male, boolean other,
        int minAge, int maxAge,
        Distance distance,
        CompatibilityPercentage compatibilityPercentage,
        boolean longTermRelationship, boolean justFriends, boolean rightNow
        ) {
}
