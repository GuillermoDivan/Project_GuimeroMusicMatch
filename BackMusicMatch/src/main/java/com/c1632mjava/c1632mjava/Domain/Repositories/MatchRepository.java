package com.c1632mjava.c1632mjava.Domain.Repositories;

import com.c1632mjava.c1632mjava.Domain.Entities.Match;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MatchRepository extends JpaRepository<Match, Long> {
    Page<Match> findAllByUser1AndActiveIsTrueOrUser2AndActiveIsTrue(User user1, User user2, Pageable paging);

    List<Match> findAllByUser1OrUser2(User user1, User user2);

    @Query("select m from Match m where (m.user1 = :first and m.user2 = :second) or (m.user1 = :second and m.user2 = :first)")
    Optional<Match> findBetweenUsers(User first, User second);
}
