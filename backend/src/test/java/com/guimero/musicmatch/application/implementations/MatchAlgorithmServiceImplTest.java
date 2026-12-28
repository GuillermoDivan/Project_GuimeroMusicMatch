package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.application.helpers.location.GeographicPairService;
import com.guimero.musicmatch.application.helpers.location.LocationCleanup;
import com.guimero.musicmatch.application.helpers.location.LocationResult;
import com.guimero.musicmatch.application.helpers.location.LocationService;
import com.guimero.musicmatch.application.helpers.location.LocationStatus;
import com.guimero.musicmatch.domain.entities.MatchPreferences;
import com.guimero.musicmatch.domain.entities.enums.Distance;
import com.guimero.musicmatch.domain.repositories.MatchPreferencesRepository;
import com.guimero.musicmatch.infrastructure.errors.GeographyRequiredException;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;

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
    @Mock LocationService locations;
    @Mock LocationCleanup cleanup;
    @Mock GeographicPairService pairs;
    @Mock MatchPreferencesRepository preferences;
    @InjectMocks MatchAlgorithmServiceImpl service;

    @Test
    void skipsCandidatesThatAlreadyHaveAnExistingMatch() {
        AlgorithmResult candidate = new AlgorithmResult(1L, 2L, BigDecimal.valueOf(86.5));
        var preference = new MatchPreferences();
        preference.setDistance(Distance.CERCA);
        when(preferences.findByUserId(1L)).thenReturn(Optional.of(preference));
        when(locations.get(1L)).thenReturn(new LocationResult(
            new LocationStatus(true, null, null), "tag", false));
        when(userRepository.generateAlgorithm(1L)).thenReturn(Collections.singletonList(candidate));
        when(matchService.existsBetween(1L, 2L)).thenReturn(true);

        assertTrue(service.generateAlgorithm(1L).isEmpty());
        verify(matchService, never()).createMatch(any());
    }
    @Test void missingRadioOrPointIsActionableAndNeverCallsProcedure() {
        when(preferences.findByUserId(1L)).thenReturn(Optional.empty());
        var absent=Assertions.assertThrows(GeographyRequiredException.class,()->service.generateAlgorithm(1L));
        Assertions.assertEquals("DISTANCE_REQUIRED",absent.code());
        var preference=new MatchPreferences();
        when(preferences.findByUserId(1L)).thenReturn(Optional.of(preference));
        Assertions.assertThrows(GeographyRequiredException.class,()->service.generateAlgorithm(1L));
        preference.setDistance(Distance.CERCA);
        when(locations.get(1L)).thenReturn(new LocationResult(
            new LocationStatus(false,null,null),"tag",false));
        var noPoint=Assertions.assertThrows(GeographyRequiredException.class,()->service.generateAlgorithm(1L));
        Assertions.assertEquals("LOCATION_REQUIRED",noPoint.code());
        verify(userRepository,never()).generateAlgorithm(anyLong());verifyNoInteractions(pairs);
    }
}
