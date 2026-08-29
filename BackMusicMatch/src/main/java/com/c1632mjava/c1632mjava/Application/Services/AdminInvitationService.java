package com.c1632mjava.c1632mjava.Application.Services;

import com.c1632mjava.c1632mjava.Application.Validations.AuthRateLimiter;
import com.c1632mjava.c1632mjava.Domain.Dtos.AdminInvitationAcceptRequest;
import com.c1632mjava.c1632mjava.Domain.Dtos.AdminInvitationRequest;
import com.c1632mjava.c1632mjava.Domain.Entities.AdminInvitation;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.UserRole;
import com.c1632mjava.c1632mjava.Domain.Repositories.AdminInvitationRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserAlreadyExistsException;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserNotFoundException;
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
public class AdminInvitationService {
    private final AdminInvitationRepository invitationRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final AuthRateLimiter authRateLimiter;

    @Value("${spring.mail.username}")
    private String sender;

    @Value("${app.admin-invitation.url:http://localhost:4200/auth/admin-invitation}")
    private String invitationUrl;

    @Value("${app.admin-invitation.ttl-hours:24}")
    private long tokenTtlHours;

    @Transactional
    public void invite(AdminInvitationRequest request, String adminEmail, String clientKey) {
        authRateLimiter.check("admin-invite", clientKey);
        String email = normalize(request.email());
        User admin = userRepository.findByEmailIgnoreCase(adminEmail)
                .filter(user -> user.getRole() == UserRole.ADMIN)
                .orElseThrow(() -> new UserNotFoundException(adminEmail));
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new UserAlreadyExistsException(email);
        }

        invitationRepository.deleteAllByInvitedEmailIgnoreCaseAndUsedAtIsNull(email);
        String rawToken = UUID.randomUUID() + UUID.randomUUID().toString();
        AdminInvitation invitation = new AdminInvitation();
        invitation.setInvitedEmail(email);
        invitation.setTokenHash(hash(rawToken));
        invitation.setInvitedBy(admin);
        invitation.setCreatedAt(LocalDateTime.now());
        invitation.setExpiresAt(LocalDateTime.now().plusHours(tokenTtlHours));
        invitationRepository.save(invitation);

        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(sender);
        mail.setTo(email);
        mail.setSubject("Invitación administrativa de MusicMatch");
        mail.setText("""
                Hola:

                Recibiste una invitación para crear una cuenta administrativa de MusicMatch.

                Completa el registro desde este enlace:
                %s?token=%s

                El enlace vence en %d hora(s) y solo puede utilizarse una vez.
                Si no esperabas esta invitación, puedes ignorar este correo.
                """.formatted(invitationUrl, rawToken, tokenTtlHours));
        try {
            mailSender.send(mail);
        } catch (MailException exception) {
            log.error("No se pudo enviar la invitación ADMIN a {}", email, exception);
        }
    }

    @Transactional
    public void accept(AdminInvitationAcceptRequest request, String clientKey) {
        authRateLimiter.check("admin-invite", clientKey);
        AdminInvitation invitation = invitationRepository.findByTokenHashAndUsedAtIsNull(hash(request.token()))
                .orElseThrow(() -> new IllegalArgumentException("La invitación administrativa no es válida."));
        if (invitation.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("La invitación administrativa venció.");
        }
        if (userRepository.existsByEmailIgnoreCase(invitation.getInvitedEmail())) {
            throw new UserAlreadyExistsException(invitation.getInvitedEmail());
        }

        User admin = User.builder()
                .email(invitation.getInvitedEmail())
                .name(request.name().trim())
                .password(passwordEncoder.encode(request.password()))
                .role(UserRole.ADMIN)
                .active(true)
                .build();
        userRepository.save(admin);
        invitation.setUsedAt(LocalDateTime.now());
        invitationRepository.save(invitation);
    }

    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("No se pudo preparar la invitación administrativa.", exception);
        }
    }
}
