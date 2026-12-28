package com.guimero.musicmatch;

import com.guimero.musicmatch.infrastructure.controllers.MatchAlgorithmController;
import com.guimero.musicmatch.infrastructure.errors.GeographyRequiredException;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import java.util.stream.StreamSupport;
import org.mockito.Mockito;
import org.springframework.test.context.ContextConfiguration;

import com.guimero.musicmatch.application.helpers.location.*;
import com.guimero.musicmatch.domain.entities.*;
import com.guimero.musicmatch.domain.entities.enums.*;
import com.guimero.musicmatch.domain.repositories.*;
import com.guimero.musicmatch.domain.services.*;
import com.guimero.musicmatch.domain.dtos.match.MatchCreateDto;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.net.URI;
import java.net.http.*;
import com.guimero.musicmatch.infrastructure.auth.JwtService;
import static org.junit.jupiter.api.Assertions.*;

/** Opt-in explícito: únicamente esquema propio031 local. No usa mocks de JPA/procedimiento. */
@EnabledIfEnvironmentVariable(named="MUSICMATCH_MYSQL031", matches="true")
@ContextConfiguration(initializers=LocalMySqlPreflight.class)
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.DEFINED_PORT, properties={
    "server.address=127.0.0.1", "server.port=18081", "spring.config.import=",
    "spring.datasource.url=${MUSICMATCH_MYSQL031_URL}", "spring.datasource.username=root", "spring.datasource.password=${MUSICMATCH_MYSQL031_PASSWORD}",
    "SPOTIFY_CLIENT_ID=synthetic031", "SPOTIFY_CLIENT_SECRET=synthetic031",
    "JWT_SECRET=bG9jYXRpb24tdGVzdC1qd3Qta2V5LWF0LWxlYXN0LXRoaXJ0eS10d28tYnl0ZXM=",
    "MAIL_USERNAME=synthetic031", "MAIL_PASSWORD=synthetic031", "spring.mail.host=127.0.0.1", "spring.mail.port=1"
})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GeographicMySqlIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired MatchPreferencesRepository preferences;
    @Autowired MatchRepository matches;
    @Autowired ChatRepository chats;
    @Autowired LocationService locations;
    @Autowired GeographicPairService pairs;
    @Autowired MatchAlgorithmService algorithm;
    @Autowired UserAccountService accounts;
    @Autowired MatchService matchService;
    @Autowired ChatService chatService;
    @Autowired tools.jackson.databind.ObjectMapper json;
    @Autowired PlatformTransactionManager transactions;
    @Autowired EntityManager entityManager;
    @Autowired UserRelationshipService relationships;
    @Autowired UserLocationRepository points;
    @Autowired UserLocationStateRepository states;
    @Autowired JwtService jwt;
    final HttpClient http=HttpClient.newHttpClient();
    @BeforeEach void isolateCandidatesWithoutRemovingExistingRelationships() {
        jdbc.update("UPDATE match_preferences SET active=false");
    }
    @BeforeAll void explicitlyInstallActualSqlInVerifiedDisposableTarget() throws Exception {
        assertEquals("musicmatch_qa031",jdbc.queryForObject("SELECT DATABASE()",String.class));
        try(var connection=jdbc.getDataSource().getConnection()) {
            assertTrue(connection.getMetaData().getURL().startsWith("jdbc:mysql://127.0.0.1:13306/musicmatch_qa031"));
        }
        String source=Files.readString(Path.of("stored_procedures/AlgorithmMatches.sql"));
        for(String statement:source.replace("DELIMITER $$","").replace("DELIMITER ;","").split("\\$\\$"))
            if(!statement.isBlank()) jdbc.execute(statement.trim());
        for(String routine:List.of("geo_radius_km","geo_distance_km","geo_eligible","generateAlgorithm")) {
            String kind=routine.equals("generateAlgorithm")?"PROCEDURE":"FUNCTION";
            var row=jdbc.queryForMap("SHOW CREATE "+kind+" "+routine);
            String installed=row.get("Create "+kind.substring(0,1)+kind.substring(1).toLowerCase()).toString();
            String digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(installed.getBytes(StandardCharsets.UTF_8)));
            System.out.println("SQL031 installed "+routine+" SHA256="+digest);
        }
        assertEquals("+00:00",jdbc.queryForObject("SELECT @@session.time_zone",String.class));
        assertTrue(Math.abs(Duration.between(locations.now(),jdbc.queryForObject("SELECT UTC_TIMESTAMP(6)",
            (rs,row)->rs.getObject(1,LocalDateTime.class))).toMillis())<3000);
    }
    User fixture() {
        User user=users.save(User.builder().email(UUID.randomUUID()+"@example.test").spotifyId("synthetic-"+UUID.randomUUID())
            .birthdate(LocalDate.of(2000,1,1)).gender(Gender.OTRX).active(true).build());
        var pref=new MatchPreferences(); pref.setUserId(user.getUserId()); pref.setActive(true); pref.setOther(true);
        pref.setMinAge(18); pref.setMaxAge(100); pref.setLongTermRelationship(true); pref.setDistance(Distance.MUY_LEJOS); preferences.save(pref);
        locations.put(user.getUserId(),new LocationInput(Map.of("latitude",0,"longitude",0,"consent",true)),locations.get(user.getUserId()).etag());
        LocalDateTime stored=jdbc.queryForObject("SELECT received_at FROM user_locations WHERE user_id=?",
            (rs,row)->rs.getObject(1,LocalDateTime.class),user.getUserId());
        assertTrue(Math.abs(Duration.between(stored,locations.now()).toMillis())<3000,"Punto persistido UTC sin desplazamiento JVM");
        assertEquals(1,jdbc.queryForObject("SELECT geo_eligible(?, ?, UTC_TIMESTAMP(6))",Integer.class,user.getUserId(),user.getUserId()));
        return user;
    }
    HttpResponse<String> request(String method,String path,User owner) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:18081"+path))
            .header("Authorization","Bearer "+jwt.getToken(owner))
            .method(method,HttpRequest.BodyPublishers.noBody()).build(),HttpResponse.BodyHandlers.ofString());
    }
    HttpResponse<String> generate(User owner) throws Exception {
        return request("POST","/generatematches/"+owner.getUserId(),owner);
    }
    void assertGenerated(HttpResponse<String> response,Long expectedPeer) {
        assertEquals(200,response.statusCode(),response.body());
        var body=json.readTree(response.body());assertTrue(body.isArray());
        assertTrue(StreamSupport.stream(body.spliterator(),false)
            .anyMatch(row->row.get("user1").get("userId").asLong()==expectedPeer
                || row.get("user2").get("userId").asLong()==expectedPeer),response.body());
    }
    @Test void authenticatedHttpGenerationBothIdOrdersAndInverseConcurrentDoNotRetainPrecheckLocks() throws Exception {
        // Guardia RED rápida: antes de R01 esta aserción falla sin esperar un timeout InnoDB.
        assertNull(MatchAlgorithmController.class
            .getMethod("generateMatchAlgorithm",Long.class).getAnnotation(Transactional.class));
        for(boolean higherCaller:List.of(false,true)) {
            jdbc.update("UPDATE match_preferences SET active=false");
            User low=fixture(),high=fixture();User caller=higherCaller?high:low,peer=higherCaller?low:high;
            assertGenerated(generate(caller),peer.getUserId());
            assertTrue(matches.findBetweenUsers(low,high).isPresent());
        }
        jdbc.update("UPDATE match_preferences SET active=false");
        User low=fixture(),high=fixture();long beforeMatches=matches.count(),beforeChats=chats.count();
        var start=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var first=pool.submit(()->{start.await();return generate(low);});
            var second=pool.submit(()->{start.await();return generate(high);});
            start.countDown();
            var a=first.get(15,TimeUnit.SECONDS);var b=second.get(15,TimeUnit.SECONDS);
            assertEquals(200,a.statusCode(),a.body());assertEquals(200,b.statusCode(),b.body());
            assertEquals(1,json.readTree(a.body()).size()+json.readTree(b.body()).size());
        }
        assertEquals(beforeMatches+1,matches.count());assertEquals(beforeChats+1,chats.count());
    }
    @Test void httpExpiredCallerReturns409AfterCommittedPhysicalCleanupAndRevisionRotation() throws Exception {
        User caller=fixture();fixture();String old=states.findById(caller.getUserId()).orElseThrow().etag();
        jdbc.update("UPDATE user_locations SET received_at=DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 720 HOUR),expires_at=UTC_TIMESTAMP(6) WHERE user_id=?",caller.getUserId());
        var result=generate(caller);assertEquals(409,result.statusCode(),result.body());
        assertEquals("LOCATION_REQUIRED",json.readTree(result.body()).get("code").asText());
        assertFalse(points.existsById(caller.getUserId()));
        assertNotEquals(old,states.findById(caller.getUserId()).orElseThrow().etag());
        assertEquals(409,generate(caller).statusCode());
    }
    @Test void immediateSaveThenHttpGenerateIgnoresInjectedHostClockSkewWithoutFreshnessBarrier() throws Exception {
        for(long offsetSeconds:new long[]{2,-2}) {
            jdbc.update("UPDATE match_preferences SET active=false");
            User caller=fixture(),peer=fixture();
            Clock host=Clock.offset(Clock.systemUTC(),Duration.ofSeconds(offsetSeconds));
            try(var clockMock=Mockito.mockStatic(Clock.class,Mockito.CALLS_REAL_METHODS)) {
                clockMock.when(Clock::systemUTC).thenReturn(host);
                // Misma fábrica productiva, con host desfasado al resolver el reloj; no cambiar el reloj SQL.
                Clock authoritative=new LocationConfiguration().locationClock(jdbc);
                assertInstanceOf(DatabaseLocationClock.class,authoritative);
                var service=new LocationService(users,points,states,authoritative,entityManager);
                Instant first=authoritative.instant();
                new TransactionTemplate(transactions).execute(tx->service.put(caller.getUserId(),
                    new LocationInput(Map.of("latitude",0,"longitude",0,"consent",true)),service.get(caller.getUserId()).etag()));
                // Sin sleep/poll/GET de preparación ni espera hasta que SQL acepte: siguiente operación es POST real.
                assertGenerated(generate(caller),peer.getUserId());
                assertFalse(authoritative.instant().isBefore(first));
                assertTrue(Math.abs(Duration.between(authoritative.instant(),host.instant()).toMillis())>1000);
                var p=points.findById(caller.getUserId()).orElseThrow();
                assertEquals(Duration.ofHours(720),Duration.between(p.getReceivedAt(),p.getExpiresAt()));
            }
        }
    }
    @Test void privateHttpPutThenGenerateIsImmediatelyEligibleWithoutPollingOrGrace() throws Exception {
        User caller=fixture(),peer=fixture();
        var state=request("GET","/users/"+caller.getUserId()+"/location",caller);
        var saved=http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:18081/users/"+caller.getUserId()+"/location"))
            .header("Authorization","Bearer "+jwt.getToken(caller)).header("Content-Type","application/json")
            .header("If-Match",state.headers().firstValue("ETag").orElseThrow())
            .PUT(HttpRequest.BodyPublishers.ofString("{\"latitude\":0,\"longitude\":0,\"consent\":true}")).build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(200,saved.statusCode(),saved.body());
        assertGenerated(generate(caller),peer.getUserId());
    }
    @Test void exact720HoursUsesSameDatabaseAuthorityInServiceAndSql() {
        User a=fixture(),b=fixture();
        new TransactionTemplate(transactions).execute(tx->{
            long start=Instant.parse("2026-10-21T12:00:00Z").getEpochSecond();
            try {
                jdbc.execute("SET timestamp="+start);
                for(User user:List.of(a,b)) locations.put(user.getUserId(),
                    new LocationInput(Map.of("latitude",0,"longitude",0,"consent",true)),locations.get(user.getUserId()).etag());
                entityManager.flush();
                var point=points.findById(a.getUserId()).orElseThrow();String revision=states.findById(a.getUserId()).orElseThrow().etag();
                assertEquals(LocalDateTime.parse("2026-10-21T12:00:00"),point.getReceivedAt());
                jdbc.execute("SET timestamp="+(start+720*3600-1));
                assertTrue(locations.get(a.getUserId()).status().available());
                assertEquals(1,jdbc.queryForObject("SELECT geo_eligible(?, ?, UTC_TIMESTAMP(6))",Integer.class,a.getUserId(),b.getUserId()));
                jdbc.execute("SET timestamp="+(start+720*3600));
                assertEquals(point.getExpiresAt(),locations.now());
                assertEquals(0,jdbc.queryForObject("SELECT geo_eligible(?, ?, UTC_TIMESTAMP(6))",Integer.class,a.getUserId(),b.getUserId()));
                assertFalse(locations.get(a.getUserId()).status().available());
                entityManager.flush();assertFalse(points.existsById(a.getUserId()));
                assertNotEquals(revision,states.findById(a.getUserId()).orElseThrow().etag());
            } finally { jdbc.execute("SET timestamp=DEFAULT"); }
            return null;
        });
        assertFalse(points.existsById(a.getUserId()));
    }
    @Test void laterPairFailureByFixtureTriggerKeepsCommittedPairAndChatAndRetryDoesNotDuplicate() throws Exception {
        User caller=fixture(),priorPeer=fixture(),b=fixture(),c=fixture();
        var prior=pairs.createIfEligible(new MatchCreateDto(0f,caller.getUserId(),priorPeer.getUserId())).orElseThrow();
        long beforeMatches=matches.count(),beforeChats=chats.count();
        String onlyTwo="user_id_1="+caller.getUserId()+" AND user_id_2 IN ("+b.getUserId()+","+c.getUserId()+")";
        jdbc.execute("CREATE TRIGGER fixture031_later_pair BEFORE INSERT ON matches FOR EACH ROW BEGIN IF NEW.user_id_1="+caller.getUserId()
            +" AND NEW.user_id_2 IN ("+b.getUserId()+","+c.getUserId()+") AND EXISTS(SELECT 1 FROM matches WHERE "+onlyTwo+") THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='fixture031 later pair failure'; END IF; END");
        try {
            var failure=generate(caller);assertEquals(500,failure.statusCode(),failure.body());assertFalse(json.readTree(failure.body()).isArray());
            assertEquals(beforeMatches+1,matches.count());assertEquals(beforeChats+1,chats.count());
            var fallback=request("GET","/matches/users/"+caller.getUserId()+"?size=100",caller);
            assertEquals(200,fallback.statusCode(),fallback.body());assertEquals(2,json.readTree(fallback.body()).get("content").size());
            assertTrue(matches.findById(prior.matchId()).orElseThrow().getActive());
            assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM chats c LEFT JOIN matches m ON m.chat_id=c.chat_id WHERE m.match_id IS NULL",Integer.class));
        } finally { jdbc.execute("DROP TRIGGER IF EXISTS fixture031_later_pair"); }
        var retry=generate(caller);assertEquals(200,retry.statusCode(),retry.body());assertEquals(1,json.readTree(retry.body()).size());
        assertEquals(beforeMatches+2,matches.count());assertEquals(beforeChats+2,chats.count());
        assertTrue(matches.findById(prior.matchId()).orElseThrow().getActive());
        assertEquals(200,generate(caller).statusCode());assertEquals(beforeMatches+2,matches.count());assertEquals(beforeChats+2,chats.count());
    }
    @Test void realHttpGenerationAndUnbanBothIdOrdersAndBothCommitOrdersHaveNoLockCycle() throws Exception {
        for(boolean ownerHigh:List.of(false,true)) for(boolean generationFirst:List.of(false,true)) {
            jdbc.update("UPDATE match_preferences SET active=false");
            User first=fixture(),b=fixture(),third=fixture();
            User owner=ownerHigh?third:first,candidate=ownerHigh?first:third;
            var old=pairs.createIfEligible(new MatchCreateDto(0f,owner.getUserId(),b.getUserId())).orElseThrow();
            relationships.banUser(owner.getUserId(),old.matchId());
            long beforeMatches=matches.count(),beforeChats=chats.count();
            String gate="musicmatch031-fixture-"+UUID.randomUUID();
            String trigger="fixture031_unban_order";
            try(var connection=Objects.requireNonNull(jdbc.getDataSource()).getConnection();var statement=connection.createStatement();
                    var pool=Executors.newFixedThreadPool(2)) {
                try(var rs=statement.executeQuery("SELECT GET_LOCK('"+gate+"',0)")){assertTrue(rs.next());assertEquals(1,rs.getInt(1));}
                if(generationFirst) jdbc.execute("CREATE TRIGGER "+trigger+" BEFORE INSERT ON matches FOR EACH ROW BEGIN IF NEW.user_id_1="
                    +owner.getUserId()+" AND NEW.user_id_2="+candidate.getUserId()+" THEN DO GET_LOCK('"+gate+"',10); DO RELEASE_LOCK('"+gate+"'); END IF; END");
                else jdbc.execute("CREATE TRIGGER "+trigger+" BEFORE UPDATE ON users FOR EACH ROW BEGIN IF OLD.user_id="
                    +owner.getUserId()+" THEN DO GET_LOCK('"+gate+"',10); DO RELEASE_LOCK('"+gate+"'); END IF; END");
                try {
                    Callable<HttpResponse<String>> generation=()->generate(owner);
                    Callable<HttpResponse<String>> unban=()->request("PUT","/users/"+owner.getUserId()+"/unban/"+b.getUserId(),owner);
                    var earlier=pool.submit(generationFirst?generation:unban);
                    awaitDatabaseCondition("SELECT COUNT(*) FROM performance_schema.metadata_locks WHERE OBJECT_TYPE='USER LEVEL LOCK' AND OBJECT_NAME='"+gate+"' AND LOCK_STATUS='PENDING'");
                    var later=pool.submit(generationFirst?unban:generation);
                    // Observa contención real sobre User antes de liberar la barrera de fixture; no espera temporal de geografía.
                    awaitDatabaseCondition("SELECT COUNT(*) FROM performance_schema.data_lock_waits w JOIN performance_schema.data_locks l ON w.REQUESTING_ENGINE_LOCK_ID=l.ENGINE_LOCK_ID WHERE l.OBJECT_SCHEMA='musicmatch_qa031' AND l.OBJECT_NAME='users'");
                    statement.executeQuery("SELECT RELEASE_LOCK('"+gate+"')").close();
                    var a=earlier.get(15,TimeUnit.SECONDS);var c=later.get(15,TimeUnit.SECONDS);
                    assertEquals(200,a.statusCode(),a.body());assertEquals(200,c.statusCode(),c.body());
                } finally {
                    statement.executeQuery("SELECT RELEASE_LOCK('"+gate+"')").close();
                    jdbc.execute("DROP TRIGGER IF EXISTS "+trigger);
                }
            }
            assertEquals(beforeMatches+1,matches.count());assertEquals(beforeChats+1,chats.count());
            assertTrue(matches.findById(old.matchId()).orElseThrow().getActive());
            assertTrue(chats.findById(old.chat().chatId()).orElseThrow().getActive());
            assertFalse(users.findById(owner.getUserId()).orElseThrow().getBannedUsers().contains(b.getUserId()));
            assertTrue(matches.findBetweenUsers(owner,candidate).isPresent());
        }
    }
    private void awaitDatabaseCondition(String query) {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
        do {
            if(Objects.requireNonNull(jdbc.queryForObject(query,Integer.class))>0) return;
            Thread.onSpinWait();
        } while(System.nanoTime()<deadline);
        fail("No se observó la barrera SQL de contención del fixture031");
    }
    @Test void realGenerationOnlyEligiblePersistsOnePairAndChatBothDirectionsWithoutOrphans() throws Exception {
        User a=fixture(),b=fixture(); long beforeMatches=matches.count(),beforeChats=chats.count();
        try(var pool=Executors.newFixedThreadPool(2)) {
            var start=new CountDownLatch(1);
            var first=pool.submit(()->{start.await();return pairs.createIfEligible(new MatchCreateDto(0f,a.getUserId(),b.getUserId()));});
            var second=pool.submit(()->{start.await();return pairs.createIfEligible(new MatchCreateDto(0f,b.getUserId(),a.getUserId()));});
            start.countDown(); assertEquals(1,(first.get(15,TimeUnit.SECONDS).isPresent()?1:0)+(second.get(15,TimeUnit.SECONDS).isPresent()?1:0));
        }
        assertEquals(beforeMatches+1,matches.count()); assertEquals(beforeChats+1,chats.count());
        var relation=matches.findBetweenUsers(a,b).orElseThrow(); assertNotNull(relation.getChat());
        String publicMatch=json.writeValueAsString(matchService.findMatchById(relation.getMatchId()));
        String publicChat=json.writeValueAsString(chatService.findById(relation.getChat().getChatId()));
        for(String body:List.of(publicMatch,publicChat)) {
            assertFalse(body.contains("latitude"));assertFalse(body.contains("longitude"));
            assertFalse(body.contains("receivedAt"));assertFalse(body.contains("expiresAt"));
        }
        locations.delete(a.getUserId());
        assertTrue(matches.findBetweenUsers(a,b).orElseThrow().getActive());
        assertTrue(chats.findById(relation.getChat().getChatId()).orElseThrow().getActive());
        assertTrue(pairs.createIfEligible(new MatchCreateDto(0f,a.getUserId(),b.getUserId())).isEmpty());
        assertThrows(GeographyRequiredException.class,()->algorithm.generateAlgorithm(a.getUserId()));
    }
    @Test void actualProcedurePrefiltersAndKeepsTripleScoreContract() {
        User a=fixture(),b=fixture();
        var rows=users.generateAlgorithm(a.getUserId());
        assertTrue(rows.stream().anyMatch(r->r.user2().equals(b.getUserId()) && r.compatibilityPercentage().doubleValue()==0));
        locations.delete(b.getUserId());
        assertTrue(users.generateAlgorithm(a.getUserId()).stream().noneMatch(r->r.user2().equals(b.getUserId())));
        assertTrue(pairs.createIfEligible(new MatchCreateDto(0f,a.getUserId(),b.getUserId())).isEmpty());
    }
    @Test void currentReadAfterWaitingForRevokeDeactivationOrRadiusRejectsLatePair() throws Exception {
        for(String change:List.of("revoke","deactivate","radius","unknown","expire")) {
            User a=fixture(),b=fixture();
            if(change.equals("radius")) jdbc.update("UPDATE user_locations SET longitude=0.1 WHERE user_id=?",b.getUserId());
            // Prefetch real: esta lista se vuelve obsoleta mientras otra TX mantiene el ancla.
            assertTrue(users.generateAlgorithm(a.getUserId()).stream().anyMatch(r->r.user2().equals(b.getUserId())));
            var locked=new CountDownLatch(1); var release=new CountDownLatch(1);
            try(var pool=Executors.newFixedThreadPool(2)) {
                var writer=pool.submit(()->new TransactionTemplate(transactions).execute(s->{
                    users.lockById(a.getUserId()).orElseThrow();
                    switch(change) {
                        case "revoke" -> locations.delete(a.getUserId());
                        case "deactivate" -> accounts.toggleUser(a.getUserId());
                        case "radius" -> jdbc.update("UPDATE match_preferences SET distance='MUY_CERCA' WHERE user_id=?",a.getUserId());
                        case "unknown" -> jdbc.update("UPDATE match_preferences SET distance=NULL WHERE user_id=?",a.getUserId());
                        case "expire" -> jdbc.update("UPDATE user_locations SET received_at=DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 720 HOUR),expires_at=UTC_TIMESTAMP(6) WHERE user_id=?",a.getUserId());
                    }
                    locked.countDown(); try { if(!release.await(5,TimeUnit.SECONDS)) throw new AssertionError(); } catch(InterruptedException e){throw new RuntimeException(e);} return null;
                }));
                assertTrue(locked.await(5,TimeUnit.SECONDS));
                var creator=pool.submit(()->pairs.createIfEligible(new MatchCreateDto(0f,a.getUserId(),b.getUserId())));
                release.countDown(); writer.get(15,TimeUnit.SECONDS); assertTrue(creator.get(15,TimeUnit.SECONDS).isEmpty(),change);
            }
            assertTrue(matches.findBetweenUsers(a,b).isEmpty());
        }
    }
}
