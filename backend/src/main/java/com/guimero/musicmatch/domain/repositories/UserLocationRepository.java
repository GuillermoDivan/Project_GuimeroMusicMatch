package com.guimero.musicmatch.domain.repositories;

import com.guimero.musicmatch.domain.entities.UserLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDateTime;
import java.util.List;

public interface UserLocationRepository extends JpaRepository<UserLocation, Long> {
    @Query("select l.userId from UserLocation l where l.expiresAt <= :now")
    List<Long> expiredIds(LocalDateTime now);
}
