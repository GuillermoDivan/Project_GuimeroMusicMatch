package com.c1632mjava.c1632mjava.Application.Implementations;

import com.c1632mjava.c1632mjava.Domain.Dtos.MatchPreferences.MatchPreferencesCreateDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.MatchPreferences.MatchPreferencesReadDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.MatchPreferences.MatchPreferencesUpdateDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Mappers.MatchPreferencesMapper;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.CompatibilityPercentage;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.Distance;
import com.c1632mjava.c1632mjava.Domain.Entities.MatchPreferences;
import com.c1632mjava.c1632mjava.Domain.Repositories.MatchPreferencesRepository;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatchPreferencesServiceImplTest {
    @Mock MatchPreferencesRepository repository;
    @Mock MatchPreferencesMapper mapper;
    @InjectMocks MatchPreferencesServiceImpl service;

    @Test
    void rejectsAnInvertedAgeRange() {
        MatchPreferencesCreateDto dto = new MatchPreferencesCreateDto(
                true, false, false, 45, 18, Distance.CERCA,
                CompatibilityPercentage.NO_DESAFINAN, true, false, false);

        assertThrows(IllegalArgumentException.class, () -> service.createMatchPreferences(1L, dto));
    }

    @Test
    void createReturnsExistingPreferencesWithoutOverwritingThem() {
        MatchPreferences existing = new MatchPreferences();
        existing.setUserId(1L);
        MatchPreferencesReadDto expected = new MatchPreferencesReadDto(
                1L, true, true, false, 18, 40, Distance.CERCA,
                CompatibilityPercentage.NO_DESAFINAN, true, false, false);
        when(repository.findByUserId(1L)).thenReturn(java.util.Optional.of(existing));
        when(mapper.convertMatchPreferencesToRead(existing)).thenReturn(expected);

        assertEquals(expected, service.createMatchPreferences(1L, validCreateDto()));

        verify(mapper, never()).convertCreateToMatchPreferences(any());
        verify(repository, never()).save(any());
    }

    @Test
    void createSavesNewActivePreferences() {
        MatchPreferences mapped = new MatchPreferences();
        MatchPreferencesReadDto expected = new MatchPreferencesReadDto(
                1L, true, false, false, 18, 40, Distance.CERCA,
                CompatibilityPercentage.NO_DESAFINAN, true, false, false);
        when(repository.findByUserId(1L)).thenReturn(java.util.Optional.empty());
        when(mapper.convertCreateToMatchPreferences(any())).thenReturn(mapped);
        when(repository.save(mapped)).thenReturn(mapped);
        when(mapper.convertMatchPreferencesToRead(mapped)).thenReturn(expected);

        assertEquals(expected, service.createMatchPreferences(1L, validCreateDto()));

        assertEquals(1L, mapped.getUserId());
        assertEquals(true, mapped.isActive());
        verify(repository).save(mapped);
    }

    @Test
    void findAndTogglePreferencesHandleMissingAndStateChanges() {
        MatchPreferences preferences = new MatchPreferences();
        preferences.setActive(false);
        MatchPreferencesReadDto expected = new MatchPreferencesReadDto(
                1L, false, false, false, 18, 40, Distance.CERCA,
                CompatibilityPercentage.NO_DESAFINAN, false, false, false);
        when(repository.findByUserId(1L)).thenReturn(java.util.Optional.of(preferences));
        when(mapper.convertMatchPreferencesToRead(preferences)).thenReturn(expected);

        assertEquals(expected, service.findPreferencesByUserId(1L));
        assertEquals(true, service.toggleMatchPreferences(1L));
        assertEquals(false, service.toggleMatchPreferences(1L));
        verify(repository, org.mockito.Mockito.times(2)).save(preferences);

        when(repository.findByUserId(2L)).thenReturn(java.util.Optional.empty());
        assertThrows(UserNotFoundException.class, () -> service.findPreferencesByUserId(2L));
        assertThrows(UserNotFoundException.class, () -> service.toggleMatchPreferences(2L));
    }

    @Test
    void updateChangesAllProvidedFieldsWhenPreferencesAreActive() {
        MatchPreferences preferences = new MatchPreferences();
        preferences.setActive(true);
        when(repository.findByUserId(1L)).thenReturn(java.util.Optional.of(preferences));
        MatchPreferencesReadDto expected = new MatchPreferencesReadDto(
                1L, false, true, true, 25, 55, Distance.LEJOS,
                CompatibilityPercentage.MELODIAS_GEMELAS, false, true, true);
        when(mapper.convertMatchPreferencesToRead(preferences)).thenReturn(expected);

        assertEquals(expected, service.updateMatchPreferences(new MatchPreferencesUpdateDto(
                1L, false, true, true, 25, 55, Distance.LEJOS,
                CompatibilityPercentage.MELODIAS_GEMELAS, false, true, true)));

        assertEquals(25, preferences.getMinAge());
        assertEquals(55, preferences.getMaxAge());
        assertEquals(Distance.LEJOS, preferences.getDistance());
        assertEquals(CompatibilityPercentage.MELODIAS_GEMELAS, preferences.getCompatibilityPercentage());
        verify(repository).save(preferences);
    }

    @Test
    void updateDoesNotSaveInactivePreferences() {
        MatchPreferences preferences = new MatchPreferences();
        preferences.setActive(false);
        when(repository.findByUserId(1L)).thenReturn(java.util.Optional.of(preferences));
        when(mapper.convertMatchPreferencesToRead(preferences)).thenReturn(null);

        service.updateMatchPreferences(new MatchPreferencesUpdateDto(
                1L, false, true, true, 25, 55, null, null, false, true, true));

        verify(repository, never()).save(any());
    }

    private MatchPreferencesCreateDto validCreateDto() {
        return new MatchPreferencesCreateDto(
                true, false, false, 18, 40, Distance.CERCA,
                CompatibilityPercentage.NO_DESAFINAN, true, false, false);
    }
}
