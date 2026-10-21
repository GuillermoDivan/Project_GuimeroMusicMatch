package com.guimero.musicmatch.application.services;

import com.guimero.musicmatch.domain.dtos.match.*;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.MatchService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class GeographicPairServiceTest {
    @Mock UserRepository users; @Mock MatchService matches; @Mock JdbcTemplate jdbc;
    @InjectMocks GeographicPairService pairs;
    @Test void selfAndExistingPairsNeverCreateChats(){
        assertTrue(pairs.createIfEligible(new MatchCreateDto(50f,1L,1L)).isEmpty());verifyNoInteractions(users,matches,jdbc);
        when(users.lockById(anyLong())).thenReturn(Optional.of(new com.guimero.musicmatch.domain.entities.User()));
        when(matches.existsBetween(2L,1L)).thenReturn(true);
        assertTrue(pairs.createIfEligible(new MatchCreateDto(50f,2L,1L)).isEmpty());
        var order=inOrder(users);order.verify(users).lockById(1L);order.verify(users).lockById(2L);verifyNoInteractions(jdbc);
    }
    @Test void nullOrFalseCurrentSqlResultCannotPersistAndMissingRoutineFailsClosed(){
        when(users.lockById(anyLong())).thenReturn(Optional.of(new com.guimero.musicmatch.domain.entities.User()));
        when(jdbc.queryForObject(anyString(),eq(Integer.class),eq(1L),eq(2L))).thenReturn(null,0).thenThrow(new IllegalStateException("routine absent"));
        assertTrue(pairs.createIfEligible(new MatchCreateDto(50f,1L,2L)).isEmpty());
        assertTrue(pairs.createIfEligible(new MatchCreateDto(50f,1L,2L)).isEmpty());
        assertThrows(IllegalStateException.class,()->pairs.createIfEligible(new MatchCreateDto(50f,1L,2L)));
        verify(matches,never()).createMatch(any());
    }
}
