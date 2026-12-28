package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.infrastructure.errors.GeographyRequiredException;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import com.guimero.musicmatch.domain.dtos.matchpreferences.MatchPreferencesCreateDto;
import com.guimero.musicmatch.domain.dtos.matchpreferences.MatchPreferencesReadDto;
import com.guimero.musicmatch.domain.dtos.matchpreferences.MatchPreferencesUpdateDto;
import com.guimero.musicmatch.domain.dtos.mappers.MatchPreferencesMapper;
import com.guimero.musicmatch.domain.entities.enums.CompatibilityPercentage;
import com.guimero.musicmatch.domain.entities.enums.Distance;
import com.guimero.musicmatch.domain.entities.MatchPreferences;
import com.guimero.musicmatch.domain.repositories.MatchPreferencesRepository;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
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
    @Mock UserRepository users;
    @Mock EntityManager entityManager;
    @InjectMocks MatchPreferencesServiceImpl service;

    @BeforeEach void lockFixture() {
        Mockito.lenient().when(users.lockById(ArgumentMatchers.anyLong()))
            .thenReturn(Optional.of(new User()));
    }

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
        when(repository.findByUserId(1L)).thenReturn(Optional.of(existing));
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
        when(repository.findByUserId(1L)).thenReturn(Optional.empty());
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
        when(repository.findByUserId(1L)).thenReturn(Optional.of(preferences));
        when(mapper.convertMatchPreferencesToRead(preferences)).thenReturn(expected);

        assertEquals(expected, service.findPreferencesByUserId(1L));
        assertEquals(true, service.toggleMatchPreferences(1L));
        assertEquals(false, service.toggleMatchPreferences(1L));
        verify(repository, Mockito.times(2)).save(preferences);

        when(repository.findByUserId(2L)).thenReturn(Optional.empty());
        assertThrows(UserNotFoundException.class, () -> service.findPreferencesByUserId(2L));
        assertThrows(UserNotFoundException.class, () -> service.toggleMatchPreferences(2L));
    }

    @Test
    void updateChangesAllProvidedFieldsWhenPreferencesAreActive() {
        MatchPreferences preferences = new MatchPreferences();
        preferences.setActive(true);
        when(repository.findByUserId(1L)).thenReturn(Optional.of(preferences));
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
        when(repository.findByUserId(1L)).thenReturn(Optional.of(preferences));
        when(mapper.convertMatchPreferencesToRead(preferences)).thenReturn(null);

        service.updateMatchPreferences(new MatchPreferencesUpdateDto(
                1L, false, true, true, 25, 55, Distance.CERCA, null, false, true, true));

        verify(repository, never()).save(any());
    }

    private MatchPreferencesCreateDto validCreateDto() {
        return new MatchPreferencesCreateDto(
                true, false, false, 18, 40, Distance.CERCA,
                CompatibilityPercentage.NO_DESAFINAN, true, false, false);
    }
    @Test void savingMissingDistanceRejectsWithoutSilentDefault() {
        var failure=assertThrows(GeographyRequiredException.class,()->service.createMatchPreferences(1L,
            new MatchPreferencesCreateDto(true,false,false,18,45,null,CompatibilityPercentage.NO_DESAFINAN,true,false,false)));
        assertEquals("DISTANCE_REQUIRED",failure.code());
        verify(repository,never()).save(any());
    }
}
