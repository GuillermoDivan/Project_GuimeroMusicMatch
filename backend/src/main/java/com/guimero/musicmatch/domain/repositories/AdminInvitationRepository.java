package com.guimero.musicmatch.domain.repositories;

import com.guimero.musicmatch.domain.entities.AdminInvitation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface AdminInvitationRepository extends JpaRepository<AdminInvitation, Long> {
    void deleteAllByInvitedEmailIgnoreCaseAndUsedAtIsNull(String invitedEmail);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AdminInvitation> findByTokenHashAndUsedAtIsNull(String tokenHash);
    boolean existsByInvitedEmailIgnoreCaseAndUsedAtIsNull(String invitedEmail);
}
