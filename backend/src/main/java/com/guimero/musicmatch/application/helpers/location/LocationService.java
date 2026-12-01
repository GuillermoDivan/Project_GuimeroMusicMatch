package com.guimero.musicmatch.application.helpers.location;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;

import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.entities.UserLocation;
import com.guimero.musicmatch.domain.entities.UserLocationState;
import com.guimero.musicmatch.domain.entities.enums.UserRole;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.repositories.UserLocationRepository;
import com.guimero.musicmatch.domain.repositories.UserLocationStateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LocationService {
    private final UserRepository users;
    private final UserLocationRepository points;
    private final UserLocationStateRepository states;
    private final Clock locationClock;
    private final EntityManager entityManager;

    public LocalDateTime now() {
        return LocalDateTime.ofInstant(locationClock.instant(), ZoneOffset.UTC);
    }

    @Transactional
    public LocationResult get(Long id) {
        activeOwner(id);
        UserLocationState state = state(id);
        normalizeLocked(id, state);
        return result(id, state, false);
    }

    @Transactional
    public LocationResult put(Long id, LocationInput input, String expected) {
        activeOwner(id);
        UserLocationState state = state(id);
        normalizeLocked(id, state);
        if (!state.etag().equals(expected)) {
            return result(id, state, true);
        }
        points.save(new UserLocation(id, input.latitude(), input.longitude(), now()));
        state.rotate();
        states.save(state);
        return result(id, state, false);
    }

    @Transactional
    public void delete(Long id) {
        activeOwner(id);
        invalidateLocked(id);
    }

    /** Llamada en la misma TX tras adquirir el ancla User; no vuelve a autorizar la cuenta desactivada. */
    @Transactional
    public void invalidateLocked(Long id) {
        points.findById(id).ifPresent(points::delete);
        UserLocationState state = state(id);
        state.rotate();
        states.save(state);
    }

    @Transactional
    public void purge(Long id) {
        users.lockById(id).ifPresent(user -> normalizeLocked(id, state(id)));
    }

    public List<Long> expiredIds() {
        return points.expiredIds(now());
    }

    private void activeOwner(Long id) {
        User user = users.lockById(id).orElseThrow(() -> new AccessDeniedException("Acceso denegado."));
        entityManager.refresh(user, LockModeType.PESSIMISTIC_WRITE);
        if (!user.isActive() || user.getRole() != UserRole.USER) {
            throw new AccessDeniedException("Acceso denegado.");
        }
    }

    private UserLocationState state(Long id) {
        return states.findById(id).orElseGet(() -> states.save(new UserLocationState(id)));
    }

    private void normalizeLocked(Long id, UserLocationState state) {
        points.findById(id).ifPresent(point -> {
            if (!usable(point, now())) {
                points.delete(point);
                state.rotate();
                states.save(state);
            }
        });
    }

    private boolean usable(UserLocation point, LocalDateTime at) {
        return point.getLatitude() != null && point.getLongitude() != null
                && point.getLatitude().abs().compareTo(BigDecimal.valueOf(90)) <= 0
                && point.getLongitude().abs().compareTo(BigDecimal.valueOf(180)) <= 0
                && point.getReceivedAt() != null && point.getExpiresAt() != null
                && !point.getReceivedAt().isAfter(at)
                && point.getExpiresAt().equals(point.getReceivedAt().plusHours(720))
                && at.isBefore(point.getExpiresAt());
    }

    private LocationResult result(Long id, UserLocationState state, boolean conflict) {
        LocationStatus status = points.findById(id).map(p -> new LocationStatus(true,
                p.getReceivedAt().toInstant(ZoneOffset.UTC), p.getExpiresAt().toInstant(ZoneOffset.UTC)))
                .orElse(new LocationStatus(false, null, null));
        return new LocationResult(status, state.etag(), conflict);
    }
}
