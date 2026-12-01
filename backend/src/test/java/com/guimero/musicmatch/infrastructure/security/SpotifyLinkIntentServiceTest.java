package com.guimero.musicmatch.infrastructure.security;

import com.guimero.musicmatch.infrastructure.errors.SpotifyAuthenticationException;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class SpotifyLinkIntentServiceTest {
    private final SpotifyLinkIntentService service = new SpotifyLinkIntentService();

    @BeforeEach
    void configure() {
        ReflectionTestUtils.setField(service, "secretKey", Base64.getEncoder().encodeToString(new byte[32]));
        ReflectionTestUtils.setField(service, "ttlSeconds", 300L);
        ReflectionTestUtils.setField(service, "secureCookie", true);
    }

    @Test
    void explicitLinkIntentRoundTripsSignedStateAndClearsHttpOnlyCookie() {
        var response = new MockHttpServletResponse();
        service.issue(41L, response);
        String cookie = response.getHeader("Set-Cookie");
        assertNotNull(cookie);
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("Secure"));
        assertTrue(cookie.contains("SameSite=Lax"));
        var authorization = new MockHttpServletRequest();
        authorization.setCookies(new Cookie("MM_SPOTIFY_LINK", cookie.split(";", 2)[0].split("=", 2)[1]));
        String state = service.addToState(authorization, "oauth-csrf-state");
        assertTrue(state.startsWith("oauth-csrf-state.mm."));
        var callback = new MockHttpServletRequest();
        callback.setParameter("state", state);
        var callbackResponse = new MockHttpServletResponse();
        assertEquals(41L, service.consume(callback, callbackResponse).orElseThrow());
        assertTrue(callbackResponse.getHeader("Set-Cookie").contains("Max-Age=0"));
    }

    @Test
    void ordinaryOAuthDoesNotInferAnExplicitLinkAndForgedIntentIsRejected() {
        var request = new MockHttpServletRequest();
        request.setParameter("state", "ordinary-oauth-state");
        assertTrue(service.consume(request, new MockHttpServletResponse()).isEmpty());
        assertThrows(SpotifyAuthenticationException.class, () -> service.addToState(request, "state"));
        request.setParameter("state", "state.mm.forged-token");
        assertEquals("spotify_link_invalid", assertThrows(SpotifyAuthenticationException.class,
                () -> service.consume(request, new MockHttpServletResponse())).getErrorCode());
    }

    @Test
    void expiredLinkIntentIsRejectedOnTheJava26JjwtRuntime() {
        ReflectionTestUtils.setField(service, "ttlSeconds", -60L);
        var response = new MockHttpServletResponse();
        service.issue(41L, response);
        String intent = response.getHeader("Set-Cookie").split(";", 2)[0].split("=", 2)[1];
        var request = new MockHttpServletRequest();
        request.setParameter("state", "state.mm." + intent);
        assertEquals("spotify_link_expired", assertThrows(SpotifyAuthenticationException.class,
                () -> service.consume(request, new MockHttpServletResponse())).getErrorCode());
    }
}
