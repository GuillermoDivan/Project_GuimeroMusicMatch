package com.guimero.musicmatch.domain.dtos.user;

import com.guimero.musicmatch.domain.entities.enums.Gender;
import com.guimero.musicmatch.domain.entities.enums.SocialBattery;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record UserUpdateDto(
    @NotNull Long userId,
    String name,
    String password,
    LocalDate birthdate,
    String photo,
    Gender gender,
    String pronouns,
    String description,
    SocialBattery socialBattery,
    String currentSong){
}

