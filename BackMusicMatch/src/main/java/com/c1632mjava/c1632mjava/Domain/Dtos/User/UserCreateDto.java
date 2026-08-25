package com.c1632mjava.c1632mjava.Domain.Dtos.User;

import com.c1632mjava.c1632mjava.Domain.Entities.Enums.Gender;
import jakarta.validation.constraints.Email;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import lombok.With;
import java.time.LocalDate;

@With
public record UserCreateDto(
    @NotBlank String name,
    @NotBlank @Size(min = 8, max = 72) String password,
    @NotBlank @Email String email,
    @JsonFormat (pattern = "yyyy-MM-dd")
    @NotNull @Past LocalDate birthdate,
    @NotBlank String photo,
    @NotNull Gender gender,
    @NotBlank String pronouns,
    @NotBlank @Size(max = 500) String description){
}
