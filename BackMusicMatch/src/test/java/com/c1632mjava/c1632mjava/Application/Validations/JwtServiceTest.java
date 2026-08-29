package com.c1632mjava.c1632mjava.Application.Validations;

import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {
    private JwtService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new JwtService();
        ReflectionTestUtils.setField(service, "secretKey",
                "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
        ReflectionTestUtils.setField(service, "accessTokenExpiration", 7_200_000L);
        ReflectionTestUtils.setField(service, "refreshTokenExpiration", 172_800_000L);
        user = User.builder().userId(7L).email("user@example.com").role(UserRole.USER).active(true).build();
    }

    @Test
    void issuesDistinctAccessAndRefreshTokensWithExpectedClaims() {
        var response = service.issueTokens(user);

        assertEquals(7L, response.userId());
        assertEquals("USER", response.role());
        assertEquals("user@example.com", service.getUsernameFromToken(response.access()));
        assertTrue(service.isTokenValid(response.access(), user));

        Claims refreshClaims = service.extractRefreshClaims(response.refresh());
        assertEquals("user@example.com", refreshClaims.getSubject());
        assertEquals(7L, refreshClaims.get("userId", Long.class));
        assertFalse(response.access().equals(response.refresh()));
    }

    @Test
    void accessTokenIsNotValidForAnotherUserOrAsRefreshToken() {
        String access = service.getToken(user);
        User other = User.builder().email("other@example.com").role(UserRole.USER).build();

        assertFalse(service.isTokenValid(access, other));
        assertThrows(IllegalArgumentException.class, () -> service.extractRefreshClaims(access));
    }

    @Test
    void rejectsMalformedToken() {
        assertThrows(JwtException.class, () -> service.getUsernameFromToken("not-a-jwt"));
    }
}
