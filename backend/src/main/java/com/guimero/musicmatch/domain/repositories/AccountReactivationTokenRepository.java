package com.guimero.musicmatch.domain.repositories;

import com.guimero.musicmatch.domain.entities.AccountReactivationToken;
import com.guimero.musicmatch.domain.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AccountReactivationTokenRepository extends JpaRepository<AccountReactivationToken, Long> {
    Optional<AccountReactivationToken> findByTokenHashAndUsedAtIsNull(String tokenHash);
    void deleteAllByUserAndUsedAtIsNull(User user);
}
