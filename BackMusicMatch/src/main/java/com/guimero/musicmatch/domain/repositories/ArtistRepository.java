package com.guimero.musicmatch.domain.repositories;

import com.guimero.musicmatch.domain.entities.Artist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ArtistRepository extends JpaRepository<Artist, String> {
}
