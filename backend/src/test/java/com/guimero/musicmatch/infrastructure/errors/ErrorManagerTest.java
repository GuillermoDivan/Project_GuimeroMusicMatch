package com.guimero.musicmatch.infrastructure.errors;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.HttpRequestMethodNotSupportedException;

import static org.junit.jupiter.api.Assertions.*;

class ErrorManagerTest {
    private final ErrorManager manager = new ErrorManager();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/users/register");

    @Test
    void arbitraryExceptionDetailsAreNotExposed() {
        ApiError error = manager.badRequest(new IllegalArgumentException("secret database password"), request).getBody();
        assertEquals("La solicitud no es válida. Revisa los datos e inténtalo de nuevo.", error.message());
        assertEquals("Solicitud no válida", error.error());
    }

    @Test
    void conflictDoesNotEchoTheEmailAddress() {
        ApiError error = manager.conflict(new UserAlreadyExistsException("private@example.com"), request).getBody();
        assertFalse(error.message().contains("private@example.com"));
        assertEquals("Ya existe una cuenta con esos datos.", error.message());
    }

    @Test
    void untrustedServerErrorReasonIsNotExposed() {
        ApiError error = manager.status(new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "secret stack detail"), request).getBody();
        assertEquals("No pudimos completar la solicitud. Inténtalo de nuevo más tarde.", error.message());
        assertEquals("Error del servidor", error.error());
    }

    @Test
    void methodNotAllowedPreservesProtocolHeaders() {
        var response = manager.unexpected(new HttpRequestMethodNotSupportedException("POST", java.util.List.of("GET")), request);
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertTrue(response.getHeaders().getAllow().contains(org.springframework.http.HttpMethod.GET));
        assertFalse(response.getBody().message().contains("POST"));
    }
}
