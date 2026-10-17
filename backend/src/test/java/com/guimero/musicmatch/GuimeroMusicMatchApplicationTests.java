package com.guimero.musicmatch;

import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.application.validations.JwtService;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.entities.enums.UserRole;
import com.guimero.musicmatch.domain.services.MatchAlgorithmService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:stack-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "spring.jpa.properties.hibernate.format_sql=false",
        "SPOTIFY_CLIENT_ID=stack-test-client",
        "SPOTIFY_CLIENT_SECRET=stack-test-secret",
        "JWT_SECRET=c3RhY2stdGVzdC1qd3Qta2V5LWF0LWxlYXN0LXRoaXJ0eS10d28tYnl0ZXM=",
        "MAIL_USERNAME=stack-test",
        "MAIL_PASSWORD=stack-test",
        "spring.mail.host=127.0.0.1",
        "spring.mail.port=1",
        "logging.level.org.hibernate.SQL=WARN",
        "logging.level.org.springframework.security=WARN",
        "logging.level.org.springframework.security.oauth2=WARN",
        "logging.level.org.springframework.web=WARN"
})
class GuimeroMusicMatchApplicationTests {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private MatchAlgorithmService matchAlgorithmService;

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    void contextLoads() {
        assertFalse(userRepository.existsById(-1L));
    }

    @Test
    void openApiUsesMusicMatchBrandingAndKeepsTheBearerContract() throws Exception {
        var response = httpClient.send(HttpRequest.newBuilder(uri("/v3/api-docs")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response.body());
        var document = objectMapper.readTree(response.body());
        assertEquals("MusicMatch API", document.get("info").get("title").asString());
        assertEquals("MusicMatch backend API for profiles, matches, and chat.",
                document.get("info").get("description").asString());
        var bearer = document.get("components").get("securitySchemes").get("bearerAuth");
        assertEquals("http", bearer.get("type").asString());
        assertEquals("bearer", bearer.get("scheme").asString());
        assertEquals("JWT", bearer.get("bearerFormat").asString());
    }

    @Test
    void unauthorizedResponseKeepsTheJsonErrorContract() throws Exception {
        var response = httpClient.send(HttpRequest.newBuilder(uri("/users/id/1")).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(401, response.statusCode());
        var error = objectMapper.readTree(response.body());
        assertEquals(401, error.get("status").asInt());
        assertEquals("/users/id/1", error.get("path").asString());
        assertTrue(error.get("timestamp").isString());
    }

    @Test
    void registrationLoginAndProfileUseJpaMapStructAndJsonOnTheSupportedStack() throws Exception {
        var registration = post("/users/register", """
                {"name":"Stack Test","password":"stack-test-password","email":"stack-test@example.com",
                 "birthdate":"2000-01-02","photo":"https://example.com/avatar.png","gender":"OTRX",
                 "pronouns":"they/them","description":"Compatible stack integration test"}
                """);
        assertEquals(201, registration.statusCode(), registration.body());
        var registered = objectMapper.readTree(registration.body());
        assertEquals(1, registered.size());
        long userId = registered.get("userId").asLong();
        assertTrue(registration.headers().allValues("Set-Cookie").isEmpty());
        assertEquals("USER", userRepository.findById(userId).orElseThrow().getRole().name());

        var login = post("/users/login", """
                {"email":"stack-test@example.com","password":"stack-test-password"}
                """);
        assertEquals(200, login.statusCode(), login.body());
        var session = objectMapper.readTree(login.body());
        assertEquals("USER", session.get("role").asString());
        assertEquals(userId, session.get("userId").asLong());
        assertFalse(session.get("access").asString().isBlank());
        assertFalse(session.get("refresh").asString().isBlank());

        var profile = httpClient.send(HttpRequest.newBuilder(uri("/users/id/" + userId))
                        .header("Authorization", "Bearer " + session.get("access").asString()).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, profile.statusCode(), profile.body());
        var user = objectMapper.readTree(profile.body());
        assertEquals("Stack Test", user.get("name").asString());
        assertEquals("2000-01-02", user.get("birthdate").asString());
        assertFalse(user.get("spotifyLinked").asBoolean());
        assertFalse(user.has("password"));
    }

    @Test
    void matchingRejectsOwnerWithoutSpotifyThroughTheSpringSecurityProxy() throws Exception {
        User owner = matchingUser(UserRole.USER, null);
        assertEquals(403, generateMatches(owner, owner.getUserId()).statusCode());
        verifyNoInteractions(matchAlgorithmService);
    }

    @Test
    void matchingRejectsOwnerWithBlankSpotifyThroughTheSpringSecurityProxy() throws Exception {
        User owner = matchingUser(UserRole.USER, "   ");
        assertEquals(403, generateMatches(owner, owner.getUserId()).statusCode());
        verifyNoInteractions(matchAlgorithmService);
    }

    @Test
    void matchingRejectsLinkedAdminOwnerThroughTheSpringSecurityProxy() throws Exception {
        User owner = matchingUser(UserRole.ADMIN, "admin-" + UUID.randomUUID());
        assertEquals(403, generateMatches(owner, owner.getUserId()).statusCode());
        verifyNoInteractions(matchAlgorithmService);
    }

    @Test
    void matchingRejectsAnotherLinkedUserThroughTheSpringSecurityProxy() throws Exception {
        User caller = matchingUser(UserRole.USER, "caller-" + UUID.randomUUID());
        User owner = matchingUser(UserRole.USER, "owner-" + UUID.randomUUID());
        assertEquals(403, generateMatches(caller, owner.getUserId()).statusCode());
        verifyNoInteractions(matchAlgorithmService);
    }

    @Test
    void matchingAllowsLinkedUserOwnerThroughTheSpringSecurityProxy() throws Exception {
        User owner = matchingUser(UserRole.USER, "linked-" + UUID.randomUUID());
        when(matchAlgorithmService.generateAlgorithm(owner.getUserId())).thenReturn(List.of());
        var response = generateMatches(owner, owner.getUserId());
        assertEquals(200, response.statusCode(), response.body());
        assertEquals("[]", response.body());
        verify(matchAlgorithmService).generateAlgorithm(owner.getUserId());
    }

    private User matchingUser(UserRole role, String spotifyId) {
        return userRepository.save(User.builder().name("Matching security test")
                .email(UUID.randomUUID() + "@example.com").role(role).spotifyId(spotifyId).build());
    }

    private HttpResponse<String> generateMatches(User caller, Long targetUserId) throws Exception {
        return httpClient.send(HttpRequest.newBuilder(uri("/generatematches/" + targetUserId))
                        .header("Authorization", "Bearer " + jwtService.getToken(caller))
                        .POST(HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        return httpClient.send(HttpRequest.newBuilder(uri(path)).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }
}
