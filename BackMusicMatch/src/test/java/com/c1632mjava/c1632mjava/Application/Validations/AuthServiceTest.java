package com.c1632mjava.c1632mjava.Application.Validations;

import com.c1632mjava.c1632mjava.Domain.Dtos.AuthResponse;
import com.c1632mjava.c1632mjava.Domain.Dtos.LoginDTO;
import com.c1632mjava.c1632mjava.Domain.Dtos.User.UserCreateDto;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.Gender;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.UserRole;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock UserRepository userRepository;
    @Mock JwtService jwtService;
    @Mock AuthenticationManager authenticationManager;
    @Mock AuthRateLimiter authRateLimiter;
    @Mock PasswordEncoder passwordEncoder;
    @InjectMocks AuthService service;

    @Test
    void loginNormalizesEmailAndIssuesTokensForEnabledUser() {
        User user = user("user@example.com", 7L);
        AuthResponse response = tokens("access", "refresh", 7L, "USER");
        Claims claims = tokenClaims("refresh-id");
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(jwtService.issueTokens(user)).thenReturn(response);
        when(jwtService.extractRefreshClaims("refresh")).thenReturn(claims);

        AuthResponse result = service.login(new LoginDTO("  USER@EXAMPLE.COM ", "password"), "ip-1");

        assertEquals(response, result);
        verify(authenticationManager).authenticate(
                new UsernamePasswordAuthenticationToken("user@example.com", "password"));
        verify(authRateLimiter).check("login", "ip-1");
    }

    @Test
    void registrationCreatesAnEnabledRegularUserWithoutAuthenticating() {
        UserCreateDto request = new UserCreateDto(
                "New User", "password", " NEW@Example.COM ", LocalDate.of(1990, 1, 1),
                "photo", Gender.OTRX, "they/them", "Description");
        when(userRepository.existsByEmailIgnoreCase("new@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password")).thenReturn("encoded-password");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setUserId(12L);
            return saved;
        });

        assertEquals(12L, service.register(request, "ip-2").userId());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        User saved = userCaptor.getValue();
        assertEquals("new@example.com", saved.getEmail());
        assertEquals("encoded-password", saved.getPassword());
        assertEquals(UserRole.USER, saved.getRole());
        assertEquals(true, saved.isActive());
        verify(authenticationManager, never()).authenticate(any());
    }

    @Test
    void refreshTokenIsRotatedAndCannotBeReused() {
        User user = user("user@example.com", 7L);
        AuthResponse first = tokens("access-1", "refresh-1", 7L, "USER");
        AuthResponse second = tokens("access-2", "refresh-2", 7L, "USER");
        Claims firstClaims = tokenClaims("refresh-id-1");
        when(firstClaims.getSubject()).thenReturn(user.getEmail());
        when(firstClaims.get("userId", Long.class)).thenReturn(user.getUserId());
        Claims secondClaims = tokenClaims("refresh-id-2");
        when(jwtService.issueTokens(user)).thenReturn(first, second);
        when(jwtService.extractRefreshClaims("refresh-1")).thenReturn(firstClaims);
        when(jwtService.extractRefreshClaims("refresh-2")).thenReturn(secondClaims);
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));

        service.issueTokensFor(user);
        assertEquals(second, service.refresh("refresh-1", "ip-3"));

        assertThrows(BadCredentialsException.class, () -> service.refresh("refresh-1", "ip-3"));
        verify(jwtService, org.mockito.Mockito.times(2)).issueTokens(user);
    }

    @Test
    void logoutRevokesRefreshTokenAndIsIdempotent() {
        User user = user("user@example.com", 7L);
        AuthResponse response = tokens("access", "refresh", 7L, "USER");
        Claims claims = tokenClaims("refresh-id");
        when(claims.getSubject()).thenReturn(user.getEmail());
        when(claims.get("userId", Long.class)).thenReturn(user.getUserId());
        when(jwtService.issueTokens(user)).thenReturn(response);
        when(jwtService.extractRefreshClaims("refresh")).thenReturn(claims);
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));

        service.issueTokensFor(user);
        service.logout("refresh");
        assertThrows(BadCredentialsException.class, () -> service.refresh("refresh", "ip-4"));

        service.logout("not-a-token");
    }

    private User user(String email, Long id) {
        return User.builder().userId(id).email(email).role(UserRole.USER).active(true).build();
    }

    private AuthResponse tokens(String access, String refresh, Long userId, String role) {
        return AuthResponse.builder().access(access).refresh(refresh).userId(userId).role(role).build();
    }

    private Claims tokenClaims(String id) {
        Claims claims = org.mockito.Mockito.mock(Claims.class);
        when(claims.getId()).thenReturn(id);
        when(claims.getExpiration()).thenReturn(new Date(System.currentTimeMillis() + 60_000));
        return claims;
    }
}
