package com.guimero.musicmatch.domain.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequestDto(
        @NotBlank @Email
        String email,
        @NotBlank
        String password) {
}
