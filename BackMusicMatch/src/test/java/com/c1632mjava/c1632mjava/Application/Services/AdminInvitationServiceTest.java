package com.c1632mjava.c1632mjava.Application.Services;

import com.c1632mjava.c1632mjava.Application.Validations.AuthRateLimiter;
import com.c1632mjava.c1632mjava.Domain.Dtos.AdminInvitationAcceptRequest;
import com.c1632mjava.c1632mjava.Domain.Dtos.AdminInvitationRequest;
import com.c1632mjava.c1632mjava.Domain.Entities.AdminInvitation;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.UserRole;
import com.c1632mjava.c1632mjava.Domain.Repositories.AdminInvitationRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminInvitationServiceTest {
    @Mock AdminInvitationRepository invitationRepository;
    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JavaMailSender mailSender;
    @Mock AuthRateLimiter authRateLimiter;
    @InjectMocks AdminInvitationService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "sender", "no-reply@example.com");
        ReflectionTestUtils.setField(service, "invitationUrl", "http://frontend/admin-invitation");
        ReflectionTestUtils.setField(service, "tokenTtlHours", 24L);
    }

    @Test
    void inviteNormalizesEmailAndStoresSingleUseInvitation() {
        User admin = User.builder().userId(1L).email("admin@example.com").role(UserRole.ADMIN).active(true).build();
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(admin));
        when(userRepository.existsByEmailIgnoreCase("new-admin@example.com")).thenReturn(false);

        service.invite(new AdminInvitationRequest(" NEW-ADMIN@Example.COM "), "admin@example.com", "ip-1");

        ArgumentCaptor<AdminInvitation> invitationCaptor = ArgumentCaptor.forClass(AdminInvitation.class);
        verify(invitationRepository).save(invitationCaptor.capture());
        AdminInvitation invitation = invitationCaptor.getValue();
        assertEquals("new-admin@example.com", invitation.getInvitedEmail());
        assertEquals(admin, invitation.getInvitedBy());
        assertNotNull(invitation.getTokenHash());
        assertNotNull(invitation.getExpiresAt());
        verify(invitationRepository).deleteAllByInvitedEmailIgnoreCaseAndUsedAtIsNull("new-admin@example.com");
        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void inviteRejectsNonAdminIssuer() {
        User user = User.builder().email("user@example.com").role(UserRole.USER).active(true).build();
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));

        assertThrows(UserNotFoundException.class, () -> service.invite(
                new AdminInvitationRequest("new-admin@example.com"), "user@example.com", "ip-2"));

        verify(invitationRepository, never()).save(any());
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void acceptCreatesActiveAdminAndConsumesInvitation() {
        AdminInvitation invitation = invitation("invite-token", "new-admin@example.com", LocalDateTime.now().plusHours(1));
        when(invitationRepository.findByTokenHashAndUsedAtIsNull(hash("invite-token")))
                .thenReturn(Optional.of(invitation));
        when(userRepository.existsByEmailIgnoreCase("new-admin@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password")).thenReturn("encoded-password");

        service.accept(new AdminInvitationAcceptRequest("invite-token", " Admin Name ", "password"), "ip-3");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User created = userCaptor.getValue();
        assertEquals("new-admin@example.com", created.getEmail());
        assertEquals("Admin Name", created.getName());
        assertEquals(UserRole.ADMIN, created.getRole());
        assertEquals(true, created.isActive());
        assertEquals("encoded-password", created.getPassword());
        assertNotNull(invitation.getUsedAt());
        verify(invitationRepository).save(invitation);
    }

    @Test
    void acceptRejectsExpiredInvitation() {
        AdminInvitation invitation = invitation("invite-token", "new-admin@example.com", LocalDateTime.now().minusMinutes(1));
        when(invitationRepository.findByTokenHashAndUsedAtIsNull(hash("invite-token")))
                .thenReturn(Optional.of(invitation));

        assertThrows(IllegalArgumentException.class, () -> service.accept(
                new AdminInvitationAcceptRequest("invite-token", "Admin Name", "password"), "ip-4"));

        verify(userRepository, never()).save(any());
        verify(invitationRepository, never()).save(any());
    }

    private AdminInvitation invitation(String rawToken, String email, LocalDateTime expiresAt) {
        AdminInvitation invitation = new AdminInvitation();
        invitation.setInvitedEmail(email);
        invitation.setTokenHash(hash(rawToken));
        invitation.setCreatedAt(LocalDateTime.now());
        invitation.setExpiresAt(expiresAt);
        return invitation;
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }
    }
}
