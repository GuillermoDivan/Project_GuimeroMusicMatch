package com.guimero.musicmatch.domain.dtos;

import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record AuthResponse(@NotNull String access, @NotNull String refresh, @NotNull Long userId, @NotNull String role) {
}
