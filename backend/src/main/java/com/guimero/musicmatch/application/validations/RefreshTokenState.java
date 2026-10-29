package com.guimero.musicmatch.application.validations;

import java.time.Instant;

record RefreshTokenState(Long userId, Instant expiresAt) {}
