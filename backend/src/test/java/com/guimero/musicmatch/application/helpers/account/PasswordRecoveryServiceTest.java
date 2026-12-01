package com.guimero.musicmatch.application.helpers.account;

import java.time.Duration;
import java.util.regex.Pattern;

import com.guimero.musicmatch.infrastructure.auth.AuthRateLimiter;
import com.guimero.musicmatch.infrastructure.auth.AuthService;
import com.guimero.musicmatch.domain.dtos.PasswordResetConfirmRequest;
import com.guimero.musicmatch.domain.dtos.PasswordResetRequest;
import com.guimero.musicmatch.domain.entities.PasswordResetToken;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.PasswordResetTokenRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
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
class PasswordRecoveryServiceTest {
    @Mock PasswordResetTokenRepository tokenRepository;
    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JavaMailSender mailSender;
    @Mock AuthRateLimiter authRateLimiter;
    @Mock AuthService authService;
    @InjectMocks PasswordRecoveryService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "sender", "no-reply@example.com");
        ReflectionTestUtils.setField(service, "resetUrl", "http://frontend/reset");
        ReflectionTestUtils.setField(service, "tokenTtlHours", 1L);
    }

    @Test
    void requestIssuesHashedTokenAndEmailForActiveUser() {
        User user = User.builder().userId(5L).email("person@example.com").name("Person").active(true).build();
        when(userRepository.findByEmailIgnoreCase("person@example.com")).thenReturn(Optional.of(user));

        service.request(new PasswordResetRequest(" PERSON@EXAMPLE.COM "), "ip-1");

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        PasswordResetToken token = tokenCaptor.getValue();
        String mailText = mailCaptor.getValue().getText();
        assertEquals(user, token.getUser());
        assertNotNull(token.getTokenHash());
        assertNotNull(token.getExpiresAt());
        assertEquals("person@example.com", mailCaptor.getValue().getTo()[0]);
        assertEquals(false, mailText.contains(token.getTokenHash()));
        var raw = Pattern.compile("token=([^\\s]+)").matcher(mailText);
        assertEquals(true, raw.find());
        assertEquals(hash(raw.group(1)), token.getTokenHash());
        assertEquals(1, Duration.between(token.getCreatedAt(), token.getExpiresAt()).toHours());
        verify(tokenRepository).deleteAllByUserAndUsedAtIsNull(user);
    }

    @Test
    void storedRecipientCannotInjectHeadersAndNameRemainsBodyText() {
        User invalid = User.builder().email("a@example.com\r\nBcc: b@example.com").active(true).build();
        when(userRepository.findByEmailIgnoreCase("lookup@example.com")).thenReturn(Optional.of(invalid));
        assertThrows(IllegalArgumentException.class, () -> service.request(new PasswordResetRequest("lookup@example.com"), "ip"));
        verify(tokenRepository, never()).save(any());
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        invalid.setEmail("a@example.com"); invalid.setName("Ana\r\nBcc: body-only@example.com");
        service.request(new PasswordResetRequest("lookup@example.com"), "ip");
        var mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        assertEquals(1, mail.getValue().getTo().length);
        assertEquals(null, mail.getValue().getBcc());
        assertEquals(true, mail.getValue().getText().contains(invalid.getName()));
    }

    @Test
    void requestDoesNotRevealUnknownOrInactiveAccounts() {
        User inactiveUser = User.builder().email("inactive@example.com").active(false).build();
        when(userRepository.findByEmailIgnoreCase("unknown@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("inactive@example.com")).thenReturn(Optional.of(inactiveUser));

        service.request(new PasswordResetRequest("unknown@example.com"), "ip-2");
        service.request(new PasswordResetRequest("inactive@example.com"), "ip-2");

        verify(tokenRepository, never()).save(any());
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void resetChangesPasswordConsumesTokenAndInvalidatesRefreshTokens() {
        User user = User.builder().userId(5L).email("person@example.com").active(true).build();
        PasswordResetToken token = token("raw-token", user, LocalDateTime.now().plusMinutes(10));
        when(tokenRepository.findByTokenHashAndUsedAtIsNull(hash("raw-token"))).thenReturn(Optional.of(token));
        when(passwordEncoder.encode("new-password")).thenReturn("new-hash");

        service.reset(new PasswordResetConfirmRequest("raw-token", "new-password"), "ip-3");

        assertEquals("new-hash", user.getPassword());
        assertNotNull(token.getUsedAt());
        verify(userRepository).save(user);
        verify(tokenRepository).save(token);
        verify(authService).invalidateRefreshTokens(5L);
    }

    @Test
    void resetRejectsExpiredTokenBeforeChangingPassword() {
        User user = User.builder().userId(5L).email("person@example.com").active(true).build();
        PasswordResetToken token = token("raw-token", user, LocalDateTime.now().minusMinutes(1));
        when(tokenRepository.findByTokenHashAndUsedAtIsNull(hash("raw-token"))).thenReturn(Optional.of(token));

        assertThrows(IllegalArgumentException.class,
                () -> service.reset(new PasswordResetConfirmRequest("raw-token", "new-password"), "ip-4"));

        verify(userRepository, never()).save(any());
        verify(authService, never()).invalidateRefreshTokens(any());
    }

    private PasswordResetToken token(String rawToken, User user, LocalDateTime expiresAt) {
        PasswordResetToken token = new PasswordResetToken();
        token.setTokenHash(hash(rawToken));
        token.setUser(user);
        token.setCreatedAt(LocalDateTime.now());
        token.setExpiresAt(expiresAt);
        return token;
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
