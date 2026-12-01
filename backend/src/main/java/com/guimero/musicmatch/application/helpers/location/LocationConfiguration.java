package com.guimero.musicmatch.application.helpers.location;

import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class LocationConfiguration {
    @Bean public Clock locationClock(JdbcTemplate jdbc) {
        return new DatabaseLocationClock(jdbc);
    }
}
