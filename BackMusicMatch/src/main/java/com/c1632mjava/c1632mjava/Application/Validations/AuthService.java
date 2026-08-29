package com.c1632mjava.c1632mjava.Application.Validations;

import com.c1632mjava.c1632mjava.Domain.Dtos.AuthResponse;
import com.c1632mjava.c1632mjava.Domain.Dtos.LoginDTO;
import com.c1632mjava.c1632mjava.Domain.Dtos.RegistrationResponse;
import com.c1632mjava.c1632mjava.Domain.Dtos.User.UserCreateDto;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserAlreadyExistsException;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserNotFoundException;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final AuthRateLimiter authRateLimiter;
    private final PasswordEncoder passwordEncoder;
    private final Map<String, RefreshTokenState> activeRefreshTokens = new ConcurrentHashMap<>();

    public AuthResponse login(LoginDTO data, String clientKey) {
        authRateLimiter.check("login", clientKey);
        String email = normalizeEmail(data.email());
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, data.password()));
        return issueTokens(getEnabledUser(email));
    }

    public AuthResponse refresh(String refreshToken, String clientKey) {
        authRateLimiter.check("refresh", clientKey);
        try {
            var claims = jwtService.extractRefreshClaims(refreshToken);
            User user = getEnabledUserForRefresh(claims.getSubject());
            Long tokenUserId = claims.get("userId", Long.class);
            if (!Objects.equals(tokenUserId, user.getUserId()) || !consumeRefreshToken(claims.getId())) {
                throw new BadCredentialsException("El refresh token no es válido.");
            }
            return issueTokens(user);
        } catch (JwtException | IllegalArgumentException exception) {
            throw new BadCredentialsException("El refresh token no es válido.", exception);
        }
    }

    public AuthResponse issueTokensFor(User user) {
        return issueTokens(user);
    }

    public void logout(String refreshToken) {
        try {
            activeRefreshTokens.remove(jwtService.extractRefreshClaims(refreshToken).getId());
        } catch (RuntimeException ignored) {
            // Logout remains idempotent when the local token is already invalid.
        }
    }

    public void invalidateRefreshTokens(Long userId) {
        activeRefreshTokens.entrySet().removeIf(entry -> entry.getValue().userId().equals(userId));
    }

    @Transactional
    public RegistrationResponse register(UserCreateDto data, String clientKey) {
        authRateLimiter.check("register", clientKey);
        String email = normalizeEmail(data.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new UserAlreadyExistsException(email);
        }

        User user = User.builder()
                .email(email)
                .password(passwordEncoder.encode(data.password()))
                .name(data.name())
                .birthdate(data.birthdate())
                .photo(data.photo())
                .gender(data.gender())
                .pronouns(data.pronouns())
                .description(data.description())
                .active(true)
                .build();
        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new UserAlreadyExistsException(email);
        }

        return new RegistrationResponse(user.getUserId());
    }

    private AuthResponse issueTokens(User user) {
        activeRefreshTokens.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(Instant.now()));
        AuthResponse response = jwtService.issueTokens(user);
        var claims = jwtService.extractRefreshClaims(response.refresh());
        activeRefreshTokens.put(claims.getId(), new RefreshTokenState(user.getUserId(), claims.getExpiration().toInstant()));
        return response;
    }

    private boolean consumeRefreshToken(String tokenId) {
        RefreshTokenState state = activeRefreshTokens.get(tokenId);
        return state != null
                && !state.expiresAt().isBefore(Instant.now())
                && activeRefreshTokens.remove(tokenId, state);
    }

    private User getEnabledUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .filter(User::isActive)
                .orElseThrow(() -> new UserNotFoundException(email));
    }

    private User getEnabledUserForRefresh(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .filter(User::isActive)
                .orElseThrow(() -> new BadCredentialsException("El refresh token no es válido."));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private record RefreshTokenState(Long userId, Instant expiresAt) { }
}
