package com.c1632mjava.c1632mjava.Domain.Dtos;

import jakarta.validation.constraints.NotBlank;

public record RefreshTokenRequest(@NotBlank String refresh) {
}
