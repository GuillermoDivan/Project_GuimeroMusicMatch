package com.guimero.musicmatch.domain.dtos.mappers;

import com.guimero.musicmatch.domain.dtos.matchpreferences.*;
import com.guimero.musicmatch.domain.entities.MatchPreferences;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface MatchPreferencesMapper {
        MatchPreferencesReadDto convertMatchPreferencesToRead(MatchPreferences matchPreferences);

        @Mapping(target = "matchPreferenceId", ignore = true)
        @Mapping(target = "active", ignore = true)
        @Mapping(target = "userId", ignore = true)
        MatchPreferences convertCreateToMatchPreferences(MatchPreferencesCreateDto matchPreferencesCreateDto);
     }
