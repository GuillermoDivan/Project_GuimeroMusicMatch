package com.guimero.musicmatch.domain.services;

import com.guimero.musicmatch.domain.dtos.match.MatchReadDto;

import java.util.List;

public interface MatchAlgorithmService {

    List<MatchReadDto> generateAlgorithm(Long userId);

}
