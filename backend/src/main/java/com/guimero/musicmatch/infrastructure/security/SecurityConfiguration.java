package com.guimero.musicmatch.infrastructure.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import com.guimero.musicmatch.infrastructure.auth.filters.JwtAuthenticationFilter;
import com.guimero.musicmatch.infrastructure.errors.ApiError;
import com.guimero.musicmatch.infrastructure.errors.ErrorManager;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;
import java.time.OffsetDateTime;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
@RequiredArgsConstructor
@EnableMethodSecurity (securedEnabled = true)
@EnableWebSecurity
public class SecurityConfiguration {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final AuthenticationProvider authProvider;
    private final SpotifyOAuthSuccessHandler spotifyOAuthSuccessHandler;
    private final SpotifyLinkIntentService spotifyLinkIntentService;
    private final SpotifyAuthorizationRequestResolver spotifyAuthorizationRequestResolver;
    private final ObjectMapper objectMapper;

    @Value("${app.cors.allowed-origin:http://localhost:4200}")
    private String allowedOrigin;

    @Value("${app.oauth2.frontend-callback:http://localhost:4200/auth/callback}")
    private String frontendCallback;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authRequest ->
                        authRequest.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**", "/error", "/media/**").permitAll()
                                .requestMatchers("/oauth2/**", "/login/**").permitAll()
                                 .requestMatchers("/users/register").permitAll()
                                 .requestMatchers("/users/refresh", "/users/logout", "/users/password/**").permitAll()
                                 .requestMatchers("/admin/invitations/accept").permitAll()
                                 .requestMatchers("/users/reactivate").permitAll()
                                .requestMatchers("/ws/**").permitAll()
                                .requestMatchers("/users/login").permitAll()
                                .anyRequest().authenticated()
                )
                 .sessionManagement(sessionManager ->
                        sessionManager.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authenticationProvider(authProvider)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                 .exceptionHandling(exceptions -> exceptions
                         .authenticationEntryPoint((request, response, exception) ->
                                 writeSecurityError(request, response, HttpStatus.UNAUTHORIZED, "La autenticación es requerida."))
                         .accessDeniedHandler((request, response, exception) ->
                                 writeSecurityError(request, response, HttpStatus.FORBIDDEN, "No tienes permisos para realizar esta acción.")))
                 .oauth2Login(oauth -> oauth
                          .authorizationEndpoint(endpoint -> endpoint
                                  .authorizationRequestResolver(spotifyAuthorizationRequestResolver))
                          .successHandler(spotifyOAuthSuccessHandler)
                          .failureHandler((request, response, exception) -> {
                              spotifyLinkIntentService.clear(response);
                              response.sendRedirect(frontendCallback + "#error=spotify_authentication_failed");
                          }))
                 .oauth2Client(Customizer.withDefaults())
                .cors(httpSecurityCorsConfigurer -> httpSecurityCorsConfigurer
                        .configurationSource(corsConfigurationSource()))
                .headers(headers -> headers.xssProtection(Customizer.withDefaults()))
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration corsConfiguration = new CorsConfiguration();
        corsConfiguration.setAllowedOriginPatterns(List.of(allowedOrigin));
        corsConfiguration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        corsConfiguration.setAllowCredentials(true);
        corsConfiguration.setAllowedHeaders(List.of("*"));
        corsConfiguration.setExposedHeaders(List.of("ETag"));
        corsConfiguration.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", corsConfiguration);
        return source;
    }

    private void writeSecurityError(HttpServletRequest request,
                                    HttpServletResponse response,
                                    HttpStatus status,
                                    String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), new ApiError(
                OffsetDateTime.now(), status.value(), ErrorManager.label(status), message, null));
    }
}
