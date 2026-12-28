package com.guimero.musicmatch.application.helpers.account;

import java.time.Duration;
import java.util.regex.Pattern;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;

import com.guimero.musicmatch.infrastructure.auth.AuthRateLimiter;
import com.guimero.musicmatch.domain.dtos.AdminInvitationAcceptRequest;
import com.guimero.musicmatch.domain.dtos.AdminInvitationRequest;
import com.guimero.musicmatch.domain.entities.AdminInvitation;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.entities.enums.UserRole;
import com.guimero.musicmatch.domain.repositories.AdminInvitationRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.MailSendException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;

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
        verify(invitationRepository).saveAndFlush(invitationCaptor.capture());
        AdminInvitation invitation = invitationCaptor.getValue();
        assertEquals("new-admin@example.com", invitation.getInvitedEmail());
        assertEquals(admin, invitation.getInvitedBy());
        assertNotNull(invitation.getTokenHash());
        assertNotNull(invitation.getExpiresAt());
        assertEquals(24, Duration.between(invitation.getCreatedAt(), invitation.getExpiresAt()).toHours());
        verify(invitationRepository).deleteAllByInvitedEmailIgnoreCaseAndUsedAtIsNull("new-admin@example.com");
        verify(mailSender).send(any(SimpleMailMessage.class));
        var order = inOrder(invitationRepository, mailSender);
        order.verify(invitationRepository).deleteAllByInvitedEmailIgnoreCaseAndUsedAtIsNull("new-admin@example.com");
        order.verify(invitationRepository).saveAndFlush(any(AdminInvitation.class));
        order.verify(mailSender).send(any(SimpleMailMessage.class));
        var mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        var raw = Pattern.compile("token=([^\\s]+)").matcher(mail.getValue().getText());
        assertEquals(true, raw.find());
        assertEquals(hash(raw.group(1)), invitation.getTokenHash());
    }

    @ParameterizedTest
    @ValueSource(strings = {"a@example.com\r\nBcc: b@example.com", "a@example.com,b@example.com", "a@example.com;b@example.com"})
    void rejectsHeaderOrRecipientInjectionBeforePersistenceAndTransport(String email) {
        assertThrows(IllegalArgumentException.class, () -> service.invite(new AdminInvitationRequest(email), "admin@example.com", "ip"));
        verify(invitationRepository, never()).saveAndFlush(any());
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        Mockito.verifyNoInteractions(userRepository);
    }

    @Test
    void inviteDoesNotSendTokenWhenPersistenceFlushFails() {
        User admin = User.builder().email("admin@example.com").role(UserRole.ADMIN).build();
        when(userRepository.findByEmailIgnoreCase(admin.getEmail())).thenReturn(Optional.of(admin));
        when(invitationRepository.saveAndFlush(any(AdminInvitation.class)))
                .thenThrow(new DataIntegrityViolationException("persistence unavailable"));

        assertThrows(DataIntegrityViolationException.class, () -> service.invite(
                new AdminInvitationRequest("new-admin@example.com"), admin.getEmail(), "ip-flush"));
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void inviteReportsTransportFailureWithoutExposingTransportDetails() {
        User admin = User.builder().email("admin@example.com").role(UserRole.ADMIN).build();
        when(userRepository.findByEmailIgnoreCase(admin.getEmail())).thenReturn(Optional.of(admin));
        doThrow(new MailSendException("private transport detail")).when(mailSender).send(any(SimpleMailMessage.class));

        var error = assertThrows(ResponseStatusException.class, () -> service.invite(
                new AdminInvitationRequest("new-admin@example.com"), admin.getEmail(), "ip-mail"));
        assertEquals(503, error.getStatusCode().value());
        assertEquals("No se pudo preparar el correo de invitación. Inténtalo nuevamente.", error.getReason());
        assertEquals(null, error.getCause());
    }

    @Test
    void inviteRejectsNonAdminIssuer() {
        User user = User.builder().email("user@example.com").role(UserRole.USER).active(true).build();
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));

        assertThrows(UserNotFoundException.class, () -> service.invite(
                new AdminInvitationRequest("new-admin@example.com"), "user@example.com", "ip-2"));

        verify(invitationRepository, never()).saveAndFlush(any());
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
