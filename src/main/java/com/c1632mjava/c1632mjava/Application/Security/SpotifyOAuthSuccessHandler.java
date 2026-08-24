package com.c1632mjava.c1632mjava.Application.Security;

import com.c1632mjava.c1632mjava.Application.Services.SpotifyAccountService;
import com.c1632mjava.c1632mjava.Application.Validations.JwtService;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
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

@Component
@RequiredArgsConstructor
public class SpotifyOAuthSuccessHandler implements AuthenticationSuccessHandler {
    private static final String TOP_ARTISTS_URL =
            "https://api.spotify.com/v1/me/top/artists?limit=50&time_range=long_term";

    private final OAuth2AuthorizedClientService authorizedClientService;
    private final SpotifyAccountService spotifyAccountService;
    private final JwtService jwtService;
    private final RestClient restClient = RestClient.create();
    private final RedirectStrategy redirectStrategy = new DefaultRedirectStrategy();

    @Value("${app.oauth2.frontend-callback:http://localhost:4200/auth/callback}")
    private String frontendCallback;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        OAuth2AuthenticationToken oauthToken = (OAuth2AuthenticationToken) authentication;
        OAuth2AuthorizedClient client = authorizedClientService.loadAuthorizedClient(
                oauthToken.getAuthorizedClientRegistrationId(), oauthToken.getName());
        if (client == null || client.getAccessToken() == null) {
            throw new IllegalStateException("Spotify access token was not available");
        }

        String accessToken = client.getAccessToken().getTokenValue();
        Map<String, Object> topArtists = fetchTopArtists(accessToken);
        User user = spotifyAccountService.synchronize(oauthToken.getPrincipal().getAttributes(), topArtists);
        String token = jwtService.getToken(user);

        String redirect = frontendCallback + "#token="
                + UriUtils.encode(token, StandardCharsets.UTF_8)
                + "&userId=" + user.getUserId();
        redirectStrategy.sendRedirect(request, response, redirect);
    }

    private Map<String, Object> fetchTopArtists(String accessToken) {
        Map<String, Object> response = restClient.get()
                .uri(TOP_ARTISTS_URL)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return response == null ? Collections.emptyMap() : response;
    }
}
