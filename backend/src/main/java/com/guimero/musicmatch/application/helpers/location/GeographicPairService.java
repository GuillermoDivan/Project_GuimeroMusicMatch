package com.guimero.musicmatch.application.helpers.location;

import com.guimero.musicmatch.domain.dtos.match.*;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.MatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class GeographicPairService {
    private final UserRepository users;
    private final MatchService matches;
    private final JdbcTemplate jdbc;

    /** Frontera proxy real por par: sin snapshot RR previa; ambos anclajes en orden total. */
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public Optional<MatchReadDto> createIfEligible(MatchCreateDto dto) {
        if (dto.user1().equals(dto.user2())) return Optional.empty();
        users.lockById(Math.min(dto.user1(), dto.user2())).orElseThrow();
        users.lockById(Math.max(dto.user1(), dto.user2())).orElseThrow();
        if (matches.existsBetween(dto.user1(), dto.user2())) return Optional.empty();
        Integer eligible = jdbc.queryForObject("SELECT geo_eligible(?, ?, UTC_TIMESTAMP(6))", Integer.class,
                dto.user1(), dto.user2());
        if (!Integer.valueOf(1).equals(eligible)) return Optional.empty();
        return Optional.of(matches.createMatch(dto));
    }
}
