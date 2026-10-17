package com.guimero.musicmatch.domain.repositories;

import com.guimero.musicmatch.domain.entities.AlgorithmResult;
import com.guimero.musicmatch.domain.entities.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long>, UserRepositoryCustom {
    Page<User> findAllByActive(Boolean active, Pageable paging);
    Optional<User> findByEmail(String email);
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    Optional<User> findBySpotifyId(String spotifyId);
}
