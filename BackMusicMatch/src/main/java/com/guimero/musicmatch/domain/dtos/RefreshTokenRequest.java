package com.guimero.musicmatch.domain.dtos;

import jakarta.validation.constraints.NotBlank;

public record RefreshTokenRequest(@NotBlank String refresh) {
}
