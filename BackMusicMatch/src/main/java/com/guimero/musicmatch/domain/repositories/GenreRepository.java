package com.guimero.musicmatch.domain.repositories;

import com.guimero.musicmatch.domain.entities.Genre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GenreRepository extends JpaRepository<Genre, Long>{
    java.util.Optional<Genre> findByGenreNameIgnoreCase(String genreName);
}
