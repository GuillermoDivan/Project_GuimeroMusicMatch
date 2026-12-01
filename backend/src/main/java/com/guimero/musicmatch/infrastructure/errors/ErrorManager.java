package com.guimero.musicmatch.infrastructure.errors;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Set;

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
import org.springframework.web.ErrorResponse;
import org.springframework.beans.TypeMismatchException;

@RestControllerAdvice
public class ErrorManager {
    private static final String INVALID = "La solicitud no es válida. Revisa los datos e inténtalo de nuevo.";
    private static final String SERVER_ERROR = "No pudimos completar la solicitud. Inténtalo de nuevo más tarde.";
    // Solo estos mensajes, redactados por la aplicación, pueden cruzar el límite HTTP.
    private static final Set<String> SAFE_MESSAGES = Set.of(
            "La edad mínima no puede superar la edad máxima.",
            "El estado de moderación es obligatorio.",
            "El mensaje no puede estar vacío.",
            "El mensaje no puede superar los 2000 caracteres.",
            "Has alcanzado el límite de mensajes por minuto.",
            "La fotografía debe ser una URL HTTP válida.",
            "El correo no es válido.",
            "El enlace de recuperación venció.",
            "El enlace de recuperación no es válido.",
            "El enlace de reactivación venció.",
            "El enlace de reactivación no es válido.",
            "La invitación administrativa venció.",
            "La invitación administrativa no es válida.",
            "La imagen supera el tamaño permitido.",
            "El formato debe ser JPG, PNG o WEBP.",
            "El nombre de la imagen no es válido.",
            "El contenido no coincide con el formato declarado.",
            "No se pudo leer la imagen.",
            "No se pudo guardar la imagen.",
            "Ubicación no disponible temporalmente.",
            "No se pudo preparar el correo de invitación. Inténtalo nuevamente.");
    @ExceptionHandler(GeographyRequiredException.class)
    public ResponseEntity<?> geography(GeographyRequiredException exception) {
        return ResponseEntity.status(409).header("Cache-Control", "no-store")
                .body(Map.of("code", exception.code(), "message",
                        exception.code().equals("DISTANCE_REQUIRED") ? "Elige un radio en tu perfil." : "Actualiza tu ubicación en tu perfil."));
    }

    @ExceptionHandler({EntityNotFoundException.class, ChatNotFoundException.class,
            MatchNotFoundException.class, MessageNotFoundException.class, UserNotFoundException.class})
    public ResponseEntity<ApiError> notFound(Exception exception, HttpServletRequest request) {
        return respond(HttpStatus.NOT_FOUND, "No encontramos el recurso solicitado.", request);
    }

    @ExceptionHandler({BadRequestException.class, ValidationException.class, IdNotNullException.class,
            IdLessThanOneException.class, ChatNotNullException.class, MatchNotNullException.class,
            IllegalArgumentException.class, TypeMismatchException.class})
    public ResponseEntity<ApiError> badRequest(Exception exception, HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST, safeMessage(exception.getMessage(), INVALID), request);
    }

    @ExceptionHandler(AuthRateLimitException.class)
    public ResponseEntity<ApiError> rateLimited(AuthRateLimitException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, "60")
                .body(new ApiError(OffsetDateTime.now(), 429,
                        "Demasiados intentos", "Demasiados intentos. Inténtalo nuevamente más tarde.", null));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> invalidArguments(MethodArgumentNotValidException exception,
                                                     HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST, INVALID, request);
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ApiError> conflict(UserAlreadyExistsException exception,
                                             HttpServletRequest request) {
        return respond(HttpStatus.CONFLICT, "Ya existe una cuenta con esos datos.", request);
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
        return respond(status, safeMessage(exception.getReason(), defaultMessage(status)), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> unexpected(Exception exception, HttpServletRequest request) {
        HttpStatus status = exception instanceof ErrorResponse error
                ? HttpStatus.resolve(error.getStatusCode().value()) : HttpStatus.INTERNAL_SERVER_ERROR;
        if (status == null) status = HttpStatus.INTERNAL_SERVER_ERROR;
        ResponseEntity<ApiError> result = respond(status, defaultMessage(status), request);
        if (exception instanceof ErrorResponse error) {
            return ResponseEntity.status(status).headers(error.getHeaders()).body(result.getBody());
        }
        return result;
    }

    private String safeMessage(String candidate, String fallback) {
        return candidate != null && SAFE_MESSAGES.contains(candidate) ? candidate : fallback;
    }

    private String defaultMessage(HttpStatus status) {
        if (status.is5xxServerError()) return SERVER_ERROR;
        return switch (status) {
            case UNAUTHORIZED -> "Inicia sesión para continuar.";
            case FORBIDDEN -> "No tienes permisos para realizar esta acción.";
            case NOT_FOUND -> "No encontramos el recurso solicitado.";
            case TOO_MANY_REQUESTS -> "Demasiados intentos. Inténtalo nuevamente más tarde.";
            default -> INVALID;
        };
    }

    public static String label(HttpStatus status) {
        if (status.is5xxServerError()) return "Error del servidor";
        return switch (status) {
            case UNAUTHORIZED -> "Autenticación requerida";
            case FORBIDDEN -> "Acceso denegado";
            case NOT_FOUND -> "Recurso no encontrado";
            case CONFLICT -> "Conflicto";
            case TOO_MANY_REQUESTS -> "Demasiados intentos";
            default -> "Solicitud no válida";
        };
    }

    private ResponseEntity<ApiError> respond(HttpStatus status, String message, HttpServletRequest request) {
        ApiError body = new ApiError(
                OffsetDateTime.now(),
                status.value(),
                label(status),
                message == null ? defaultMessage(status) : message,
                null);
        return ResponseEntity.status(status).body(body);
    }
}
