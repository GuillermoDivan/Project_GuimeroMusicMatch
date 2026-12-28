package com.guimero.musicmatch.infrastructure.auth;

import java.time.Instant;

record RefreshTokenState(Long userId, Instant expiresAt) {}
