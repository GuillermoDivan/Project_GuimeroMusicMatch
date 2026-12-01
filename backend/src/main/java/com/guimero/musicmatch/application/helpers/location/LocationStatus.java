package com.guimero.musicmatch.application.helpers.location;

import java.time.Instant;

public record LocationStatus(boolean available, Instant receivedAt, Instant expiresAt) {}
