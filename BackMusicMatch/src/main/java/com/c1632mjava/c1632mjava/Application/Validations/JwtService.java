package com.c1632mjava.c1632mjava.Application.Validations;

import com.c1632mjava.c1632mjava.Domain.Dtos.AuthResponse;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.security.Key;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {
    private static final String TOKEN_TYPE = "type";
    private static final String ACCESS_TOKEN = "access";
    private static final String REFRESH_TOKEN = "refresh";

    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.access-token-expiration:7200000}")
    private long accessTokenExpiration;

    @Value("${jwt.refresh-token-expiration:172800000}")
    private long refreshTokenExpiration;

    public AuthResponse issueTokens(User user) {
        return AuthResponse.builder()
                .access(createToken(user, accessTokenExpiration, ACCESS_TOKEN))
                .refresh(createToken(user, refreshTokenExpiration, REFRESH_TOKEN))
                .userId(user.getUserId())
                .role(user.getRole().name())
                .build();
    }

    public String getToken(User user) {
        return createToken(user, accessTokenExpiration, ACCESS_TOKEN);
    }

    public String getUsernameFromToken(String token) {
        return getAllClaims(token).getSubject();
    }

    public Claims extractRefreshClaims(String token) {
        Claims claims = getAllClaims(token);
        if (!REFRESH_TOKEN.equals(claims.get(TOKEN_TYPE, String.class))
                || claims.getSubject() == null
                || claims.getId() == null
                || claims.get("userId", Long.class) == null) {
            throw new IllegalArgumentException("El refresh token no es válido.");
        }
        return claims;
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        Claims claims = getAllClaims(token);
        return ACCESS_TOKEN.equals(claims.get(TOKEN_TYPE, String.class))
                && claims.getSubject().equals(userDetails.getUsername())
                && !claims.getExpiration().before(new Date());
    }

    private String createToken(User user, long expiration, String type) {
        Date issuedAt = new Date();
        return Jwts.builder()
                .setId(UUID.randomUUID().toString())
                .setSubject(user.getUsername())
                .claim("userId", user.getUserId())
                .claim("role", user.getRole().name())
                .claim(TOKEN_TYPE, type)
                .setIssuedAt(issuedAt)
                .setExpiration(new Date(issuedAt.getTime() + expiration))
                .signWith(getKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    private Claims getAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    private Key getKey() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretKey));
    }
}
