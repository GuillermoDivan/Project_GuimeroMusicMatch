package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.domain.entities.AlgorithmResult;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.MatchService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Collections;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchAlgorithmServiceImplTest {
    @Mock UserRepository userRepository;
    @Mock MatchService matchService;
    @Mock com.guimero.musicmatch.application.services.LocationService locations;
    @Mock com.guimero.musicmatch.application.services.LocationCleanup cleanup;
    @Mock com.guimero.musicmatch.application.services.GeographicPairService pairs;
    @Mock com.guimero.musicmatch.domain.repositories.MatchPreferencesRepository preferences;
    @InjectMocks MatchAlgorithmServiceImpl service;

    @Test
    void skipsCandidatesThatAlreadyHaveAnExistingMatch() {
        AlgorithmResult candidate = new AlgorithmResult(1L, 2L, BigDecimal.valueOf(86.5));
        var preference = new com.guimero.musicmatch.domain.entities.MatchPreferences();
        preference.setDistance(com.guimero.musicmatch.domain.entities.enums.Distance.CERCA);
        when(preferences.findByUserId(1L)).thenReturn(java.util.Optional.of(preference));
        when(locations.get(1L)).thenReturn(new com.guimero.musicmatch.application.services.LocationService.Result(
            new com.guimero.musicmatch.application.services.LocationService.Status(true, null, null), "tag", false));
        when(userRepository.generateAlgorithm(1L)).thenReturn(Collections.singletonList(candidate));
        when(matchService.existsBetween(1L, 2L)).thenReturn(true);

        assertTrue(service.generateAlgorithm(1L).isEmpty());
        verify(matchService, never()).createMatch(any());
    }
    @Test void missingRadioOrPointIsActionableAndNeverCallsProcedure() {
        when(preferences.findByUserId(1L)).thenReturn(java.util.Optional.empty());
        var absent=org.junit.jupiter.api.Assertions.assertThrows(com.guimero.musicmatch.infrastructure.errors.GeographyRequiredException.class,()->service.generateAlgorithm(1L));
        org.junit.jupiter.api.Assertions.assertEquals("DISTANCE_REQUIRED",absent.code());
        var preference=new com.guimero.musicmatch.domain.entities.MatchPreferences();
        when(preferences.findByUserId(1L)).thenReturn(java.util.Optional.of(preference));
        org.junit.jupiter.api.Assertions.assertThrows(com.guimero.musicmatch.infrastructure.errors.GeographyRequiredException.class,()->service.generateAlgorithm(1L));
        preference.setDistance(com.guimero.musicmatch.domain.entities.enums.Distance.CERCA);
        when(locations.get(1L)).thenReturn(new com.guimero.musicmatch.application.services.LocationService.Result(
            new com.guimero.musicmatch.application.services.LocationService.Status(false,null,null),"tag",false));
        var noPoint=org.junit.jupiter.api.Assertions.assertThrows(com.guimero.musicmatch.infrastructure.errors.GeographyRequiredException.class,()->service.generateAlgorithm(1L));
        org.junit.jupiter.api.Assertions.assertEquals("LOCATION_REQUIRED",noPoint.code());
        verify(userRepository,never()).generateAlgorithm(anyLong());verifyNoInteractions(pairs);
    }
}
