package com.c1632mjava.c1632mjava.Application.Services;

import com.c1632mjava.c1632mjava.Application.Validations.AuthRateLimiter;
import com.c1632mjava.c1632mjava.Application.Validations.AuthService;
import com.c1632mjava.c1632mjava.Domain.Dtos.PasswordResetConfirmRequest;
import com.c1632mjava.c1632mjava.Domain.Dtos.PasswordResetRequest;
import com.c1632mjava.c1632mjava.Domain.Entities.PasswordResetToken;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Repositories.PasswordResetTokenRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordRecoveryService {
    private final PasswordResetTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final AuthRateLimiter authRateLimiter;
    private final AuthService authService;

    @Value("${spring.mail.username}")
    private String sender;

    @Value("${app.password-reset.url:http://localhost:4200/auth/reset-password}")
    private String resetUrl;

    @Value("${app.password-reset.ttl-hours:1}")
    private long tokenTtlHours;

    @Transactional
    public void request(PasswordResetRequest request, String clientKey) {
        authRateLimiter.check("password-reset", clientKey);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        userRepository.findByEmailIgnoreCase(email)
                .filter(User::isActive)
                .ifPresent(this::issue);
    }

    @Transactional
    public void reset(PasswordResetConfirmRequest request, String clientKey) {
        authRateLimiter.check("password-reset", clientKey);
        PasswordResetToken token = tokenRepository.findByTokenHashAndUsedAtIsNull(hash(request.token()))
                .orElseThrow(() -> new IllegalArgumentException("El enlace de recuperación no es válido."));
        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("El enlace de recuperación venció.");
        }

        User user = token.getUser();
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        token.setUsedAt(LocalDateTime.now());
        tokenRepository.save(token);
        authService.invalidateRefreshTokens(user.getUserId());
    }

    private void issue(User user) {
        tokenRepository.deleteAllByUserAndUsedAtIsNull(user);
        String rawToken = UUID.randomUUID() + UUID.randomUUID().toString();
        PasswordResetToken token = new PasswordResetToken();
        token.setTokenHash(hash(rawToken));
        token.setUser(user);
        token.setCreatedAt(LocalDateTime.now());
        token.setExpiresAt(LocalDateTime.now().plusHours(tokenTtlHours));
        tokenRepository.save(token);

        SimpleMailMessage email = new SimpleMailMessage();
        email.setFrom(sender);
        email.setTo(user.getEmail());
        email.setSubject("Recuperación de contraseña de MusicMatch");
        email.setText("""
                Hola %s:

                Recibimos una solicitud para cambiar la contraseña de tu cuenta de MusicMatch.

                Usa este enlace para elegir una nueva contraseña:
                %s?token=%s

                El enlace vence en %d hora(s) y solo puede utilizarse una vez.
                Si no fuiste tú, puedes ignorar este correo.
                """.formatted(user.getName() == null ? "" : user.getName(), resetUrl, rawToken, tokenTtlHours));
        try {
            mailSender.send(email);
        } catch (MailException exception) {
            log.error("No se pudo enviar el correo de recuperación para el usuario {}", user.getUserId(), exception);
        }
    }

    private String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("No se pudo preparar el token de recuperación.", exception);
        }
    }
}
