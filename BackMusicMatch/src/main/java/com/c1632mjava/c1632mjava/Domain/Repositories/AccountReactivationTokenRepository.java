package com.c1632mjava.c1632mjava.Domain.Repositories;

import com.c1632mjava.c1632mjava.Domain.Entities.AccountReactivationToken;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AccountReactivationTokenRepository extends JpaRepository<AccountReactivationToken, Long> {
    Optional<AccountReactivationToken> findByTokenHashAndUsedAtIsNull(String tokenHash);
    void deleteAllByUserAndUsedAtIsNull(User user);
}
