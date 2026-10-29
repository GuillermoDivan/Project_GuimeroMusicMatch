package com.guimero.musicmatch.application.services;

import java.time.Instant;

public record LocationStatus(boolean available, Instant receivedAt, Instant expiresAt) {}
