package com.c1632mjava.c1632mjava.Domain.Repositories;

import com.c1632mjava.c1632mjava.Domain.Entities.AdminInvitation;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AdminInvitationRepository extends JpaRepository<AdminInvitation, Long> {
    void deleteAllByInvitedEmailIgnoreCaseAndUsedAtIsNull(String invitedEmail);
    Optional<AdminInvitation> findByTokenHashAndUsedAtIsNull(String tokenHash);
    boolean existsByInvitedEmailIgnoreCaseAndUsedAtIsNull(String invitedEmail);
}
