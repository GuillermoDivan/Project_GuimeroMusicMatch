package com.guimero.musicmatch.domain.repositories;

import java.util.Optional;

import com.guimero.musicmatch.domain.entities.Genre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GenreRepository extends JpaRepository<Genre, Long>{
    Optional<Genre> findByGenreNameIgnoreCase(String genreName);
}
