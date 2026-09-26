package com.guimero.musicmatch.domain.repositories;

import com.guimero.musicmatch.domain.entities.AlgorithmResult;

import java.util.List;

public interface UserRepositoryCustom {
    List<AlgorithmResult> generateAlgorithm(Long loggedUserId);
}
