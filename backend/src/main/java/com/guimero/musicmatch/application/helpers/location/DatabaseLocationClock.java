package com.guimero.musicmatch.application.helpers.location;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ConnectionCallback;
import java.time.*;
import java.util.Objects;

/** Autoridad temporal031: el mismo reloj UTC de la BD que evalúa geo_eligible, sin caché ni reloj host. */
public final class DatabaseLocationClock extends Clock {
    private final JdbcTemplate jdbc;
    private final String query;
    private final ZoneId zone;

    public DatabaseLocationClock(JdbcTemplate jdbc) {
        this(jdbc, jdbc.execute((ConnectionCallback<String>) connection -> {
            String product = connection.getMetaData().getDatabaseProductName();
            if ("MySQL".equals(product)) return "SELECT UTC_TIMESTAMP(6)";
            if ("H2".equals(product)) return "SELECT CURRENT_TIMESTAMP AT TIME ZONE 'UTC'";
            throw new IllegalStateException("Base temporal de ubicación no compatible.");
        }), ZoneOffset.UTC);
    }

    private DatabaseLocationClock(JdbcTemplate jdbc, String query, ZoneId zone) {
        this.jdbc = jdbc;
        this.query = Objects.requireNonNull(query);
        this.zone = Objects.requireNonNull(zone);
    }

    @Override public Instant instant() {
        LocalDateTime at = jdbc.queryForObject(query, (rs, row) -> rs.getObject(1, LocalDateTime.class));
        return Objects.requireNonNull(at).toInstant(ZoneOffset.UTC);
    }
    @Override public ZoneId getZone() { return zone; }
    @Override public Clock withZone(ZoneId zone) { return new DatabaseLocationClock(jdbc, query, zone); }
}
