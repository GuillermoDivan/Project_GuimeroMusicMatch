package com.guimero.musicmatch;

import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.params.provider.ValueSource;

import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.repositories.MatchRepository;
import com.guimero.musicmatch.domain.entities.Match;
import com.guimero.musicmatch.infrastructure.auth.JwtService;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.entities.enums.UserRole;
import com.guimero.musicmatch.domain.services.MatchAlgorithmService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.crypto.password.PasswordEncoder;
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
    private MatchRepository matchRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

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
    void queryMetacharactersRemainLiteralJpaValues() {
        String value = "literal' OR '1'='1 -- " + UUID.randomUUID();
        User stored = userRepository.saveAndFlush(User.builder().email(value).role(UserRole.USER).active(true).build());
        long count = userRepository.count();
        assertEquals(stored.getUserId(), userRepository.findByEmail(value).orElseThrow().getUserId());
        assertEquals(stored.getUserId(), userRepository.findByEmailIgnoreCase(value.toUpperCase(Locale.ROOT))
                .orElseThrow().getUserId());
        assertTrue(userRepository.findByEmail("' OR 1=1 --").isEmpty());
        assertFalse(userRepository.existsByEmailIgnoreCase("' OR 1=1 --"));
        assertEquals(count, userRepository.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {"1%27%20OR%201=1--", "9223372036854775808", "1;DROP", "not-a-number"})
    void malformedResourceIdsCannotReachRepositoryOrExpandAccess(String id) throws Exception {
        User actor = matchingUser(UserRole.USER, "input-" + UUID.randomUUID());
        long count = userRepository.count();
        var response = httpClient.send(HttpRequest.newBuilder(uri("/users/id/" + id))
                .header("Authorization", "Bearer " + jwtService.getToken(actor)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, response.statusCode());
        assertEquals(count, userRepository.count());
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
        assertTrue(error.get("path").isNull());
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

    @ParameterizedTest(name = "HTTP login and refresh retain persisted {0} role")
    @CsvSource({"ADMIN", "USER"})
    void loginRefreshAndAuthorizationUseThePersistedRoleOverHttp(UserRole role) throws Exception {
        User account = matchingUser(role, UUID.randomUUID().toString());
        account.setActive(true);
        account.setPassword(passwordEncoder.encode("qa-role-test-password"));
        account = userRepository.saveAndFlush(account);

        var login = post("/users/login", objectMapper.writeValueAsString(Map.of(
                "email", account.getEmail(), "password", "qa-role-test-password")));
        assertEquals(200, login.statusCode());
        var session = objectMapper.readTree(login.body());
        assertEquals(role.name(), session.get("role").asString());
        assertEquals(account.getUserId().longValue(), session.get("userId").asLong());
        String refreshToken = session.get("refresh").asString();
        var loginClaims = jwtService.extractRefreshClaims(refreshToken);
        assertEquals(role.name(), loginClaims.get("role", String.class));
        assertEquals(account.getUserId(), loginClaims.get("userId", Long.class));

        var refresh = post("/users/refresh", objectMapper.writeValueAsString(Map.of("refresh", refreshToken)));
        assertEquals(200, refresh.statusCode());
        var renewed = objectMapper.readTree(refresh.body());
        assertEquals(role.name(), renewed.get("role").asString());
        assertEquals(account.getUserId().longValue(), renewed.get("userId").asLong());
        assertEquals(role.name(), jwtService.extractRefreshClaims(renewed.get("refresh").asString()).get("role", String.class));
        assertFalse(refreshToken.equals(renewed.get("refresh").asString()));

        // Inspect access-token payload without emitting credentials; the real filter validates its signature below.
        var accessClaims = objectMapper.readTree(Base64.getUrlDecoder().decode(
                renewed.get("access").asString().split("\\.")[1]));
        assertEquals(role.name(), accessClaims.get("role").asString());
        assertEquals(account.getUserId().longValue(), accessClaims.get("userId").asLong());

        // Deliberately stale/discordant signed claim: authority must still come from the persisted account.
        account.setRole(role == UserRole.ADMIN ? UserRole.USER : UserRole.ADMIN);
        String discordantToken = jwtService.getToken(account);
        for (String token : List.of(renewed.get("access").asString(), discordantToken)) {
            var adminResponse = httpClient.send(HttpRequest.newBuilder(uri("/admin/reported-messages"))
                    .header("Authorization", "Bearer " + token).GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(role == UserRole.ADMIN ? 200 : 403, adminResponse.statusCode());
            var participantResponse = httpClient.send(HttpRequest.newBuilder(uri("/matches/users/" + account.getUserId()))
                    .header("Authorization", "Bearer " + token).GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(role == UserRole.ADMIN ? 403 : 200, participantResponse.statusCode());
        }
        assertEquals(role, userRepository.findById(account.getUserId()).orElseThrow().getRole());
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

    @ParameterizedTest(name = "{0} as {1}")
    @CsvSource({
            "GET_ONE,ADMIN", "GET_LIST,ADMIN", "DELETE,ADMIN",
            "GET_ONE,UNLINKED", "GET_LIST,UNLINKED", "DELETE,UNLINKED",
            "GET_ONE,BLANK", "GET_LIST,BLANK", "DELETE,BLANK",
            "GET_ONE,OTHER", "GET_LIST,OTHER", "DELETE,OTHER",
            "GET_ONE,ANONYMOUS", "GET_LIST,ANONYMOUS", "DELETE,ANONYMOUS",
            "GET_ONE,VALID", "GET_LIST,VALID", "DELETE,VALID"
    })
    void matchOperationsEnforceRoleSpotifyAndOwnershipOverHttp(String operation, String scenario) throws Exception {
        User owner = matchingUser("ADMIN".equals(scenario) ? UserRole.ADMIN : UserRole.USER,
                "UNLINKED".equals(scenario) ? null : "BLANK".equals(scenario) ? " ".repeat(20 + operation.length()) : UUID.randomUUID().toString());
        User peer = matchingUser(UserRole.USER, UUID.randomUUID().toString());
        Match match = new Match();
        match.setUser1(owner);
        match.setUser2(peer);
        match.setActive(true);
        match = matchRepository.save(match);
        User caller = "OTHER".equals(scenario) ? matchingUser(UserRole.USER, UUID.randomUUID().toString()) : owner;
        String path = "GET_LIST".equals(operation) ? "/matches/users/" + owner.getUserId() : "/matches/" + match.getMatchId();
        var request = HttpRequest.newBuilder(uri(path));
        if (!"ANONYMOUS".equals(scenario)) {
            request.header("Authorization", "Bearer " + jwtService.getToken(caller));
        }
        var response = httpClient.send(("DELETE".equals(operation) ? request.DELETE() : request.GET()).build(),
                HttpResponse.BodyHandlers.ofString());
        int expectedStatus = "VALID".equals(scenario) ? ("DELETE".equals(operation) ? 204 : 200)
                : "ANONYMOUS".equals(scenario) ? 401 : 403;
        assertEquals(expectedStatus, response.statusCode(), operation + "/" + scenario);
        assertEquals(!("VALID".equals(scenario) && "DELETE".equals(operation)),
                matchRepository.findById(match.getMatchId()).orElseThrow().getActive());
        if ("VALID".equals(scenario) && !"DELETE".equals(operation)) {
            var body = objectMapper.readTree(response.body());
            var returnedMatch = "GET_LIST".equals(operation) ? body.get("content").get(0) : body;
            assertEquals(match.getMatchId().longValue(), returnedMatch.get("matchId").asLong());
        }
    }

    @ParameterizedTest(name = "{0} {2} as {1}")
    @CsvSource({
            "GET,USER,/admin/reported-messages",
            "GET,USER,/admin/chats/1/messages",
            "PUT,USER,/admin/reported-messages/1/status?status=IN_REVIEW",
            "POST,USER,/admin/invitations",
            "GET,ANONYMOUS,/admin/reported-messages",
            "GET,ANONYMOUS,/admin/chats/1/messages",
            "PUT,ANONYMOUS,/admin/reported-messages/1/status?status=IN_REVIEW",
            "POST,ANONYMOUS,/admin/invitations",
            "GET,ADMIN,/users/id/SELF",
            "GET,ADMIN,/preferences/id/SELF",
            "GET,ADMIN,/chats/users/SELF",
            "POST,ADMIN,/users/spotify/link"
    })
    void administrationAndParticipantHttpBoundariesRemainSeparate(String method, String scenario, String path) throws Exception {
        User caller = matchingUser("ADMIN".equals(scenario) ? UserRole.ADMIN : UserRole.USER, UUID.randomUUID().toString());
        var request = HttpRequest.newBuilder(uri(path.replace("SELF", caller.getUserId().toString())))
                .header("Content-Type", "application/json");
        if (!"ANONYMOUS".equals(scenario)) {
            request.header("Authorization", "Bearer " + jwtService.getToken(caller));
        }
        var body = path.equals("/admin/invitations")
                ? HttpRequest.BodyPublishers.ofString("{\"email\":\"boundary-test@example.test\"}")
                : HttpRequest.BodyPublishers.noBody();
        var response = httpClient.send(request.method(method, body).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals("ANONYMOUS".equals(scenario) ? 401 : 403, response.statusCode(), method + " " + path);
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
