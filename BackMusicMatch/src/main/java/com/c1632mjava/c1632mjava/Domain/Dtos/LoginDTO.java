package com.c1632mjava.c1632mjava.Domain.Dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginDTO(
        @NotBlank @Email
        String email,
        @NotBlank
        String password) {
}
