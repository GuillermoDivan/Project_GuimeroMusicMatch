package com.guimero.musicmatch;

import com.guimero.musicmatch.application.validations.JwtService;
import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.Match;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.entities.enums.UserRole;
import com.guimero.musicmatch.domain.repositories.ChatRepository;
import com.guimero.musicmatch.domain.repositories.MatchRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:unban-roundtrip;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
        "SPOTIFY_CLIENT_ID=unban-test", "SPOTIFY_CLIENT_SECRET=unban-test",
        "JWT_SECRET=dW5iYW4tdGVzdC1qd3Qta2V5LWF0LWxlYXN0LXRoaXJ0eS10d28tYnl0ZXM=",
        "MAIL_USERNAME=unban-test", "MAIL_PASSWORD=unban-test",
        "spring.mail.host=127.0.0.1", "spring.mail.port=1",
        "logging.level.org.hibernate.SQL=OFF", "logging.level.org.springframework.security=WARN",
        "logging.level.org.springframework.web=WARN"
})
class UserUnbanIntegrationTest {
    @Autowired UserRepository users;
    @Autowired MatchRepository matches;
    @Autowired ChatRepository chats;
    @Autowired JwtService jwt;
    @Autowired ObjectMapper json;
    @MockitoBean JavaMailSender mail;
    @LocalServerPort int port;
    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void removingLastBlockedUserReturns200WithoutBodyAndPersistsEmptyList() throws Exception {
        User owner = account(UserRole.USER);
        User peer = account(UserRole.USER);
        Match relation = relation(owner, peer);
        assertEquals(204, request("DELETE", banPath(owner, relation), owner).statusCode());
        assertEquals(List.of(peer.getUserId()), users.findById(owner.getUserId()).orElseThrow().getBannedUsers());
        assertRelationshipActive(relation, false);

        var result = request("PUT", unbanPath(owner, peer), owner);
        assertEquals(200, result.statusCode(), result.body());
        assertTrue(result.body().isEmpty());
        // Las lecturas abren contextos JPA nuevos, fuera de una transacción de test compartida.
        assertEquals(List.of(), users.findById(owner.getUserId()).orElseThrow().getBannedUsers());
        assertEquals("[]", request("GET", "/users/bannedlist/" + owner.getUserId(), owner).body());
        var profile = request("GET", "/users/id/" + owner.getUserId(), owner);
        assertEquals(200, profile.statusCode());
        assertEquals(0, json.readTree(profile.body()).get("bannedUsers").size());
        assertRelationshipActive(relation, true); // Semántica actual de unban, no modificada.
    }

    @Test
    void removingOneOfSeveralPreservesOtherIdsAndTheirInactiveRelationships() throws Exception {
        User owner = account(UserRole.USER);
        User first = account(UserRole.USER);
        User second = account(UserRole.USER);
        Match firstRelation = relation(owner, first);
        Match secondRelation = relation(owner, second);
        assertEquals(204, request("DELETE", banPath(owner, firstRelation), owner).statusCode());
        assertEquals(204, request("DELETE", banPath(owner, secondRelation), owner).statusCode());
        assertEquals(List.of(first.getUserId(), second.getUserId()), users.findById(owner.getUserId()).orElseThrow().getBannedUsers());
        var before = request("GET", "/users/bannedlist/" + owner.getUserId(), owner);
        assertEquals(200, before.statusCode());
        assertEquals(2, json.readTree(before.body()).size());

        var removed = request("PUT", unbanPath(owner, first), owner);
        assertEquals(200, removed.statusCode(), removed.body());
        assertTrue(removed.body().isEmpty());
        assertEquals(List.of(second.getUserId()), users.findById(owner.getUserId()).orElseThrow().getBannedUsers());
        var after = request("GET", "/users/bannedlist/" + owner.getUserId(), owner);
        assertEquals(200, after.statusCode());
        assertEquals(1, json.readTree(after.body()).size());
        assertEquals(second.getUserId().longValue(), json.readTree(after.body()).get(0).get("userId").asLong());
        assertRelationshipActive(firstRelation, true);
        assertRelationshipActive(secondRelation, false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "OTHER", "ANONYMOUS"})
    void deniedUnbanDoesNotMutateBlockedIdsOrRelationship(String callerKind) throws Exception {
        User owner = account(UserRole.USER);
        User peer = account(UserRole.USER);
        Match relation = relation(owner, peer);
        assertEquals(204, request("DELETE", banPath(owner, relation), owner).statusCode());
        User caller = "ANONYMOUS".equals(callerKind) ? null : account("ADMIN".equals(callerKind) ? UserRole.ADMIN : UserRole.USER);
        assertEquals(caller == null ? 401 : 403, request("PUT", unbanPath(owner, peer), caller).statusCode());
        assertEquals(List.of(peer.getUserId()), users.findById(owner.getUserId()).orElseThrow().getBannedUsers());
        assertRelationshipActive(relation, false);
    }

    private User account(UserRole role) {
        return users.saveAndFlush(User.builder().email(UUID.randomUUID() + "@example.test")
                .name("Unban test").active(true).role(role).build());
    }

    private Match relation(User owner, User peer) {
        Chat chat = new Chat();
        chat.setSender(owner); chat.setReceiver(peer); chat.setActive(true); chat.setDate(LocalDateTime.now());
        chat = chats.saveAndFlush(chat);
        Match match = new Match();
        match.setUser1(owner); match.setUser2(peer); match.setActive(true); match.setChat(chat);
        match.setDateOfMatch(LocalDateTime.now()); match.setCompatibilityPercentage(80F);
        return matches.saveAndFlush(match);
    }

    private void assertRelationshipActive(Match relation, boolean active) {
        assertEquals(active, matches.findById(relation.getMatchId()).orElseThrow().getActive());
        assertEquals(active, chats.findById(relation.getChat().getChatId()).orElseThrow().getActive());
    }

    private String banPath(User owner, Match match) { return "/users/" + owner.getUserId() + "/ban/" + match.getMatchId(); }
    private String unbanPath(User owner, User peer) { return "/users/" + owner.getUserId() + "/unban/" + peer.getUserId(); }

    private HttpResponse<String> request(String method, String path, User caller) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (caller != null) request.header("Authorization", "Bearer " + jwt.getToken(caller));
        return client.send(request.method(method, HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
    }
}
