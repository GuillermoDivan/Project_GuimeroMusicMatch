package com.guimero.musicmatch.application.services;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.*;
import java.sql.*;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class DatabaseLocationClockTest {
    @Test void databaseUtcIsReadEveryTimeRegardlessOfHostAndZone() throws Exception {
        for(String product:new String[]{"MySQL","H2"}) {
            JdbcTemplate jdbc=mock(JdbcTemplate.class);Connection connection=mock(Connection.class);DatabaseMetaData meta=mock(DatabaseMetaData.class);
            when(connection.getMetaData()).thenReturn(meta);when(meta.getDatabaseProductName()).thenReturn(product);
            when(jdbc.execute(org.mockito.ArgumentMatchers.<ConnectionCallback<String>>any())).thenAnswer(inv->inv.<ConnectionCallback<String>>getArgument(0).doInConnection(connection));
            LocalDateTime time=LocalDateTime.parse("2026-10-21T00:00:00.123456");
            when(jdbc.queryForObject(anyString(),org.mockito.ArgumentMatchers.<RowMapper<LocalDateTime>>any())).thenReturn(time,time.plusSeconds(1));
            Clock clock=new LocationConfiguration().locationClock(jdbc);
            assertEquals(ZoneOffset.UTC,clock.getZone());assertEquals(time.toInstant(ZoneOffset.UTC),clock.instant());
            Clock zoned=clock.withZone(ZoneId.of("America/Argentina/Buenos_Aires"));
            assertEquals(ZoneId.of("America/Argentina/Buenos_Aires"),zoned.getZone());assertEquals(time.plusSeconds(1).toInstant(ZoneOffset.UTC),zoned.instant());
            verify(jdbc,times(2)).queryForObject(eq(product.equals("MySQL")?"SELECT UTC_TIMESTAMP(6)":"SELECT CURRENT_TIMESTAMP AT TIME ZONE 'UTC'"),org.mockito.ArgumentMatchers.<RowMapper<LocalDateTime>>any());
        }
    }
    @Test void unsupportedDatabaseFailsClosedWithoutHostFallback() throws Exception {
        JdbcTemplate jdbc=mock(JdbcTemplate.class);Connection connection=mock(Connection.class);DatabaseMetaData meta=mock(DatabaseMetaData.class);
        when(connection.getMetaData()).thenReturn(meta);when(meta.getDatabaseProductName()).thenReturn("unknown");
        when(jdbc.execute(org.mockito.ArgumentMatchers.<ConnectionCallback<String>>any())).thenAnswer(inv->inv.<ConnectionCallback<String>>getArgument(0).doInConnection(connection));
        assertThrows(IllegalStateException.class,()->new DatabaseLocationClock(jdbc));
    }
}
