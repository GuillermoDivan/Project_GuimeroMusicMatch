package com.guimero.musicmatch.application.helpers.account;

import java.time.Duration;
import java.util.regex.Pattern;

import com.guimero.musicmatch.domain.entities.AccountReactivationToken;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.AccountReactivationTokenRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.UserAccountService;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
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
class AccountReactivationServiceTest {
    @Mock AccountReactivationTokenRepository tokenRepository;
    @Mock UserRepository userRepository;
    @Mock UserAccountService userAccountService;
    @Mock JavaMailSender mailSender;
    @InjectMocks AccountReactivationService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "sender", "no-reply@example.com");
        ReflectionTestUtils.setField(service, "reactivationUrl", "http://backend/reactivate");
        ReflectionTestUtils.setField(service, "tokenTtlHours", 24L);
    }

    @Test
    void issueStoresHashedTokenAndSendsReactivationLink() {
        User user = user(5L, "person@example.com", false);

        service.issue(user);

        ArgumentCaptor<AccountReactivationToken> tokenCaptor = ArgumentCaptor.forClass(AccountReactivationToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        AccountReactivationToken token = tokenCaptor.getValue();
        assertEquals(user, token.getUser());
        assertNotNull(token.getTokenHash());
        assertNotNull(token.getExpiresAt());
        verify(tokenRepository).deleteAllByUserAndUsedAtIsNull(user);
        var mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        var raw = Pattern.compile("token=([^\\s]+)").matcher(mail.getValue().getText());
        assertEquals(true, raw.find());
        assertEquals(hash(raw.group(1)), token.getTokenHash());
        assertEquals(24, Duration.between(token.getCreatedAt(), token.getExpiresAt()).toHours());
    }

    @Test
    void rejectsStoredRecipientListBeforeTokenOrMail() {
        assertThrows(IllegalArgumentException.class, () -> service.issue(user(5L, "a@example.com,b@example.com", false)));
        verify(tokenRepository, never()).save(any());
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void issueByIdRejectsMissingUser() {
        when(userRepository.findById(5L)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> service.issue(5L));

        verify(tokenRepository, never()).save(any());
    }

    @Test
    void reactivateTogglesInactiveUserAndConsumesToken() {
        User user = user(5L, "person@example.com", false);
        AccountReactivationToken token = token("raw-token", user, LocalDateTime.now().plusMinutes(10));
        when(tokenRepository.findByTokenHashAndUsedAtIsNull(hash("raw-token"))).thenReturn(Optional.of(token));
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));

        service.reactivate("raw-token");

        verify(userAccountService).toggleUser(5L);
        verify(tokenRepository).save(token);
        assertNotNull(token.getUsedAt());
    }

    @Test
    void reactivateDoesNotToggleAlreadyActiveUser() {
        User user = user(5L, "person@example.com", true);
        AccountReactivationToken token = token("raw-token", user, LocalDateTime.now().plusMinutes(10));
        when(tokenRepository.findByTokenHashAndUsedAtIsNull(hash("raw-token"))).thenReturn(Optional.of(token));
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));

        service.reactivate("raw-token");

        verify(userAccountService, never()).toggleUser(any());
        verify(tokenRepository).save(token);
    }

    @Test
    void reactivateRejectsExpiredToken() {
        User user = user(5L, "person@example.com", false);
        AccountReactivationToken token = token("raw-token", user, LocalDateTime.now().minusMinutes(1));
        when(tokenRepository.findByTokenHashAndUsedAtIsNull(hash("raw-token"))).thenReturn(Optional.of(token));

        assertThrows(IllegalArgumentException.class, () -> service.reactivate("raw-token"));

        verify(userRepository, never()).findById(any());
        verify(tokenRepository, never()).save(any());
    }

    private User user(Long id, String email, boolean active) {
        return User.builder().userId(id).email(email).name("Person").active(active).build();
    }

    private AccountReactivationToken token(String rawToken, User user, LocalDateTime expiresAt) {
        AccountReactivationToken token = new AccountReactivationToken();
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
