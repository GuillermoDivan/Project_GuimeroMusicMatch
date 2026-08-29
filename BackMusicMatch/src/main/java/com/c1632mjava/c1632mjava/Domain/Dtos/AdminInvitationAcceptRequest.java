package com.c1632mjava.c1632mjava.Domain.Dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminInvitationAcceptRequest(
        @NotBlank String token,
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(min = 8, max = 72) String password) {
}
