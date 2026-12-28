package com.guimero.musicmatch;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

final class LocationTestClock extends Clock {
    static final Instant START = Instant.parse("2026-10-21T00:00:00Z");
    static final AtomicReference<Instant> time = new AtomicReference<>(START);

    public ZoneId getZone() { return ZoneOffset.UTC; }
    public Clock withZone(ZoneId zone) { return this; }
    public Instant instant() { return time.get(); }
}
