package com.guimero.musicmatch.application.helpers.location;

import jakarta.persistence.EntityManager;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import com.guimero.musicmatch.domain.entities.*;
import com.guimero.musicmatch.domain.entities.enums.UserRole;
import com.guimero.musicmatch.domain.repositories.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LocationServiceTest {
    @Mock UserRepository users;
    @Mock UserLocationRepository points;
    @Mock UserLocationStateRepository states;
    @Mock EntityManager entityManager;
    LocationService service;
    static final Instant NOW=Instant.parse("2026-10-21T00:00:00Z");
    @BeforeEach void setup(){service=new LocationService(users,points,states,Clock.fixed(NOW,ZoneOffset.UTC),entityManager);}
    @Test void currentInactiveAdminAndMissingAccountsAreRejectedBeforeStateRead() {
        for(User user:List.of(User.builder().active(false).build(),User.builder().active(true).role(UserRole.ADMIN).build())) {
            when(users.lockById(1L)).thenReturn(Optional.of(user));
            assertThrows(AccessDeniedException.class,()->service.get(1L));
        }
        when(users.lockById(1L)).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class,()->service.get(1L));verifyNoInteractions(states,points);
    }
    @Test void corruptOrFuturePointIsNormalizedAndRevisionRotatedWithoutEcho() {
        var now=LocalDateTime.ofInstant(NOW,ZoneOffset.UTC);
        for(int invalid=0;invalid<8;invalid++) {
            var state=new UserLocationState(1L);String revision=state.etag();var point=mock(UserLocation.class);
            lenient().when(point.getLatitude()).thenReturn(invalid==0?null:invalid==1?BigDecimal.valueOf(91):BigDecimal.ZERO);
            lenient().when(point.getLongitude()).thenReturn(invalid==2?null:invalid==3?BigDecimal.valueOf(181):BigDecimal.ZERO);
            lenient().when(point.getReceivedAt()).thenReturn(invalid==4?null:invalid==5?now.plusSeconds(1):now);
            lenient().when(point.getExpiresAt()).thenReturn(invalid==6?null:now.plusHours(719));
            when(users.lockById(1L)).thenReturn(Optional.of(User.builder().active(true).build()));
            when(states.findById(1L)).thenReturn(Optional.of(state));
            when(points.findById(1L)).thenReturn(Optional.of(point),Optional.empty());
            assertFalse(service.get(1L).status().available());verify(points).delete(point);assertNotEquals(revision,state.etag());
        }
    }
    @Test void purgeOfMissingAccountCannotDeleteAnUnrelatedPoint(){
        when(users.lockById(1L)).thenReturn(Optional.empty());service.purge(1L);verifyNoInteractions(points,states);
    }
    @Test void startupFailureRemainsVisibleAndNotReady() {
        var cleanup=new LocationCleanup(service);
        assertThrows(ResponseStatusException.class,cleanup::requireReady);
        when(points.expiredIds(any())).thenThrow(new IllegalStateException("storage unavailable"));
        assertThrows(IllegalStateException.class,()->cleanup.run(null));
        assertThrows(ResponseStatusException.class,cleanup::requireReady);
    }
}
