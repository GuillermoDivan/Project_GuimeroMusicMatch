package com.guimero.musicmatch.application.security;

import com.guimero.musicmatch.application.services.SpotifyAccountService;
import com.guimero.musicmatch.application.validations.AuthService;
import com.guimero.musicmatch.domain.dtos.AuthResponse;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.infrastructure.errors.SpotifyAuthenticationException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SpotifyOAuthSuccessHandlerTest {
    @Test
    void fixedBackendProviderAndEncodedFragmentsPreserveLegitimateRedirect() throws Exception {
        var clients = mock(OAuth2AuthorizedClientService.class);
        var accounts = mock(SpotifyAccountService.class);
        var auth = mock(AuthService.class);
        var intent = mock(SpotifyLinkIntentService.class);
        var client = mock(OAuth2AuthorizedClient.class);
        when(client.getAccessToken()).thenReturn(new org.springframework.security.oauth2.core.OAuth2AccessToken(
                org.springframework.security.oauth2.core.OAuth2AccessToken.TokenType.BEARER, "provider-test", null, null));
        when(clients.loadAuthorizedClient("spotify", "provider-user")).thenReturn(client);
        var principal = new DefaultOAuth2User(List.of(), Map.of("id", "provider-user"), "id");
        var authentication = new OAuth2AuthenticationToken(principal, List.of(), "spotify");
        var handler = new SpotifyOAuthSuccessHandler(clients, accounts, auth, intent);
        ReflectionTestUtils.setField(handler, "frontendCallback", "http://frontend.test/auth/callback");
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        ReflectionTestUtils.setField(handler, "restClient", builder.build());
        when(intent.consume(any(), any())).thenReturn(Optional.empty());
        var user = User.builder().userId(7L).build();
        when(accounts.loginOrCreate(anyMap(), anyMap())).thenReturn(user);
        when(auth.issueTokensFor(user)).thenReturn(new AuthResponse("access\r\nX-Test:yes&evil=1", "refresh#fragment", 7L, "USER"));
        server.expect(requestTo("https://api.spotify.com/v1/me/top/artists?limit=50&time_range=long_term"))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));
        var response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);
        assertTrue(response.getRedirectedUrl().startsWith("http://frontend.test/auth/callback#token="));
        assertTrue(response.getRedirectedUrl().contains("%0D%0AX-Test%3Ayes%26evil%3D1"));
        assertTrue(response.getRedirectedUrl().contains("refresh%23fragment"));
        assertNull(response.getHeader("X-Test"));
        server.verify();

        reset(accounts);
        when(accounts.loginOrCreate(anyMap(), anyMap())).thenThrow(new SpotifyAuthenticationException("error\r\nLocation:https://evil.test"));
        server.reset();
        server.expect(requestTo("https://api.spotify.com/v1/me/top/artists?limit=50&time_range=long_term"))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));
        response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);
        assertTrue(response.getRedirectedUrl().startsWith("http://frontend.test/auth/callback#error=error%0D%0A"));
        assertEquals(1, response.getHeaders("Location").size());
        assertNull(response.getHeader("X-Test"));
        server.verify();
    }
}
