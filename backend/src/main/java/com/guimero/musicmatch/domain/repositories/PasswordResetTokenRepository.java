package com.guimero.musicmatch.domain.repositories;

import com.guimero.musicmatch.domain.entities.PasswordResetToken;
import com.guimero.musicmatch.domain.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {
    void deleteAllByUserAndUsedAtIsNull(User user);
    Optional<PasswordResetToken> findByTokenHashAndUsedAtIsNull(String tokenHash);
}
