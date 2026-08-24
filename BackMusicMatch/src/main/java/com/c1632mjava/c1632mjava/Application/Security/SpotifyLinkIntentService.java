package com.c1632mjava.c1632mjava.Application.Security;

import com.c1632mjava.c1632mjava.Infrastructure.Errors.SpotifyAuthenticationException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.security.Key;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Service
public class SpotifyLinkIntentService {
    private static final String COOKIE_NAME = "MM_SPOTIFY_LINK";
    private static final String PURPOSE = "spotify-link";
    private static final String STATE_SEPARATOR = ".mm.";

    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${app.oauth2.link-intent-ttl-seconds:300}")
    private long ttlSeconds;

    @Value("${app.oauth2.link-cookie-secure:false}")
    private boolean secureCookie;

    public void issue(Long userId, HttpServletResponse response) {
        Instant now = Instant.now();
        String intent = Jwts.builder()
                .setSubject(userId.toString())
                .claim("purpose", PURPOSE)
                .setId(UUID.randomUUID().toString())
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(ttlSeconds)))
                .signWith(signingKey(), SignatureAlgorithm.HS256)
                .compact();

        response.addHeader(HttpHeaders.SET_COOKIE, cookie(intent, Duration.ofSeconds(ttlSeconds)).toString());
    }

    public String addToState(HttpServletRequest request, String state) {
        String intent = findCookie(request)
                .orElseThrow(() -> new SpotifyAuthenticationException("spotify_link_invalid"));
        validate(intent);
        return state + STATE_SEPARATOR + intent;
    }

    public Optional<Long> consume(HttpServletRequest request, HttpServletResponse response) {
        String state = request.getParameter("state");
        int separatorIndex = state == null ? -1 : state.indexOf(STATE_SEPARATOR);
        if (separatorIndex < 0) {
            return Optional.empty();
        }

        clear(response);
        String intent = state.substring(separatorIndex + STATE_SEPARATOR.length());
        return Optional.of(validate(intent));
    }

    private Long validate(String intent) {
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(signingKey())
                    .build()
                    .parseClaimsJws(intent)
                    .getBody();
            if (!PURPOSE.equals(claims.get("purpose", String.class))) {
                throw new SpotifyAuthenticationException("spotify_link_invalid");
            }
            return Long.valueOf(claims.getSubject());
        } catch (ExpiredJwtException exception) {
            throw new SpotifyAuthenticationException("spotify_link_expired");
        } catch (JwtException | IllegalArgumentException exception) {
            throw new SpotifyAuthenticationException("spotify_link_invalid");
        }
    }

    public void clear(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString());
    }

    private Optional<String> findCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
                .filter(cookie -> COOKIE_NAME.equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst();
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge)
                .build();
    }

    private Key signingKey() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretKey));
    }
}
