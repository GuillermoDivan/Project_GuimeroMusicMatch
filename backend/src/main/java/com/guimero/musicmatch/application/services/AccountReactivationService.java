package com.guimero.musicmatch.application.services;

import com.guimero.musicmatch.domain.entities.AccountReactivationToken;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.AccountReactivationTokenRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.UserAccountService;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AccountReactivationService {
    private final AccountReactivationTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final UserAccountService userAccountService;
    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String sender;

    @Value("${app.reactivation.url:http://localhost:8080/users/reactivate}")
    private String reactivationUrl;

    @Value("${app.reactivation.ttl-hours:24}")
    private long tokenTtlHours;

    @Transactional
    public void issue(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
        issue(user);
    }

    @Transactional
    public void issue(User user) {
        tokenRepository.deleteAllByUserAndUsedAtIsNull(user);

        String rawToken = UUID.randomUUID().toString() + UUID.randomUUID();
        AccountReactivationToken token = new AccountReactivationToken();
        token.setTokenHash(hash(rawToken));
        token.setUser(user);
        token.setCreatedAt(LocalDateTime.now());
        token.setExpiresAt(LocalDateTime.now().plusHours(tokenTtlHours));
        tokenRepository.save(token);

        SimpleMailMessage email = new SimpleMailMessage();
        email.setFrom(sender);
        email.setTo(user.getEmail());
        email.setSubject("Solicitud de reactivación de tu cuenta de MusicMatch");
        email.setText(buildBody(user, reactivationUrl + "?token=" + rawToken));
        try {
            mailSender.send(email);
        } catch (MailException exception) {
            log.error("No se pudo enviar el correo de reactivación para el usuario {}", user.getUserId(), exception);
        }
    }

    @Transactional
    public void reactivate(String rawToken) {
        AccountReactivationToken token = tokenRepository.findByTokenHashAndUsedAtIsNull(hash(rawToken))
                .orElseThrow(() -> new IllegalArgumentException("El enlace de reactivación no es válido."));
        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("El enlace de reactivación venció.");
        }

        User user = userRepository.findById(token.getUser().getUserId())
                .orElseThrow(() -> new UserNotFoundException(token.getUser().getUserId()));
        if (!user.isActive()) {
            userAccountService.toggleUser(user.getUserId());
        }
        token.setUsedAt(LocalDateTime.now());
        tokenRepository.save(token);
    }

    private String buildBody(User user, String link) {
        return """
                Hola %s:

                Se solicitó la reactivación de tu cuenta de MusicMatch (%s).

                Si no fuiste tú, desestima este correo y no abras el enlace.
                Si quieres reactivar tu cuenta, haz clic aquí:
                %s

                El enlace vence en %d horas y solo puede utilizarse una vez.
                """.formatted(user.getName() == null ? "" : user.getName(), user.getEmail(), link, tokenTtlHours);
    }

    private String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("No se pudo preparar el token de reactivación.", exception);
        }
    }
}
