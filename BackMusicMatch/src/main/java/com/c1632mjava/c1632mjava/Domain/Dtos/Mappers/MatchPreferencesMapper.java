package com.c1632mjava.c1632mjava.Domain.Dtos.Mappers;

import com.c1632mjava.c1632mjava.Domain.Dtos.MatchPreferences.*;
import com.c1632mjava.c1632mjava.Domain.Entities.MatchPreferences;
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
