package com.guimero.musicmatch.domain.dtos.user;

import com.guimero.musicmatch.domain.dtos.ArtistDto;
import com.guimero.musicmatch.domain.dtos.GenreDto;
import com.guimero.musicmatch.domain.entities.enums.Gender;
import com.guimero.musicmatch.domain.entities.enums.SocialBattery;
import lombok.Builder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record UserReadDto(
    Long userId,
    String name,
    LocalDate birthdate,
    String photo,
    Gender gender,
    String pronouns,
    String description,
    SocialBattery socialBattery,
    String currentSong,
    boolean spotifyLinked,
    List<ArtistDto> Artists,
    List<GenreDto> Genres,
    List<Long> bannedUsers
    ){
}
