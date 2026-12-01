package com.guimero.musicmatch.infrastructure.security;

import org.springframework.core.ResolvableType;

import com.guimero.musicmatch.application.helpers.spotify.SpotifyAccountService;
import com.guimero.musicmatch.infrastructure.auth.AuthService;
import com.guimero.musicmatch.domain.dtos.AuthResponse;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.infrastructure.errors.SpotifyAuthenticationException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriUtils;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class SpotifyOAuthSuccessHandler implements AuthenticationSuccessHandler {
    private static final String TOP_ARTISTS_URL =
            "https://api.spotify.com/v1/me/top/artists?limit=50&time_range=long_term";

    private final OAuth2AuthorizedClientService authorizedClientService;
    private final SpotifyAccountService spotifyAccountService;
    private final AuthService authService;
    private final SpotifyLinkIntentService spotifyLinkIntentService;
    private final RestClient restClient = RestClient.create();
    private final RedirectStrategy redirectStrategy = new DefaultRedirectStrategy();

    @Value("${app.oauth2.frontend-callback:http://localhost:4200/auth/callback}")
    private String frontendCallback;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        try {
            OAuth2AuthenticationToken oauthToken = (OAuth2AuthenticationToken) authentication;
            OAuth2AuthorizedClient client = authorizedClientService.loadAuthorizedClient(
                    oauthToken.getAuthorizedClientRegistrationId(), oauthToken.getName());
            if (client == null || client.getAccessToken() == null) {
                throw new SpotifyAuthenticationException("spotify_access_token_missing");
            }

            String accessToken = client.getAccessToken().getTokenValue();
            Map<String, Object> topArtists = fetchTopArtists(accessToken);
            Optional<Long> linkUserId = spotifyLinkIntentService.consume(request, response);
            User user = linkUserId.isPresent()
                    ? spotifyAccountService.link(linkUserId.get(), oauthToken.getPrincipal().getAttributes(), topArtists)
                    : spotifyAccountService.loginOrCreate(oauthToken.getPrincipal().getAttributes(), topArtists);
            AuthResponse tokens = authService.issueTokensFor(user);

            String redirect = frontendCallback + "#token="
                    + UriUtils.encode(tokens.access(), StandardCharsets.UTF_8)
                    + "&refresh=" + UriUtils.encode(tokens.refresh(), StandardCharsets.UTF_8)
                    + "&role=" + tokens.role()
                    + "&userId=" + user.getUserId();
            redirectStrategy.sendRedirect(request, response, redirect);
        } catch (SpotifyAuthenticationException exception) {
            spotifyLinkIntentService.clear(response);
            redirectError(request, response, exception.getErrorCode());
        } catch (RuntimeException exception) {
            spotifyLinkIntentService.clear(response);
            redirectError(request, response, "spotify_profile_sync_failed");
        }
    }

    private Map<String, Object> fetchTopArtists(String accessToken) {
        Map<String, Object> response = restClient.get()
                .uri(TOP_ARTISTS_URL)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(ParameterizedTypeReference.forType(
                        ResolvableType.forClassWithGenerics(
                                Map.class, String.class, Object.class).getType()));
        return response == null ? Collections.emptyMap() : response;
    }

    private void redirectError(HttpServletRequest request,
                               HttpServletResponse response,
                               String errorCode) throws IOException {
        String redirect = frontendCallback + "#error="
                + UriUtils.encode(errorCode, StandardCharsets.UTF_8);
        redirectStrategy.sendRedirect(request, response, redirect);
    }
}
