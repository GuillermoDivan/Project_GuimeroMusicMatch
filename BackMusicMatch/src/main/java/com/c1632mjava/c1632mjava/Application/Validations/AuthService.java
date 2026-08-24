package com.c1632mjava.c1632mjava.Application.Validations;

import com.c1632mjava.c1632mjava.Domain.Dtos.AuthResponse;
import com.c1632mjava.c1632mjava.Domain.Dtos.LoginDTO;
import com.c1632mjava.c1632mjava.Domain.Dtos.RegistrationResponse;
import com.c1632mjava.c1632mjava.Domain.Dtos.User.UserCreateDto;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserAlreadyExistsException;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Locale;

// Esta clase debe pasarse a la capa de Domain, sección servicios
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
  
    public AuthResponse login(LoginDTO data) {
        String email = normalizeEmail(data.email());
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email,
                data.password()));
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UserNotFoundException(email));
        String token = jwtService.getToken(user);
        return AuthResponse.builder()
                .token(token)
                .userId(user.getUserId())
                .build();
    }

    @Transactional
    public RegistrationResponse register(UserCreateDto data) {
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

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
