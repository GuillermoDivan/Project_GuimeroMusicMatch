package com.guimero.musicmatch.infrastructure.controllers;

import com.guimero.musicmatch.application.helpers.location.LocationCleanup;
import com.guimero.musicmatch.application.helpers.location.LocationInput;
import com.guimero.musicmatch.application.helpers.location.LocationResult;
import com.guimero.musicmatch.application.helpers.location.LocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import java.util.Map;

@RestController
@RequestMapping("/users/{userId}/location")
@RequiredArgsConstructor
@PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #userId)")
public class LocationController {
    private final LocationService locations;
    private final LocationCleanup cleanup;
    @GetMapping
    public ResponseEntity<?> get(@PathVariable Long userId) {
        cleanup.requireReady();
        return respond(locations.get(userId));
    }
    @PutMapping
    public ResponseEntity<?> put(@PathVariable Long userId, @RequestBody Map<String, Object> body,
                                 @RequestHeader(value = "If-Match", required = false) String expected) {
        cleanup.requireReady();
        LocationInput input = new LocationInput(body);
        if (expected == null) return error(428, "LOCATION_REVISION_REQUIRED");
        return respond(locations.put(userId, input, expected));
    }
    @DeleteMapping
    public ResponseEntity<Void> delete(@PathVariable Long userId) {
        locations.delete(userId);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
    private ResponseEntity<?> respond(LocationResult result) {
        if (result.conflict()) return error(412, "LOCATION_REVISION_CONFLICT");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).eTag(result.etag()).body(result.status());
    }
    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class})
    @PreAuthorize("permitAll()")
    public ResponseEntity<?> invalid() { return error(400, "LOCATION_INVALID"); }
    private ResponseEntity<?> error(int status, String code) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore())
                .body(Map.of("code", code, "message", "No se pudo aceptar la ubicación. Inicia una nueva acción."));
    }
}
