package com.guimero.musicmatch.application.helpers.location;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LocationCleanup implements ApplicationRunner {
    private final LocationService locations;
    private volatile boolean ready;
    @Override public void run(ApplicationArguments args) { sweep(); ready = true; }
    @Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void sweep() {
        // No capturar/ocultar fallos: Spring registra el fallo del job; startup falla cerrado.
        for (Long id : locations.expiredIds()) locations.purge(id);
    }
    public void requireReady() {
        if (!ready) throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE, "Ubicación no disponible temporalmente.");
    }
}
