package com.guimero.musicmatch.domain.repositories;

import com.guimero.musicmatch.domain.entities.MatchPreferences;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MatchPreferencesRepository extends JpaRepository <MatchPreferences, Long> {
    Optional<MatchPreferences> findByUserId(Long id);
}
