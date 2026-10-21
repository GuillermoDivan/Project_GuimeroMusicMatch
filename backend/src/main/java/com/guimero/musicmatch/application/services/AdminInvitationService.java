package com.guimero.musicmatch.application.services;

import com.guimero.musicmatch.application.validations.AuthRateLimiter;
import com.guimero.musicmatch.domain.dtos.AdminInvitationAcceptRequest;
import com.guimero.musicmatch.domain.dtos.AdminInvitationRequest;
import com.guimero.musicmatch.domain.entities.AdminInvitation;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.entities.enums.UserRole;
import com.guimero.musicmatch.domain.repositories.AdminInvitationRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.infrastructure.errors.UserAlreadyExistsException;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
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
        // Detect persistence failures before handing the token to the mail transport.
        invitationRepository.saveAndFlush(invitation);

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
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo preparar el correo de invitación. Inténtalo nuevamente.");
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
