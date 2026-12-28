package com.guimero.musicmatch;

import java.time.Duration;
import java.util.Locale;
import java.util.stream.IntStream;
import org.mockito.ArgumentCaptor;

import com.guimero.musicmatch.infrastructure.auth.JwtService;
import com.guimero.musicmatch.domain.entities.AdminInvitation;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.entities.enums.UserRole;
import com.guimero.musicmatch.domain.repositories.AdminInvitationRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:admin-invitations;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
        "SPOTIFY_CLIENT_ID=invitation-test", "SPOTIFY_CLIENT_SECRET=invitation-test",
        "JWT_SECRET=aW52aXRhdGlvbi10ZXN0LWtleS1hdC1sZWFzdC10aGlydHktdHdvLWJ5dGVz",
        "MAIL_USERNAME=invitation-test", "MAIL_PASSWORD=invitation-test",
        "app.admin-invitation.url=http://frontend.test/auth/admin-invitation",
        "app.auth.rate-limit.admin-invitation-per-hour=1000",
        "logging.level.org.hibernate.SQL=OFF", "logging.level.org.springframework.security=WARN",
        "logging.level.org.springframework.web=WARN"
})
class AdminInvitationIntegrationTest {
    @Autowired UserRepository users;
    @Autowired AdminInvitationRepository invitations;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtService jwt;
    @Autowired ObjectMapper json;
    @MockitoBean JavaMailSender mail;
    @LocalServerPort int port;
    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void failedNewInvitationReturnsSanitizedErrorAndRollsBackFlushedRow() throws Exception {
        User issuer = issuer();
        String email = uniqueEmail();
        doThrow(new MailSendException("private transport detail")).when(mail).send(any(SimpleMailMessage.class));
        var response = invite(issuer, email);
        assertEquals(503, response.statusCode());
        var error = json.readTree(response.body());
        assertEquals(503, error.get("status").asInt());
        assertTrue(error.get("path").isNull());
        assertFalse(response.body().contains(email));
        assertFalse(response.body().contains("private transport detail"));
        assertFalse(invitations.existsByInvitedEmailIgnoreCaseAndUsedAtIsNull(email));
    }

    @Test
    void failedReinvitationRestoresPreviousTokenAndDates() throws Exception {
        User issuer = issuer();
        String email = uniqueEmail();
        String token = UUID.randomUUID().toString();
        AdminInvitation previous = invitation(issuer, email, token);
        doThrow(new MailSendException("transport unavailable")).when(mail).send(any(SimpleMailMessage.class));
        assertEquals(503, invite(issuer, email).statusCode());
        var restored = invitations.findById(previous.getAdminInvitationId()).orElseThrow();
        assertEquals(previous.getTokenHash(), restored.getTokenHash());
        assertEquals(previous.getExpiresAt(), restored.getExpiresAt());
        assertNull(restored.getUsedAt());
        assertEquals(204, accept(token).statusCode());
    }

    @Test
    void successfulReinvitationInvalidatesOldTokenAndAcceptanceCreatesOnlyAdmin() throws Exception {
        User issuer = issuer();
        String email = uniqueEmail();
        String old = UUID.randomUUID().toString();
        invitation(issuer, email, old);
        var captured = ArgumentCaptor.forClass(SimpleMailMessage.class);
        assertEquals(202, invite(issuer, email.toUpperCase(Locale.ROOT)).statusCode());
        verify(mail).send(captured.capture());
        String body = captured.getValue().getText();
        assertNotNull(body);
        assertTrue(body.contains("http://frontend.test/auth/admin-invitation?token="));
        String token = body.split("\\?token=")[1].split("\\s")[0];
        var stored = invitations.findAll().stream().filter(i -> i.getInvitedEmail().equals(email)).findFirst().orElseThrow();
        assertEquals(hash(token), stored.getTokenHash());
        assertNotEquals(token, stored.getTokenHash());
        assertEquals(24, Duration.between(stored.getCreatedAt(), stored.getExpiresAt()).toHours());
        assertEquals(400, accept(old).statusCode());
        var response = accept(token);
        assertEquals(204, response.statusCode());
        assertTrue(response.body().isEmpty());
        assertTrue(response.headers().allValues("Set-Cookie").isEmpty());
        assertEquals(400, accept(token).statusCode());
        var created = users.findByEmailIgnoreCase(email).orElseThrow();
        assertEquals(UserRole.ADMIN, created.getRole());
        assertEquals("Invitation Test", created.getName());
        assertTrue(encoder.matches("test-password", created.getPassword()));
        assertNull(created.getSpotifyId());
        assertTrue(created.getArtists().isEmpty());
        assertTrue(created.getGenres().isEmpty());
        assertNotNull(invitations.findById(stored.getAdminInvitationId()).orElseThrow().getUsedAt());
    }

    @Test
    void concurrentAcceptancesHaveOneWinnerAndControlledRejection() throws Exception {
        User issuer = issuer();
        String email = uniqueEmail();
        String token = UUID.randomUUID().toString();
        var invitation = invitation(issuer, email, token);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var calls = IntStream.range(0, 2).mapToObj(i -> executor.submit(() -> {
                ready.countDown();
                assertTrue(start.await(10, TimeUnit.SECONDS));
                return accept(token).statusCode();
            })).toList();
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            var statuses = List.of(calls.get(0).get(20, TimeUnit.SECONDS), calls.get(1).get(20, TimeUnit.SECONDS));
            assertEquals(List.of(204, 400), statuses.stream().sorted().toList());
        }
        assertEquals(1, users.findAll().stream().filter(u -> email.equals(u.getEmail())).count());
        assertNotNull(invitations.findById(invitation.getAdminInvitationId()).orElseThrow().getUsedAt());
    }

    @Test
    void rejectsInvalidExpiredExistingEmailAndInvalidFieldsWithoutConsuming() throws Exception {
        User issuer = issuer();
        assertEquals(409, invite(issuer, issuer.getEmail()).statusCode());
        assertEquals(400, accept(UUID.randomUUID().toString()).statusCode());
        String token = UUID.randomUUID().toString();
        var invitation = invitation(issuer, uniqueEmail(), token);
        assertEquals(400, post("/admin/invitations/accept", Map.of("token", token, "name", " ", "password", "short"), null).statusCode());
        invitation.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        invitations.saveAndFlush(invitation);
        assertEquals(400, accept(token).statusCode());
        assertNull(invitations.findById(invitation.getAdminInvitationId()).orElseThrow().getUsedAt());
        assertFalse(users.existsByEmailIgnoreCase(invitation.getInvitedEmail()));
    }

    private User issuer() {
        return users.saveAndFlush(User.builder().email(uniqueEmail()).role(UserRole.ADMIN).active(true).build());
    }

    private String uniqueEmail() { return UUID.randomUUID() + "@example.test"; }

    private AdminInvitation invitation(User issuer, String email, String token) throws Exception {
        AdminInvitation invitation = new AdminInvitation();
        invitation.setInvitedBy(issuer);
        invitation.setInvitedEmail(email);
        invitation.setTokenHash(hash(token));
        invitation.setCreatedAt(LocalDateTime.now().withNano(0));
        invitation.setExpiresAt(LocalDateTime.now().plusHours(24).withNano(0));
        return invitations.saveAndFlush(invitation);
    }

    private HttpResponse<String> invite(User issuer, String email) throws Exception {
        return post("/admin/invitations", Map.of("email", email), jwt.getToken(issuer));
    }

    private HttpResponse<String> accept(String token) throws Exception {
        return post("/admin/invitations/accept", Map.of("token", token, "name", " Invitation Test ", "password", "test-password"), null);
    }

    private HttpResponse<String> post(String path, Object body, String bearer) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json");
        if (bearer != null) request.header("Authorization", "Bearer " + bearer);
        return client.send(request.POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build(), HttpResponse.BodyHandlers.ofString());
    }

    private String hash(String token) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    }
}
