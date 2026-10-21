package com.guimero.musicmatch.infrastructure.errors;

import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ValidationException;
import org.apache.coyote.BadRequestException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpHeaders;

@RestControllerAdvice
public class ErrorManager {
    @ExceptionHandler(GeographyRequiredException.class)
    public ResponseEntity<?> geography(GeographyRequiredException exception) {
        return ResponseEntity.status(409).header("Cache-Control", "no-store")
                .body(java.util.Map.of("code", exception.code(), "message",
                        exception.code().equals("DISTANCE_REQUIRED") ? "Elige un radio en tu perfil." : "Actualiza tu ubicación en tu perfil."));
    }

    @ExceptionHandler({EntityNotFoundException.class, ChatNotFoundException.class,
            MatchNotFoundException.class, MessageNotFoundException.class, UserNotFoundException.class})
    public ResponseEntity<ApiError> notFound(Exception exception, HttpServletRequest request) {
        return respond(HttpStatus.NOT_FOUND, exception.getMessage(), request);
    }

    @ExceptionHandler({BadRequestException.class, ValidationException.class, IdNotNullException.class,
            IdLessThanOneException.class, ChatNotNullException.class, MatchNotNullException.class,
            IllegalArgumentException.class})
    public ResponseEntity<ApiError> badRequest(Exception exception, HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
    }

    @ExceptionHandler(AuthRateLimitException.class)
    public ResponseEntity<ApiError> rateLimited(AuthRateLimitException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, "60")
                .body(new ApiError(java.time.OffsetDateTime.now(), 429,
                        HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(), exception.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> invalidArguments(MethodArgumentNotValidException exception,
                                                     HttpServletRequest request) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse("La solicitud no es válida.");
        return respond(HttpStatus.BAD_REQUEST, message, request);
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ApiError> conflict(UserAlreadyExistsException exception,
                                             HttpServletRequest request) {
        return respond(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiError> badCredentials(BadCredentialsException exception,
                                                   HttpServletRequest request) {
        return respond(HttpStatus.UNAUTHORIZED, "Las credenciales no son válidas.", request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> forbidden(AccessDeniedException exception,
                                              HttpServletRequest request) {
        return respond(HttpStatus.FORBIDDEN, "No tienes permisos para realizar esta acción.", request);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> status(ResponseStatusException exception,
                                           HttpServletRequest request) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        return respond(status, exception.getReason(), request);
    }

    private ResponseEntity<ApiError> respond(HttpStatus status, String message, HttpServletRequest request) {
        ApiError body = new ApiError(
                java.time.OffsetDateTime.now(),
                status.value(),
                status.getReasonPhrase(),
                message == null ? status.getReasonPhrase() : message,
                request.getRequestURI());
        return ResponseEntity.status(status).body(body);
    }
}
