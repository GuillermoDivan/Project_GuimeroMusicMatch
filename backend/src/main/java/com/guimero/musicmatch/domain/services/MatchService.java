package com.guimero.musicmatch.domain.services;

import com.guimero.musicmatch.domain.dtos.match.MatchCreateDto;
import com.guimero.musicmatch.domain.dtos.match.MatchReadDto;
import com.guimero.musicmatch.domain.entities.Match;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface MatchService {
    MatchReadDto findMatchById(Long id);
    Page<MatchReadDto> findAllMatchesByUserId(Long userId, Pageable paging);
    MatchReadDto createMatch(MatchCreateDto dto);
    boolean existsBetween(Long firstUserId, Long secondUserId);
    void deleteMatch(Long id);
}
