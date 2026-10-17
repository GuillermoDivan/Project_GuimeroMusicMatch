package com.guimero.musicmatch.domain.repositories;

import com.guimero.musicmatch.domain.entities.AdminInvitation;
import com.guimero.musicmatch.domain.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AdminInvitationRepository extends JpaRepository<AdminInvitation, Long> {
    void deleteAllByInvitedEmailIgnoreCaseAndUsedAtIsNull(String invitedEmail);
    Optional<AdminInvitation> findByTokenHashAndUsedAtIsNull(String tokenHash);
    boolean existsByInvitedEmailIgnoreCaseAndUsedAtIsNull(String invitedEmail);
}
