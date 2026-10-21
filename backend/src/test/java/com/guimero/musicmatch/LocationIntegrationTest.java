package com.guimero.musicmatch;

import com.guimero.musicmatch.application.services.*;
import com.guimero.musicmatch.application.validations.JwtService;
import com.guimero.musicmatch.domain.entities.*;
import com.guimero.musicmatch.domain.entities.enums.UserRole;
import com.guimero.musicmatch.domain.repositories.*;
import com.guimero.musicmatch.domain.services.UserAccountService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.config.import=", "spring.datasource.url=jdbc:h2:mem:location031;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
    "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect", "spring.jpa.hibernate.ddl-auto=create-drop",
    "SPOTIFY_CLIENT_ID=location-test", "SPOTIFY_CLIENT_SECRET=location-test",
    "JWT_SECRET=bG9jYXRpb24tdGVzdC1qd3Qta2V5LWF0LWxlYXN0LXRoaXJ0eS10d28tYnl0ZXM=",
    "MAIL_USERNAME=test", "MAIL_PASSWORD=test", "spring.mail.host=127.0.0.1", "spring.mail.port=1",
    "app.cors.allowed-origin=http://127.0.0.1:14203", "logging.level.org.springframework.security=WARN"
})
@Import(LocationIntegrationTest.TimeConfig.class)
@org.junit.jupiter.api.extension.ExtendWith(org.springframework.boot.test.system.OutputCaptureExtension.class)
class LocationIntegrationTest {
    static final Instant START = Instant.parse("2026-10-21T00:00:00Z");
    static final AtomicReference<Instant> time = new AtomicReference<>(START);
    @TestConfiguration static class TimeConfig {
        @Bean @Primary Clock testClock() { return new Clock() {
            public ZoneId getZone() { return ZoneOffset.UTC; }
            public Clock withZone(ZoneId zone) { return this; }
            public Instant instant() { return time.get(); }
        }; }
    }
    @Autowired UserRepository users;
    @Autowired UserLocationRepository points;
    @Autowired UserLocationStateRepository states;
    @Autowired LocationService locations;
    @Autowired LocationCleanup cleanup;
    @Autowired UserAccountService accounts;
    @Autowired JwtService jwt;
    @Autowired PlatformTransactionManager transactions;
    @Autowired jakarta.persistence.EntityManager entityManager;
    @LocalServerPort int port;
    final HttpClient http = HttpClient.newHttpClient();
    @BeforeEach void resetTime() { time.set(START); }
    User account(UserRole role) {
        return users.save(User.builder().email(UUID.randomUUID()+"@example.test").role(role).active(true).build());
    }
    LocationInput input() { return new LocationInput(Map.of("latitude", 12.34565, "longitude", -76.54325, "consent", true)); }
    HttpResponse<String> request(String method, User actor, Long id, String body, String etag) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/users/"+id+"/location"));
        if (actor != null) builder.header("Authorization", "Bearer "+jwt.getToken(actor));
        if (etag != null) builder.header("If-Match", etag);
        builder.header("Content-Type", "application/json");
        return http.send(builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
    @Test void realHttpOwnershipPrivateResponsesAndCors(org.springframework.boot.test.system.CapturedOutput output) throws Exception {
        User owner=account(UserRole.USER), foreign=account(UserRole.USER), admin=account(UserRole.ADMIN);
        for (User actor : Arrays.asList(null, foreign, admin)) {
            for (String method : List.of("GET","PUT","DELETE")) {
                var denied=request(method, actor, owner.getUserId(), "{\"latitude\":12.34565,\"longitude\":-76.54325,\"consent\":true}", "\"stale\"");
                assertEquals(actor == null ? 401 : 403, denied.statusCode(), denied.body());
                assertTrue(denied.headers().firstValue("Cache-Control").orElse("").contains("no-store"));
                assertFalse(denied.body().contains("12.34565"));
            }
        }
        assertEquals(403, request("GET",admin,admin.getUserId(),null,null).statusCode());
        Long id=owner.getUserId();
        var get=request("GET",owner,id,null,null);
        assertEquals(200,get.statusCode()); assertTrue(get.body().contains("\"available\":false"));
        String revision=get.headers().firstValue("ETag").orElseThrow();
        String body="{\"latitude\":12.34565,\"longitude\":-76.54325,\"consent\":true}";
        assertEquals(428,request("PUT",owner,id,body,null).statusCode());
        for (String stale : List.of("*", "W/"+revision, "\"other\"")) assertEquals(412,request("PUT",owner,id,body,stale).statusCode());
        var saved=request("PUT",owner,id,body,revision);
        assertEquals(200,saved.statusCode(),saved.body());
        assertFalse(saved.body().contains("latitude")); assertFalse(saved.body().contains("longitude"));
        assertFalse(saved.body().contains("12.345"));
        assertNotEquals(revision,saved.headers().firstValue("ETag").orElseThrow());
        assertEquals("12.3457",points.findById(id).orElseThrow().getLatitude().toPlainString());
        assertEquals("-76.5433",points.findById(id).orElseThrow().getLongitude().toPlainString());
        assertTrue(saved.body().contains("2026-11-20T00:00:00Z"));
        var preflight=http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/users/"+id+"/location"))
            .header("Origin","http://127.0.0.1:14203").header("Access-Control-Request-Method","PUT")
            .header("Access-Control-Request-Headers","If-Match,Content-Type,Authorization").method("OPTIONS",HttpRequest.BodyPublishers.noBody()).build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(200,preflight.statusCode());
        assertTrue(preflight.headers().firstValue("Access-Control-Allow-Headers").orElse("").toLowerCase().contains("if-match"));
        var cors=http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/users/"+id+"/location"))
            .header("Origin","http://127.0.0.1:14203").header("Authorization","Bearer "+jwt.getToken(owner)).GET().build(),HttpResponse.BodyHandlers.ofString());
        assertTrue(cors.headers().firstValue("Access-Control-Expose-Headers").orElse("").contains("ETag"));
        // Auditoría real con una fila y un propietario que aún conserva el punto privado.
        Chat auditChat=new TransactionTemplate(transactions).execute(tx->{
            var chat=new Chat();chat.setSender(owner);chat.setReceiver(foreign);chat.setActive(true);entityManager.persist(chat);
            var message=new Message();message.setChat(chat);message.setAuthor(owner);message.setContent("privacy031");message.setCreatedAt(LocalDateTime.now());entityManager.persist(message);
            var report=new ReportedMessage();report.setChat(chat);report.setReportedMessage(message);report.setReporter(foreign);
            report.setSender(owner);report.setReceiver(foreign);report.setReason("privacy031");report.setDate(LocalDateTime.now());report.setReviewed(false);entityManager.persist(report);
            return chat;
        });
        for(String path:List.of("/admin/reported-messages","/admin/chats/"+auditChat.getChatId()+"/messages","/users/id/"+id)) {
            User actor=path.startsWith("/admin")?admin:owner;
            var publicResponse=http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path))
                .header("Authorization","Bearer "+jwt.getToken(actor)).GET().build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,publicResponse.statusCode(),publicResponse.body());
            assertFalse(publicResponse.body().contains("latitude"));assertFalse(publicResponse.body().contains("longitude"));
            assertFalse(publicResponse.body().contains("12.345"));assertFalse(publicResponse.body().contains("receivedAt"));
            if(path.startsWith("/admin")) assertTrue(publicResponse.body().contains("privacy031"));
        }
        assertEquals(204,request("DELETE",owner,id,null,null).statusCode());
        assertEquals(204,request("DELETE",owner,id,null,null).statusCode());
        assertFalse(points.existsById(id)); assertTrue(states.existsById(id));
        assertEquals(412,request("PUT",owner,id,body,revision).statusCode());
        for(String token:List.of(jwt.issueTokens(owner).access(),jwt.issueTokens(owner).refresh())) {
            String claims=new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]),java.nio.charset.StandardCharsets.UTF_8);
            assertFalse(claims.contains("latitude")); assertFalse(claims.contains("longitude")); assertFalse(claims.contains("12.345"));
        }
        String profile=http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/users/id/"+id))
            .header("Authorization","Bearer "+jwt.getToken(owner)).GET().build(),HttpResponse.BodyHandlers.ofString()).body();
        assertFalse(profile.contains("latitude")); assertFalse(profile.contains("longitude")); assertFalse(profile.contains("12.345"));
        assertFalse(output.getAll().contains("12.34565")); assertFalse(output.getAll().contains("-76.54325"));
        assertFalse(output.getAll().contains("12.3457")); assertFalse(output.getAll().contains("-76.5433"));
    }
    @Test void invalidBodiesNeverMutateOrEcho() throws Exception {
        User owner=account(UserRole.USER); Long id=owner.getUserId(); String tag=locations.get(id).etag();
        for (String body : List.of("{}", "null", "[]", "{", "{\"latitude\":NaN,\"longitude\":0,\"consent\":true}",
            "{\"latitude\":91.123456,\"longitude\":0,\"consent\":true}",
            "{\"latitude\":0,\"longitude\":181.123456,\"consent\":true}",
            "{\"latitude\":0,\"longitude\":0,\"consent\":false}",
            "{\"latitude\":0,\"longitude\":0,\"consent\":true,\"timestamp\":123456}",
            "{\"latitude\":\"12.34565\",\"longitude\":0,\"consent\":true}")) {
            var result=request("PUT",owner,id,body,tag); assertEquals(400,result.statusCode(),result.body());
            assertFalse(result.body().contains("123456")); assertFalse(result.body().contains("12.34565"));
            assertFalse(points.existsById(id)); assertEquals(tag,locations.get(id).etag());
        }
    }
    @Test void exactExpiryCleanupCommitsEvenWhenPutReturnsConflictAndSweepNeedsNoGet() {
        Long id=account(UserRole.USER).getUserId();
        var saved=locations.put(id,input(),locations.get(id).etag());
        time.set(START.plus(Duration.ofHours(720)).minusNanos(1));
        assertTrue(locations.get(id).status().available());
        time.set(START.plus(Duration.ofHours(720)));
        var conflict=locations.put(id,input(),saved.etag());
        assertTrue(conflict.conflict()); assertFalse(points.existsById(id));
        assertNotEquals(saved.etag(),states.findById(id).orElseThrow().etag());
        var fresh=locations.put(id,input(),locations.get(id).etag());
        assertTrue(fresh.status().available());
        time.set(time.get().plus(Duration.ofHours(720)));
        cleanup.sweep(); // Sin GET: verifica persistencia y tombstone, no sólo filtrado.
        assertFalse(points.existsById(id));
        assertNotEquals(fresh.etag(),states.findById(id).orElseThrow().etag());
    }
    @Test void staleSweepCandidateDoesNotDeleteReplacementAndRecoveryPurges() {
        Long id=account(UserRole.USER).getUserId();
        locations.put(id,input(),locations.get(id).etag()); time.set(START.plus(Duration.ofDays(30)));
        assertTrue(locations.expiredIds().contains(id));
        locations.get(id); locations.put(id,input(),locations.get(id).etag());
        locations.purge(id); assertTrue(points.existsById(id));
        time.set(time.get().plus(Duration.ofDays(30))); cleanup.run(null); assertFalse(points.existsById(id));
    }
    @Test void scheduledCleanupPhysicallyDeletesWithoutOwnerRequests() throws Exception {
        Long id=account(UserRole.USER).getUserId();
        String revision=locations.put(id,input(),locations.get(id).etag()).etag();
        time.set(START.plus(Duration.ofHours(720)));
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(65);
        // Ninguna petición GET ni invocación manual de sweep: actúa @Scheduled real a60s.
        while(points.existsById(id) && System.nanoTime()<deadline) Thread.sleep(100);
        assertFalse(points.existsById(id),"Job automático60s no eliminó el punto");
        assertNotEquals(revision,states.findById(id).orElseThrow().etag());
    }
    @Test void bothOrdersExpiryVersusPutRecheckLatestPointUnderAnchor() throws Exception {
        for(boolean putFirst:List.of(false,true)) {
            Long id=account(UserRole.USER).getUserId(); String old=locations.put(id,input(),locations.get(id).etag()).etag();
            time.set(START.plus(Duration.ofHours(720)).minusSeconds(1));
            var entered=new CountDownLatch(1); var release=new CountDownLatch(1); var started=new CountDownLatch(1);
            try(var pool=Executors.newFixedThreadPool(2)) {
                var first=pool.submit(()->new TransactionTemplate(transactions).execute(s->{
                    users.lockById(id).orElseThrow();
                    if(putFirst) assertFalse(locations.put(id,input(),old).conflict());
                    else {time.set(START.plus(Duration.ofHours(720))); locations.purge(id);}
                    entered.countDown(); await(release); return null;
                }));
                assertTrue(entered.await(5,TimeUnit.SECONDS));
                var second=pool.submit(()->{ started.countDown();
                    if(putFirst){time.set(START.plus(Duration.ofHours(720)));locations.purge(id);}
                    else assertTrue(locations.put(id,input(),old).conflict());
                });
                assertTrue(started.await(5,TimeUnit.SECONDS)); release.countDown();first.get(10,TimeUnit.SECONDS);second.get(10,TimeUnit.SECONDS);
            }
            assertEquals(putFirst,points.existsById(id));time.set(START);
        }
    }
    @Test void bothOrdersPutAgainstRevokeAndDeactivationAreSerialized() throws Exception {
        for (boolean deactivate : List.of(false,true)) for (boolean putFirst : List.of(false,true)) {
            Long id=account(UserRole.USER).getUserId(); String old=locations.get(id).etag();
            var entered=new CountDownLatch(1); var release=new CountDownLatch(1);
            try(var pool=Executors.newFixedThreadPool(2)) {
                Future<?> first=pool.submit(() -> new TransactionTemplate(transactions).execute(s -> {
                    users.lockById(id).orElseThrow();
                    if (putFirst) locations.put(id,input(),old);
                    else if(deactivate) accounts.toggleUser(id); else locations.delete(id);
                    entered.countDown(); await(release); return null;
                }));
                assertTrue(entered.await(5,TimeUnit.SECONDS));
                Future<?> second=pool.submit(() -> {
                    if (!putFirst) {
                        if(deactivate) assertThrows(org.springframework.security.access.AccessDeniedException.class,()->locations.put(id,input(),old));
                        else assertTrue(locations.put(id,input(),old).conflict());
                    } else if(deactivate) accounts.toggleUser(id); else locations.delete(id);
                });
                release.countDown(); first.get(10,TimeUnit.SECONDS); second.get(10,TimeUnit.SECONDS);
            }
            assertFalse(points.existsById(id));
            if (deactivate) { accounts.toggleUser(id); assertTrue(locations.put(id,input(),old).conflict()); }
        }
    }
    private static void await(CountDownLatch latch) {
        try { if(!latch.await(5,TimeUnit.SECONDS)) throw new AssertionError("Barrera no liberada"); }
        catch(InterruptedException ex) { Thread.currentThread().interrupt(); throw new AssertionError(ex); }
    }
}
