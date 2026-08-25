package com.c1632mjava.c1632mjava.Application.Implementations;

import com.c1632mjava.c1632mjava.Domain.Dtos.MatchPreferences.MatchPreferencesCreateDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Mappers.MatchPreferencesMapper;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.CompatibilityPercentage;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.Distance;
import com.c1632mjava.c1632mjava.Domain.Repositories.MatchPreferencesRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;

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
}
