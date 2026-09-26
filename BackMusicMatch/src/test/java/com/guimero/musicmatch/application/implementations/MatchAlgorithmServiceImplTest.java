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
    @InjectMocks MatchAlgorithmServiceImpl service;

    @Test
    void skipsCandidatesThatAlreadyHaveAnExistingMatch() {
        AlgorithmResult candidate = new AlgorithmResult(1L, 2L, BigDecimal.valueOf(86.5));
        when(userRepository.generateAlgorithm(1L)).thenReturn(Collections.singletonList(candidate));
        when(matchService.existsBetween(1L, 2L)).thenReturn(true);

        assertTrue(service.generateAlgorithm(1L).isEmpty());
        verify(matchService, never()).createMatch(any());
    }
}
