package com.guimero.musicmatch.domain.services;

import com.guimero.musicmatch.domain.dtos.matchpreferences.MatchPreferencesCreateDto;
import com.guimero.musicmatch.domain.dtos.matchpreferences.MatchPreferencesReadDto;
import com.guimero.musicmatch.domain.dtos.matchpreferences.MatchPreferencesUpdateDto;
import jakarta.persistence.EntityNotFoundException;


public interface MatchPreferencesService {
    MatchPreferencesReadDto createMatchPreferences(Long userId, MatchPreferencesCreateDto matchPreferencesCreateDto);
    MatchPreferencesReadDto findPreferencesByUserId(Long id);
    MatchPreferencesReadDto updateMatchPreferences(MatchPreferencesUpdateDto matchPreferencesUpdateDto);
    Boolean toggleMatchPreferences(Long userId);
}
